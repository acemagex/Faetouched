package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.pattern.PatternConfig;
import dev.acemagex.stint.pattern.Patterns;
import dev.acemagex.stint.replay.Frame;
import dev.acemagex.stint.replay.Recording;
import dev.acemagex.stint.replay.Replay;
import dev.acemagex.stint.replay.Timing;
import dev.acemagex.stint.replay.Turn;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * The two golem proofs on a server (0.20.0): a stand-in carves a tall piece through the path a player's picks take, over many
 * ticks, and its log holds every chip in order ({@code act-log}); another stand-in plays that log at a piece turned each way and
 * the two match cell for cell ({@code act-replay}); and none is played on work that starts another way ({@code act-refused}).
 * Internal: test only.
 */
final class ReplayRows {

    private static final GameProfile CARVER = new GameProfile(UUID.fromString("5717a7e5-0000-4000-8000-00000000a1b0"), "stint_teacher");
    private static final GameProfile WORKER = new GameProfile(UUID.fromString("5717a7e5-0000-4000-8000-00000000a1b1"), "stint_golem");
    private static final ResourceLocation TARGET = ResourceLocation.fromNamespaceAndPath("stint", "test/pattern");
    private static final int SLOT = 52;
    private static final int RESUME_SLOT = 72;
    private static final int N = Workpiece.RESOLUTION;
    /** What the piece is carved to: a shaft with a knob on one side and a tooth on another, so no two turns of it are alike. */
    private static final CellMask GUIDE = Carving.guide(N, N, 2 * N, N, List.of(new int[] {7, 2, 7, 9, 16, 9}, new int[] {7, 16, 7, 9, 30, 9}, new int[] {9, 13, 7, 12, 16, 8}, new int[] {6, 11, 8, 7, 13, 9}), new IntArrayList());
    private static final int CHIPS_A_TICK = 60;
    static final double NEAR = 2.2;
    /** From here the near side is within reach and the far one is not, so which chips are refused hangs on the side the eye is on. */
    private static final double FAR = 5.2;

    private static int stroke;

    private ReplayRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            case "act-log" -> carve(level, row, CarveRows.place(level, SLOT), c -> CarveRows.later(row, 1, () -> logged(c)));
            case "act-replay" -> carve(level, row, CarveRows.place(level, SLOT + 1), c -> replays(level, row, CarveRows.place(level, SLOT + 2), c, List.of(Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90)));
            case "act-refused" -> carve(level, row, CarveRows.place(level, SLOT + 3), c -> CarveRows.later(row, 1, () -> refused(level, CarveRows.place(level, SLOT + 4), c)));
            case "act-resume" -> carve(level, row, CarveRows.place(level, RESUME_SLOT), c -> CarveRows.later(row, 1, () -> halfway(level, row, CarveRows.place(level, RESUME_SLOT + 1), c, true)));
            // figures, not a proof: testing/replay-load.json
            case "replay-load" -> carve(level, row, CarveRows.place(level, SLOT + 5), c -> ReplayLoad.run(level, c.log));
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---- a carving, recorded ---------------------------------------------------------------------------------------

    /** What the carver did, kept here apart from the log. */
    private static final class Carved {
        final BlockPos pos;
        final FakePlayer p;
        final List<CellChip> chips = new ArrayList<>();
        final List<Integer> ticks = new ArrayList<>();
        long begun;
        Recording log;
        CellMask left;
        int took;
        Map<CellReplay.Reason, Integer> refused;

        Carved(final BlockPos pos, final FakePlayer p) {
            this.pos = pos;
            this.p = p;
        }
    }

    static FakePlayer standing(final ServerLevel level, final GameProfile who, final BlockPos pos, final double away) {
        final FakePlayer p = FakePlayerFactory.get(level, who);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        final Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 0.5, away);
        p.moveTo(at.x, at.y, at.z, 180F, 0F);
        return p;
    }

    /** A whole tall piece, to be carved to the guide turned so. Why it did not stand, or null. */
    static String lay(final ServerLevel level, final BlockPos pos, final Rotation turn) {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stint_test", "row/replay_" + turn.getSerializedName());
        try {
            Patterns.save(PatternConfig.path(), id, Turn.cells(GUIDE, turn), Map.of(), true);
        } catch (final Patterns.Refused ex) {
            return "the pattern was not saved: " + ex.getMessage();
        }
        return WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.of(id)) ? null : "the tall workpiece did not place";
    }

    private static CellGrid grid(final ServerLevel level, final BlockPos pos) {
        return Workpiece.at(level, pos).orElseThrow().grid();
    }

    private static String key(final RecordView r) {
        return r.identity().asKey();
    }

    private static void carve(final ServerLevel level, final String row, final BlockPos pos, final Consumer<Carved> next) {
        final Carved c = new Carved(pos, standing(level, CARVER, pos, NEAR));
        String wrong = lay(level, pos, Rotation.NONE);
        if (wrong == null) {
            Stint.recorder().next(c.p, Rotation.NONE);
            Stint.engine().begin(c.p, TARGET, new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
            if (Stint.engine().at(level.dimension(), pos).isEmpty()) wrong = "the carve did not begin";
        }
        if (wrong != null) {
            CarveRows.fail(row, wrong);
            return;
        }
        final RecordView r = Stint.engine().at(level.dimension(), pos).orElseThrow();
        c.begun = r.begun();
        CarveStep.TEST_REFUSED.remove(key(r));
        // a step back: three chips of the far side, out of reach from there, and three of the near side
        standing(level, CARVER, pos, FAR);
        stroke++;
        for (int i = 0; i < 3; i++) {
            chip(c, r, new CellChip(grid(level, pos).index(2 + 5 * i, 24, 0), Direction.NORTH, Carving.tag(1, 0.5, 0.5)), i);
            chip(c, r, new CellChip(grid(level, pos).index(2 + 5 * i, 24, N - 1), Direction.SOUTH, Carving.tag(1, 0.5, 0.5)), i);
        }
        standing(level, CARVER, pos, NEAR);
        c.refused = Map.copyOf(CarveStep.TEST_REFUSED.getOrDefault(key(r), Map.of()));
        if (!c.refused.equals(Map.of(CellReplay.Reason.OUT_OF_REACH, 3))) {
            CarveRows.fail(row, "from a step back the far side's three chips should be out of reach, and no other: " + c.refused);
            return;
        }
        CarveRows.later(row, 1, () -> stroke(level, row, c, r, 200, next));
    }

    private static void chip(final Carved c, final RecordView r, final CellChip chip, final int millis) {
        c.chips.add(chip);
        c.ticks.add((int) (Stint.engine().now() - c.begun));
        Stint.CARVE_PICKS.replayForTest(c.p, r, new PickSample(Optional.of(new Anchor.Face(c.pos, Direction.UP, 0.5F, 0.5F)), chip.face(), chip.cell(), millis, List.of(chip)), stroke);
    }

    /** One tick's chips, a stroke of their own, each as large as spares the guide; until the piece is free of its waste. */
    private static String stroke(final ServerLevel level, final String row, final Carved c, final RecordView r, final int ticksLeft, final Consumer<Carved> next) {
        final CellGrid g = grid(level, c.pos);
        stroke++;
        int n = 0;
        for (int i = 0; i < g.size() && n < CHIPS_A_TICK && Stint.engine().at(level.dimension(), c.pos).isPresent(); i++) {
            if (!g.solid(i) || GUIDE.has(i)) continue;
            for (final Direction d : Direction.values()) {
                if (!g.open(i, d)) continue;
                chip(c, r, largest(g, i, d), 10 * n++);
                break;
            }
        }
        if (Stint.engine().at(level.dimension(), c.pos).isPresent()) {
            if (n == 0 || ticksLeft == 0) return "the carve did not finish: " + n + " chips in its last tick";
            CarveRows.later(row, 1, () -> stroke(level, row, c, r, ticksLeft - 1, next));
            return CarveRows.GOING_ON;
        }
        c.took = (int) (Stint.engine().now() - c.begun);
        c.left = g.mask();
        c.refused = Map.copyOf(CarveStep.TEST_REFUSED.getOrDefault(key(r), Map.of()));
        if (Carving.guideLeft(g, GUIDE) != GUIDE.count() || !Carving.free(g, GUIDE)) return "the carved piece is not whole and free";
        if (c.took < 5) return "it was carved in " + c.took + " ticks, so its times show nothing";
        final Optional<Recording> log = Stint.recorder().last(c.p);
        if (log.isEmpty()) return "nothing was recorded";
        // kept and read again, as a log on an item would be
        final var kept = Recording.CODEC.encodeStart(NbtOps.INSTANCE, log.get()).flatMap(t -> Recording.CODEC.parse(NbtOps.INSTANCE, t));
        if (kept.result().filter(log.get()::equals).isEmpty()) return "the recording does not read back as it was: " + kept.error();
        c.log = kept.getOrThrow();
        next.accept(c);
        return CarveRows.GOING_ON;
    }

    /** The largest chip here that takes nothing of the guide, leaning a different way from cell to cell. */
    private static CellChip largest(final CellGrid g, final int cell, final Direction face) {
        for (int size = 3; size > 1; size--) {
            final CellChip c = new CellChip(cell, face, Carving.tag(size, cell % 2 == 0 ? 0.2 : 0.8, cell % 3 == 0 ? 0.2 : 0.8));
            if (Carving.guideHits(GUIDE, Carving.cells(g, c)) == 0) return c;
        }
        return new CellChip(cell, face, Carving.tag(1, 0.5, 0.5));
    }

    // ---- act-log ---------------------------------------------------------------------------------------------------

    private static String logged(final Carved c) {
        if (c.log.lacks().isPresent()) return "the log is not whole: " + c.log.lacks().get();
        final List<CellChip> chips = new ArrayList<>();
        for (final Object act : Replay.acts(c.log, new Frame(c.pos, Rotation.NONE))) {
            if (act instanceof CarveStep.Chips x) chips.addAll(x.sample().chips());
        }
        if (c.log.acts().stream().mapToInt(Recording.Act::refused).sum() != c.refused.values().stream().mapToInt(Integer::intValue).sum()) return "the log does not tell which chips were refused";
        if (!c.log.left().equals(Optional.of(c.left))) return "the log does not hold the piece as it was left";
        if (!chips.equals(c.chips)) return "the log holds " + chips.size() + " chips of " + c.chips.size() + ", or in another order";
        final List<Integer> ticks = c.log.acts().stream().map(Recording.Act::at).toList();
        return ticks.equals(c.ticks) ? null : "the log's times are not when the chips were made";
    }

    // ---- act-replay ------------------------------------------------------------------------------------------------

    /** One turn after another at the same place, a new piece each time. */
    private static void replays(final ServerLevel level, final String row, final BlockPos pos, final Carved c, final List<Rotation> turns) {
        CarveRows.later(row, 1, () -> {
            final Rotation turn = turns.get(0);
            final String at = turn.getSerializedName() + ": ";
            final String wrong = lay(level, pos, turn);
            if (wrong != null) return at + wrong;
            // it stands on the same side whichever way the piece is turned: the recording's own eye must judge the chips
            final Replay.Begun b = Replay.begin(Stint.engine(), standing(level, WORKER, pos, NEAR), UUID.randomUUID(), c.log, pos, turn, seq -> Timing.recorded(c.log));
            final Optional<RecordView> r = Stint.engine().at(level.dimension(), pos);
            if (b.replay().isEmpty() || r.isEmpty()) return at + "the replay did not begin: " + b.why();
            CarveStep.TEST_REFUSED.remove(key(r.get()));
            return play(level, row, pos, c, turns, b.replay().get(), r.get());
        });
    }

    private static String play(final ServerLevel level, final String row, final BlockPos pos, final Carved c, final List<Rotation> turns, final Replay replay, final RecordView r) {
        final Rotation turn = turns.get(0);
        final String at = turn.getSerializedName() + ": ";
        final long took = Stint.engine().now() - r.begun();
        if (took > c.took + 20) return at + "the replay goes on past the carving's " + c.took + " ticks";
        replay.tick();
        if (!replay.over()) {
            CarveRows.later(row, 1, () -> play(level, row, pos, c, turns, replay, r));
            return CarveRows.GOING_ON;
        }
        if (replay.stopped().isPresent()) return at + replay.stopped().get();
        if (Stint.engine().at(level.dimension(), pos).isPresent()) return at + "every act was played and the stint goes on";
        if (took != c.took) return at + "it took " + took + " ticks, the carving " + c.took;
        final Map<CellReplay.Reason, Integer> refused = CarveStep.TEST_REFUSED.getOrDefault(key(r), Map.of());
        if (!refused.equals(c.refused)) return at + "the chips refused were " + refused + ", in the carving " + c.refused;
        if (!grid(level, pos).mask().equals(Turn.cells(c.left, turn))) return at + "the two pieces do not match cell for cell";
        if (turns.size() == 1) return null;
        replays(level, row, pos, c, turns.subList(1, turns.size()));
        return CarveRows.GOING_ON;
    }

    // ---- act-resume ------------------------------------------------------------------------------------------------

    /** Played up to its middle; then the server's records are saved and read again, or another player has a hand in it. */
    private static String halfway(final ServerLevel level, final String row, final BlockPos pos, final Carved c, final boolean restart) {
        final Rotation turn = Rotation.CLOCKWISE_90;
        final String wrong = lay(level, pos, turn);
        if (wrong != null) return wrong;
        final UUID id = UUID.randomUUID();
        final Replay.Begun b = Replay.begin(Stint.engine(), standing(level, WORKER, pos, NEAR), id, c.log, pos, turn, seq -> Timing.recorded(c.log));
        if (b.replay().isEmpty()) return "the replay did not begin: " + b.why();
        return toTheMiddle(level, row, pos, c, id, b.replay().get(), restart);
    }

    private static String toTheMiddle(final ServerLevel level, final String row, final BlockPos pos, final Carved c, final UUID id, final Replay replay, final boolean restart) {
        replay.tick();
        if (replay.over()) return "it was over before its middle: " + replay.stopped();
        if (replay.elapsed() < c.took / 2) {
            CarveRows.later(row, 1, () -> toTheMiddle(level, row, pos, c, id, replay, restart));
            return CarveRows.GOING_ON;
        }
        final int half = grid(level, pos).mask().count();
        if (half == c.left.count() || half == N * N * 2 * N) return "nothing is half done in the middle: " + half + " cells";
        final FakePlayer worker = standing(level, WORKER, pos, NEAR);
        if (!replayed(level, pos)) return "no client is told that a recording is played there";
        if (restart) {
            Stint.restartForTest();
            if (!Replay.resume(Stint.engine(), worker, UUID.randomUUID(), c.log, pos).why().equals(TAKEN)) return "another recording went on with it";
            final Replay.Begun b = Replay.resume(Stint.engine(), worker, id, c.log, pos, seq -> Timing.recorded(c.log));
            if (b.replay().isEmpty()) return "after a restart it did not go on: " + b.why();
            if (b.replay().get().elapsed() != replay.elapsed()) return "after a restart it stands at tick " + b.replay().get().elapsed() + ", not " + replay.elapsed();
            CarveRows.later(row, 1, () -> rest(level, row, pos, c, b.replay().get()));
            return CarveRows.GOING_ON;
        }
        replay.leave();
        final RecordView r = Stint.engine().at(level.dimension(), pos).orElse(null);
        if (r == null || !r.holders().isEmpty()) return "the worker did not let go of it, or took it along";
        final FakePlayer other = standing(level, CARVER, pos, NEAR);
        Stint.engine().touch(other, new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        final CellGrid g = grid(level, pos);
        final CellMask guide = Turn.cells(GUIDE, Rotation.CLOCKWISE_90);
        int cell = 0;
        while (guide.has(cell) || !g.solid(cell) || !g.open(cell, Direction.SOUTH)) cell++;
        final CellChip one = new CellChip(cell, Direction.SOUTH, Carving.tag(1, 0.5, 0.5));
        Stint.CARVE_PICKS.replayForTest(other, r, new PickSample(Optional.of(new Anchor.Face(pos, Direction.SOUTH, 0.5F, 0.5F)), one.face(), one.cell(), 0, List.of(one)), ++stroke);
        if (grid(level, pos).solid(cell)) return "the other player's chip was not taken";
        if (replayed(level, pos)) return "clients still take the other player's work for a recording played";
        final int left = grid(level, pos).mask().count();
        replay.tick();
        if (!replay.stopped().equals(Optional.of(TAKEN))) return "it goes on with what another player worked on: " + replay.stopped();
        if (!Replay.resume(Stint.engine(), worker, id, c.log, pos).why().equals(TAKEN)) return "it was taken up again after another player worked on it";
        if (grid(level, pos).mask().count() != left) return "it took more of the piece all the same";
        return Stint.engine().at(level.dimension(), pos).isPresent() ? null : "the work was not left as it stands";
    }

    private static boolean replayed(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().file().at(level.dimension(), pos).filter(Stint.senderForTest()::replayedForTest).isPresent();
    }

    private static final String TAKEN = "somebody else went on with the work";

    private static String rest(final ServerLevel level, final String row, final BlockPos pos, final Carved c, final Replay replay) {
        replay.tick();
        if (!replay.over()) {
            CarveRows.later(row, 1, () -> rest(level, row, pos, c, replay));
            return CarveRows.GOING_ON;
        }
        if (replay.stopped().isPresent()) return "after a restart: " + replay.stopped().get();
        if (replay.elapsed() != c.took) return "it took " + replay.elapsed() + " ticks of work, the carving " + c.took;
        if (!grid(level, pos).mask().equals(Turn.cells(c.left, Rotation.CLOCKWISE_90))) return "after a restart the two pieces do not match cell for cell";
        return halfway(level, row, CarveRows.place(level, RESUME_SLOT + 2), c, false);
    }

    // ---- act-refused -----------------------------------------------------------------------------------------------

    private static String refused(final ServerLevel level, final BlockPos pos, final Carved c) {
        final FakePlayer worker = standing(level, WORKER, pos, NEAR);
        final Rotation turn = Rotation.CLOCKWISE_90;
        String wrong = lay(level, pos, turn);
        if (wrong != null) return wrong;
        // to be carved another way round than it is said to stand
        wrong = begins(level, pos, c, worker, Rotation.CLOCKWISE_180, "the piece is to be carved into something else");
        if (wrong != null) return wrong;
        // control: said rightly, it begins; and a second on the same piece does not
        final Replay.Begun right = Replay.begin(Stint.engine(), worker, c.log, pos, turn);
        if (right.replay().isEmpty()) return "on a piece like the recorded one it did not begin: " + right.why();
        if (!Replay.begin(Stint.engine(), worker, c.log, pos, turn).why().equals("a stint is on that piece already")) return "a second replay began on the same piece";
        Stint.engine().file().at(level.dimension(), pos).ifPresent(Stint.engine()::prune);
        // lifted off half worked and put down: its stint is on the piece, and there is no record of it
        wrong = lay(level, pos, turn);
        if (wrong != null) return wrong;
        final CompoundTag half = Workpiece.at(level, pos).orElseThrow().saveWithoutMetadata(level.registryAccess());
        half.put("work", new CompoundTag());
        Workpiece.at(level, pos).orElseThrow().loadWithComponents(half, level.registryAccess());
        wrong = begins(level, pos, c, worker, turn, "a stint is on that piece already");
        if (wrong != null) return wrong;
        // one cell gone before it starts
        wrong = lay(level, pos, turn);
        if (wrong != null) return wrong;
        final Workpiece.Entity e = Workpiece.at(level, pos).orElseThrow();
        e.changed(e.grid().remove(IntArrayList.of(0)));
        return begins(level, pos, c, worker, turn, "the piece does not start as the recorded one did");
    }

    /** That a replay does not begin, for this reason, and leaves no stint behind. */
    private static String begins(final ServerLevel level, final BlockPos pos, final Carved c, final FakePlayer worker, final Rotation turn, final String why) {
        final Replay.Begun b = Replay.begin(Stint.engine(), worker, c.log, pos, turn);
        if (b.replay().isPresent()) return "it began, though " + why;
        if (!b.why().equals(why)) return "it was refused because " + b.why() + ", not because " + why;
        return Stint.engine().at(level.dimension(), pos).isEmpty() ? null : "refused, it left a stint begun";
    }
}
