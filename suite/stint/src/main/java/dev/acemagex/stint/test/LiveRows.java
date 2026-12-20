package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.record.RecordFile;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.run.Sessions;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/**
 * Stint 0.9.0's server rows for live sessions (docs/api-sketch-live-sessions.md, 7.3), {@code /stint test row
 * live-<name>}: each stakes its own 8 by 2 by 8 plot over the corner of four chunks it keeps loaded itself, plays the toy
 * mechanic ({@link TestLive}) on it with stand-ins, and logs {@code [stint-test] <name> ok} or {@code FAIL <why>}. A row
 * is a script: steps run one after another over server ticks, each waiting for what it needs. A stand-in begins Heddle's
 * activities only under {@code -Dheddle.test=true}. Internal: test only.
 */
public final class LiveRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int Y = 200;
    private static final ResourceLocation PLOT = ResourceLocation.fromNamespaceAndPath("stint", "test/plot");
    private static final ResourceLocation PLOT_REMAINS = ResourceLocation.fromNamespaceAndPath("stint", "test/plot_remains");
    private static final String STEP = "session";
    private static final List<Script> RUNNING = new ArrayList<>();
    /** Each row run takes the next place, so a row run again starts on fresh ground. */
    private static int slot;

    private LiveRows() {
    }

    // ---- a row as a script -----------------------------------------------------------------------------------------

    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    private static void check(final boolean right, final Supplier<String> why) {
        if (!right) throw new Failed(why.get());
    }

    private record Stage(String what, int timeout, BooleanSupplier until, Runnable then) { }

    private static final class Script {
        final String row;
        final ServerLevel level;
        final Deque<Stage> stages = new ArrayDeque<>();
        final List<Runnable> cleanup = new ArrayList<>();
        int waited;
        /** Null while the row plays; then its verdict ("" when right), told once its ground has settled. */
        String verdict;
        int settling;

        Script(final String row, final ServerLevel level) {
            this.row = row;
            this.level = level;
        }

        Script run(final Runnable what) {
            return when("", 1, () -> true, what);
        }

        Script after(final int ticks, final Runnable what) {
            final int[] n = {0};
            return when("", ticks + 5, () -> n[0]++ >= ticks, what);
        }

        Script when(final String what, final int timeout, final BooleanSupplier until, final Runnable then) {
            stages.add(new Stage(what, timeout, until, then));
            return this;
        }

        /**
         * True when it is over. The verdict waits {@link #SETTLE} ticks after the row let its plots go: a server that stops
         * with chunks still being made round a plot spins for ever in the game's own unload queue, and one often stops
         * straight after a row (seen with no stint on the ground at all).
         */
        boolean tick() {
            if (verdict == null) return play();
            if (++settling < SETTLE) return false;
            if (verdict.isEmpty()) CarveRows.ok(row);
            else CarveRows.fail(row, verdict);
            return true;
        }

        private boolean play() {
            try {
                while (!stages.isEmpty()) {
                    final Stage s = stages.peek();
                    if (!s.until().getAsBoolean()) {
                        if (++waited > s.timeout()) throw new Failed("waited " + s.timeout() + " ticks for " + s.what());
                        return false;
                    }
                    stages.poll();
                    waited = 0;
                    s.then().run();
                }
                verdict = "";
            } catch (final Failed f) {
                verdict = f.getMessage();
            } catch (final RuntimeException ex) {
                LOG.error("Stint: row {} threw", row, ex);
                verdict = "threw " + ex;
            }
            for (final Runnable c : cleanup) {
                try {
                    c.run();
                } catch (final RuntimeException ex) {
                    LOG.warn("Stint: row {}'s clean-up threw: {}", row, ex.toString());
                }
            }
            return false;
        }
    }

    public static void tick() {
        for (final Script s : List.copyOf(RUNNING)) if (s.tick()) RUNNING.remove(s);
    }

    // ---- the plot --------------------------------------------------------------------------------------------------

    /** How long the two loading rows' plots are: five chunks in a line. */
    private static final int LONG = 56;
    private static final int SETTLE = 100;

    /**
     * A plot over a chunk corner, its chunks kept loaded by the row. A forced chunk keeps its neighbours within two
     * loaded, so only a {@link #LONG} plot can be loaded in part: forced at its first chunks alone, its last ones go.
     */
    private static final class Plot {
        final ServerLevel level;
        final BlockPos corner;
        final BoundingBox box;
        final List<ChunkPos> chunks = new ArrayList<>();

        Plot(final ServerLevel level, final int length) {
            this.level = level;
            final BlockPos spawn = level.getSharedSpawnPos();
            final int cx = (spawn.getX() >> 4) + 60 + 10 * (slot % 16);
            final int cz = (spawn.getZ() >> 4) + 60 + 10 * (slot / 16);
            slot++;
            this.corner = new BlockPos(cx * 16 - 4, Y, cz * 16 - 4);
            this.box = BoundingBox.fromCorners(corner, corner.offset(length - 1, 1, 7));
            for (int x = cx - 1; x <= box.maxX() >> 4; x++) for (int z = cz - 1; z <= cz; z++) chunks.add(new ChunkPos(x, z));
            for (final ChunkPos c : chunks) {
                level.setChunkForced(c.x, c.z, true);
                level.getChunk(c.x, c.z);
            }
            for (final BlockPos p : BlockPos.betweenClosed(corner.offset(-1, 0, -1), corner.offset(length, 4, 8))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            for (final BlockPos p : BlockPos.betweenClosed(corner.offset(-1, -1, -1), corner.offset(length, -1, 8))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            for (final BlockPos p : BlockPos.betweenClosed(corner, corner.offset(length - 1, 0, 7))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }

        void force(final boolean on) {
            for (final ChunkPos c : chunks) level.setChunkForced(c.x, c.z, on);
        }

        boolean anyLoaded() {
            return chunks.stream().anyMatch(c -> level.getChunkSource().hasChunk(c.x, c.z));
        }

        boolean allLoaded() {
            return chunks.stream().allMatch(c -> level.getChunkSource().hasChunk(c.x, c.z));
        }

        BlockPos far() {
            return new BlockPos(box.maxX(), box.maxY(), box.maxZ());
        }

        /** Forces the chunks at the plot's corner alone. */
        void forceNear() {
            for (final ChunkPos c : chunks) if (c.x == (corner.getX() >> 4)) level.setChunkForced(c.x, c.z, true);
        }

        /** Forces the chunks at the plot's far end, or lets them go. */
        void forceFar(final boolean on) {
            for (final ChunkPos c : chunks) if (c.x > (corner.getX() >> 4)) level.setChunkForced(c.x, c.z, on);
        }

        boolean farLoaded() {
            return level.getChunkSource().hasChunk(box.maxX() >> 4, box.maxZ() >> 4);
        }

        Optional<RecordView> view() {
            return engine().at(level.dimension(), corner);
        }

        TargetIdentity id() {
            return view().orElseThrow(() -> new Failed("there is no record on the plot")).identity();
        }

        TestLive.Counter counter() {
            return engine().live(id(), TestLive.Counter.class).orElseThrow(() -> new Failed("no live state in memory"));
        }

        Rec rec() {
            return engine().file().get(id()).orElseThrow();
        }

        /** What the hooks of this plot's record heard; asked by its place, so it answers after the record has gone too. */
        List<String> heard() {
            for (final var e : TestLive.LOG.entrySet()) {
                if (e.getKey().contains(corner.getX() + "," + corner.getY() + "," + corner.getZ()) || e.getKey().equals(key)) return List.copyOf(e.getValue());
            }
            return List.of();
        }

        /** The record's key, noted when a stint begins. */
        String key = "";

        long heard(final String start) {
            return heard().stream().filter(s -> s.startsWith(start)).count();
        }

        long deadline() {
            return view().orElseThrow().steps().stream().filter(s -> s.id().equals(STEP)).findFirst().orElseThrow().deadline().orElse(-1);
        }
    }

    private static Engine engine() {
        return Stint.engine();
    }

    private static FakePlayer standIn(final Plot plot, final String name) {
        final FakePlayer p = FakePlayerFactory.get(plot.level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        p.moveTo(plot.corner.getX() + 4.5, plot.corner.getY() + 2, plot.corner.getZ() + 4.5, 0F, 0F);
        p.getInventory().clearContent();
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        // a session left by a row that restarted Stint's engine is nobody's: ended, or this one could not begin
        for (final var v : List.copyOf(HeddleApi.activities().list(p))) HeddleApi.activities().get(p, v.kind(), v.key()).ifPresent(Activity::end);
        return p;
    }

    private static String said(final StintStart s) {
        return s instanceof StintStart.Refused r ? "refused: " + r.reason().getString() : s.getClass().getSimpleName();
    }

    private static StintStart begin(final Plot plot, final FakePlayer p, final ResourceLocation file, final Object args) {
        final StintStart s = engine().begin(p, file, new Touched.Box(plot.box), args);
        plot.view().ifPresent(v -> plot.key = v.identity().asKey());
        return s;
    }

    /** Begins the toy on the plot, or fails the row. */
    private static void begun(final Plot plot, final FakePlayer p, final TestLive.Begin how) {
        final StintStart s = begin(plot, p, PLOT, how);
        check(s instanceof StintStart.Begun, () -> "begin answered " + said(s));
    }

    private static StintStart touch(final Plot plot, final FakePlayer p) {
        return engine().touch(p, new Touched.Block(plot.corner, Direction.UP, Vec3.atCenterOf(plot.corner)));
    }

    private static ActResult act(final Plot plot, final FakePlayer p, final int n) {
        return engine().act(p, plot.id(), STEP, new TestLive.Act(n), ActSource.SERVER);
    }

    private static String said(final ActResult r) {
        return r instanceof ActResult.Refused no ? no.reason().getString() : "taken";
    }

    /** The translation key of a refusal, or its text. */
    private static String key(final net.minecraft.network.chat.Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : c.getString();
    }

    private static void refused(final ActResult r, final String key) {
        check(r instanceof ActResult.Refused no && key(no.reason()).equals(key), () -> "the act was " + said(r) + ", not refused as " + key);
    }

    private static void leave(final Plot plot, final FakePlayer p) {
        final Optional<Activity> a = Sessions.activity(p, plot.id().asKey());
        check(a.isPresent(), () -> p.getScoreboardName() + " has no session to leave");
        a.get().end();
    }

    private static Block at(final Plot plot, final BlockPos pos) {
        return plot.level.getBlockState(pos).getBlock();
    }

    // ---- the rows --------------------------------------------------------------------------------------------------

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String row) {
        if (!row.startsWith("live-")) return false;
        final Script s = new Script(row, level);
        final Plot plot = new Plot(level, List.of("live-deadline-unloaded", "live-unloading", "live-disturb-away").contains(row) ? LONG : 8);
        s.cleanup.add(() -> {
            if (plot.allLoaded()) plot.view().ifPresent(v -> engine().prune(plot.rec()));
            plot.force(false);
        });
        final FakePlayer a = standIn(plot, "live_a");
        switch (row) {
            case "live-begin" -> liveBegin(s, plot, a);
            case "live-begin-grass" -> grass(s, plot, a);
            case "live-begin-throws" -> throwsAtBegin(s, plot, a);
            case "live-tick-held" -> tickHeld(s, plot, a);
            case "live-still-unheld" -> stillUnheld(s, plot, a);
            case "live-act-world" -> worldAct(s, plot, a);
            case "live-pass-act" -> passAct(s, plot, a);
            case "live-pass-tick" -> passTick(s, plot, a);
            case "live-deadline-unloaded" -> deadlineUnloaded(s, plot, a);
            case "live-unloading" -> unloading(s, plot, a);
            case "live-disturb" -> disturb(s, plot, a);
            case "live-disturb-inside" -> disturbInside(s, plot, a);
            case "live-placed-over" -> placedOver(s, plot, a);
            case "live-changed-while-down" -> changedWhileDown(s, plot, a);
            case "live-mended" -> mended(s, plot, a);
            case "live-disturb-away" -> disturbAway(s, plot, a);
            case "live-in-play" -> inPlay(s, plot, a);
            case "live-checkpoint" -> checkpoint(s, plot, a);
            case "live-restart" -> restart(s, plot, a);
            case "live-save-real" -> saveReal(s, plot, a);
            case "live-save-50" -> save50(s, plot, a);
            case "live-join" -> join(s, plot, a);
            case "live-join-refused" -> joinRefused(s, plot, a);
            case "live-full" -> full(s, plot, a);
            case "live-act-order" -> actOrder(s, plot, a);
            case "live-act-watcher" -> actWatcher(s, plot, a);
            case "live-one-leaves" -> oneLeaves(s, plot, a);
            case "live-last-leaves" -> lastLeaves(s, plot, a);
            case "live-idle" -> idle(s, plot, a);
            case "live-finished-late" -> finishedLate(s, plot, a);
            case "live-kinds" -> kinds(s, plot, a);
            case "live-view-watcher" -> viewWatcher(s, plot, a);
            case "live-view-joiner" -> viewJoiner(s, plot, a);
            case "live-act-rate" -> actRate(s, plot, a);
            case "live-act-client" -> actClient(s, plot, a);
            case "live-remains" -> remains(s, plot, a);
            default -> {
                plot.force(false);
                return false;
            }
        }
        RUNNING.add(s);
        return true;
    }

    private static void liveBegin(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            final StintStart wrong = begin(plot, a, PLOT, "not a toy's arguments");
            check(wrong instanceof StintStart.Refused, () -> "arguments of another type were answered " + said(wrong));
            check(plot.view().isEmpty(), () -> "a refused begin left a record");
            begun(plot, a, TestLive.Begin.of(400));
            final long now = engine().now();
            check(plot.deadline() == now + 400, () -> "the deadline is " + (plot.deadline() - now) + " ticks on, not the mechanic's 400");
            check(at(plot, plot.corner) == Blocks.LAPIS_BLOCK, () -> "begun placed no marker");
            check(plot.heard().equals(List.of("begun by live_a ticks=0")), () -> "heard " + plot.heard());
        }).after(3, () -> check(plot.heard().size() == 3 && plot.heard().get(1).equals("tick 1, player=false last=none") && plot.heard().get(2).equals("tick 2, player=false last=1"), () -> "heard " + plot.heard()));
    }

    private static void grass(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            for (final BlockPos p : BlockPos.betweenClosed(plot.corner, plot.corner.offset(7, 0, 7))) plot.level.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    final BlockPos p = plot.corner.offset(x, 1, z);
                    switch ((x + z) % 3) {
                        case 0 -> plot.level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                        case 1 -> plot.level.setBlock(p, Blocks.POPPY.defaultBlockState(), 2);
                        default -> {
                            plot.level.setBlock(p, Blocks.TALL_GRASS.defaultBlockState(), 2 | 16);
                            plot.level.setBlock(p.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
                        }
                    }
                }
            }
            begun(plot, a, new TestLive.Begin(400, 1000, 1000, 0, "replace"));
        }).after(30, () -> {
            check(plot.view().isPresent(), () -> "the plot failed by its own blocks: " + plot.heard());
            for (final BlockPos p : BlockPos.betweenClosed(plot.corner, plot.corner.offset(7, 1, 7))) {
                final Block want = p.getY() == plot.corner.getY() ? Blocks.SMOOTH_STONE : Blocks.AIR;
                check(at(plot, p) == want, () -> "at " + p.toShortString() + " stands " + at(plot, p));
            }
        });
    }

    private static void throwsAtBegin(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            final StintStart r = begin(plot, a, PLOT, new TestLive.Begin(400, 20, 10, 0, "broke"));
            check(r instanceof StintStart.Refused, () -> "a begin that threw was answered " + said(r));
            check(plot.view().isEmpty(), () -> "a begin that threw left a record");
        });
        // its key was never readable from a record: found by the corner the stand-in began it on
        s.run(() -> check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "ended did not put the place in order"));
    }

    private static void tickHeld(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(70, () -> {
            final TestLive.Counter c = plot.counter();
            check(c.ticks >= 65 && c.ticks <= 75, () -> "after 70 ticks it counted " + c.ticks);
            check(c.placed == 3, () -> "it placed " + c.placed + " blocks, not 3");
            check(at(plot, plot.corner.offset(3, 0, 0)) == Blocks.COBBLESTONE, () -> "its third block is not there");
            check(plot.view().isPresent() && plot.heard("ended") == 0, () -> "its own blocks ended it: " + plot.heard());
        });
    }

    private static void stillUnheld(final Script s, final Plot plot, final FakePlayer a) {
        final long[] seen = new long[2];
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(30, () -> {
            leave(plot, a);
            seen[0] = plot.counter().ticks;
            seen[1] = plot.deadline();
            check(seen[0] > 20, () -> "it counted " + seen[0] + " before anyone left");
            final long kept = plot.rec().live.getCompound("value").getLong("ticks");
            check(kept == seen[0], () -> "the checkpoint holds " + kept + " ticks, and the session had " + seen[0]);
        }).after(60, () -> {
            check(plot.counter().ticks == seen[0], () -> "unheld, it went from " + seen[0] + " to " + plot.counter().ticks);
            check(plot.deadline() == seen[1], () -> "its deadline moved");
            final StintStart again = touch(plot, a);
            check(again instanceof StintStart.Resumed, () -> "taking it up again was answered " + said(again));
        }).after(20, () -> check(plot.counter().ticks > seen[0] + 10, () -> "taken up again, it stands at " + plot.counter().ticks));
    }

    private static void worldAct(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            final ActResult r = engine().worldAct(plot.id(), STEP, new TestLive.Act(2));
            check(r instanceof ActResult.Taken, () -> "a world act on a held plot was " + said(r));
            check(plot.counter().total == 2 && plot.counter().order.equals(List.of("world")), () -> "total " + plot.counter().total + ", order " + plot.counter().order);
            refused(engine().worldAct(plot.id(), STEP, "not an act"), "stint.act.wrong_type");
            leave(plot, a);
            refused(engine().worldAct(plot.id(), STEP, new TestLive.Act(2)), "stint.act.unheld");
            refused(act(plot, a, 1), "stint.act.not_holder");
            check(plot.counter().total == 2, () -> "a refused act counted");
        });
    }

    private static void passAct(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, new TestLive.Begin(4000, 1000, 5, 0, ""));
            act(plot, a, 7);
            check(plot.counter().total == 0, () -> "an act the toy refuses counted");
            act(plot, a, 3);
            check(plot.view().isPresent(), () -> "it ended at 3 of 5");
            act(plot, a, 3);
            completed(plot);
        });
    }

    private static void completed(final Plot plot) {
        check(plot.view().isEmpty(), () -> "the record is still there");
        check(plot.heard("ended") == 1 && plot.heard().stream().anyMatch(x -> x.startsWith("ended COMPLETED alive=true watched=true")), () -> "heard " + plot.heard());
        check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "ended placed nothing");
    }

    private static void passTick(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> begun(plot, a, new TestLive.Begin(4000, 1000, 1000, 40, ""))).when("the toy to pass on its tick", 80, () -> plot.view().isEmpty(), () -> {
            completed(plot);
            check(plot.heard("pass from a tick, player=false") == 1, () -> "heard " + plot.heard());
        });
    }

    private static void deadlineUnloaded(final Script s, final Plot plot, final FakePlayer a) {
        final long[] deadline = new long[1];
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(1000));
            deadline[0] = plot.deadline();
            leave(plot, a);
            plot.force(false);
        }).when("the plot to unload", 900, () -> !plot.anyLoaded(), () -> check(engine().now() < deadline[0], () -> "the plot unloaded only after its deadline"))
                .when("the deadline to pass", 1100, () -> engine().now() > deadline[0] + 5, () -> {
                    check(plot.view().isPresent(), () -> "it ended with nothing loaded");
                    // its corner's end comes back alone: the deadline has passed, and half of the plot is missing
                    plot.forceNear();
                }).when("the corner to load", 400, () -> plot.level.getChunkSource().hasChunk(plot.corner.getX() >> 4, plot.corner.getZ() >> 4), () -> { })
                .after(60, () -> {
                    check(!plot.farLoaded(), () -> "the whole plot loaded: the row shows nothing");
                    check(plot.view().isPresent() && plot.heard("ended") == 0, () -> "it ended with part of the plot missing: " + plot.heard());
                    plot.forceFar(true);
                });
        s.when("the deadline to be found", 400, () -> plot.view().isEmpty(), () -> {
            check(plot.heard().stream().anyMatch(x -> x.startsWith("ended FAILED alive=true watched=true")), () -> "heard " + plot.heard());
            check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "ended did not reach the plot's far corner");
        });
    }

    private static void unloading(final Script s, final Plot plot, final FakePlayer a) {
        final long[] ticks = new long[1];
        final TestLive.Counter[] held = new TestLive.Counter[1];
        // held all the while: first its far end stops being loaded (near loaded chunks the game keeps it, and tells no
        // unload), and the session stands still; then the whole plot goes, and the mechanic is told
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(40000));
            held[0] = plot.counter();
        }).after(30, () -> plot.forceFar(false)).when("the plot's far end to go", 2400, () -> !plot.farLoaded(), () -> ticks[0] = held[0].ticks).after(30, () -> {
            check(ticks[0] > 20 && held[0].ticks == ticks[0], () -> "held with part of the plot missing, it went from " + ticks[0] + " to " + held[0].ticks);
            refused(act(plot, a, 1), "stint.act.not_loaded");
            check(engine().live(plot.id(), TestLive.Counter.class).isEmpty(), () -> "the state can be read with part of the plot missing");
            leave(plot, a);
            final StintStart r = touch(plot, a);
            check(r instanceof StintStart.Refused, () -> "a touch on a plot partly unloaded was answered " + said(r));
            refused(engine().worldAct(plot.id(), STEP, new TestLive.Act(1)), "stint.act.not_loaded");
            check(engine().unreachable(plot.rec()), () -> "a reset would be taken with part of the plot missing");
            plot.force(false);
            // a pause before it comes back: chunks forced again while the game still unloads them leave its unload queue
            // turning for ever as the server stops (seen with no stint on the plot at all)
        }).when("the mechanic to be told of the unload", 2400, () -> plot.heard("unloading") > 0 && !plot.anyLoaded(), () -> { }).after(100, () -> {
            check(plot.heard("unloading ticks=" + ticks[0]) == 1 && plot.heard("loaded") == 0, () -> "heard " + plot.heard());
            plot.force(true);
        }).when("the plot to be whole again", 400, () -> plot.heard("loaded") > 0, () -> { }).after(5, () -> {
            check(plot.heard("unloading") == 1, () -> "heard " + plot.heard());
            check(plot.heard("loaded ticks=" + ticks[0] + " held=false") == 1, () -> "heard " + plot.heard());
            check(plot.view().isPresent(), () -> "it failed as it came back");
            check(at(plot, plot.corner) == Blocks.LAPIS_BLOCK, () -> "a block was placed while the plot unloaded");
            check(plot.counter().ticks == ticks[0], () -> "it ticked unheld");
        });
    }

    private static void disturb(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            plot.counter().rough = true;
        }).after(5, () -> plot.level.setBlock(plot.corner.offset(2, 0, 2), Blocks.DIRT.defaultBlockState(), 3)).when("the plot to fail", 100, () -> plot.view().isEmpty(), () -> {
            check(plot.heard("ended") == 1, () -> "ended was heard " + plot.heard("ended") + " times: " + plot.heard());
            check(plot.heard().stream().anyMatch(x -> x.startsWith("ended FAILED alive=true watched=true")), () -> "heard " + plot.heard());
            check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "ended placed nothing");
            check(Sessions.activity(a, plot.key).isEmpty(), () -> "its holder's session still runs");
        });
    }

    private static void disturbInside(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            plot.counter().nextTick = ctx -> byHand(plot, ctx, "tick over");
        }).when("the plot to fail", 100, () -> plot.view().isEmpty(), () -> endedAfter(plot, "tick over"));
        // and inside the deadline, whose own end comes first
        final Plot other = another(s, plot);
        s.run(() -> {
            begun(other, a, TestLive.Begin.of(20));
            other.counter().atDeadline = ctx -> {
                refused(engine().worldAct(other.id(), STEP, new TestLive.Act(1)), "stint.act.busy");
                byHand(other, ctx, "deadline over");
            };
        }).when("the second plot to fail", 100, () -> other.view().isEmpty(), () -> endedAfter(other, "deadline over"));
    }

    /** A change nobody declared, made inside the mechanic's call: the stint ends for it only once the call is over. */
    private static void byHand(final Plot plot, final dev.acemagex.stint.api.LiveContext<?, ?, ?> ctx, final String what) {
        ctx.level().setBlock(plot.corner.offset(2, 0, 2), Blocks.DIRT.defaultBlockState(), 3);
        TestLive.log(ctx, what + " alive=" + plot.view().isPresent());
    }

    private static void endedAfter(final Plot plot, final String what) {
        final List<String> heard = plot.heard();
        final int over = heard.indexOf(what + " alive=true");
        check(over >= 0 && over == heard.size() - 2 && heard.get(heard.size() - 1).startsWith("ended FAILED alive=true watched=true"), () -> "heard " + heard);
    }

    /** A second plot for the same row. */
    private static Plot another(final Script s, final Plot plot) {
        return another(s, plot, 8);
    }

    private static Plot another(final Script s, final Plot plot, final int length) {
        final Plot other = new Plot(plot.level, length);
        s.cleanup.add(() -> {
            other.view().ifPresent(v -> engine().prune(other.rec()));
            other.force(false);
        });
        return other;
    }

    /** A block put where nothing was expected, then the mechanic's own there in the same call: the mechanic's is what is expected. */
    private static void placedOver(final Script s, final Plot plot, final FakePlayer a) {
        final BlockPos at = plot.corner.offset(3, 1, 3);
        s.run(() -> {
            begun(plot, a, new TestLive.Begin(4000, 100000, 1000, 0, ""));
            plot.counter().nextTick = ctx -> {
                ctx.level().setBlock(at, Blocks.DIRT.defaultBlockState(), 3);
                ctx.place(at, Blocks.GLASS.defaultBlockState());
            };
        }).after(5, () -> {
            check(at(plot, at) == Blocks.GLASS && plot.rec().expected.at(at).is(Blocks.GLASS), () -> "there stands " + at(plot, at) + ", and " + plot.rec().expected.at(at) + " is expected");
            Stint.restartForTest();
        }).when("the session to be read back", 40, () -> plot.heard("loaded") > 0, () -> check(plot.view().isPresent(), () -> "it failed as changed while the server was down"));
    }

    /** A plot changed while the server was down fails as it comes back, and its mechanic hears it with the whole plot there. */
    private static void changedWhileDown(final Script s, final Plot plot, final FakePlayer a) {
        final long[] ticks = new long[1];
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(10, () -> {
            ticks[0] = plot.counter().ticks;
            Stint.restartForTest();
            plot.level.setBlock(plot.corner.offset(5, 0, 5), Blocks.DIRT.defaultBlockState(), 2);
        }).when("the plot to fail", 40, () -> plot.view().isEmpty(), () -> {
            check(plot.heard("loaded") == 0 && plot.heard("ended FAILED alive=true watched=true ticks=" + ticks[0]) == 1, () -> "it had " + ticks[0] + " ticks, and heard " + plot.heard());
            check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "its mechanic did not put the place in order");
        });
    }

    /** No data at the start, as from a broken pack; a reload that mends it brings the session back. */
    private static void mended(final Script s, final Plot plot, final FakePlayer a) {
        final long[] ticks = new long[1];
        // a second one's deadline passes while there is no data to meet it with
        final Plot late = another(s, plot);
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            begun(late, standIn(late, "live_b"), TestLive.Begin.of(25));
        }).after(10, () -> {
            ticks[0] = plot.counter().ticks;
            Stint.noDataForTest();
            Stint.restartForTest();
        }).after(30, () -> {
            check(plot.heard("loaded") == 0 && plot.view().isPresent() && late.view().isPresent(), () -> "with no data it heard " + plot.heard() + " and " + late.heard());
            Stint.reloadForTest();
            check(late.view().isEmpty() && late.heard("ended FAILED alive=true watched=true") == 1, () -> "mended, the deadline passed meanwhile was not met: " + late.heard());
            check(plot.heard("loaded ticks=" + ticks[0] + " held=false") == 1, () -> "mended, it heard " + plot.heard());
            final StintStart r = touch(plot, a);
            check(r instanceof StintStart.Resumed, () -> "taking it up was answered " + said(r));
        }).after(10, () -> check(plot.counter().ticks > ticks[0], () -> "mended, it does not tick"));
        // and one in memory all the while, held, its deadline passing while its data does not load
        final Plot held = another(s, plot);
        // and one with time left: its watchers are shown it again
        final Plot shownAgain = another(s, plot);
        s.run(() -> {
            begun(shownAgain, standIn(shownAgain, "live_d"), new TestLive.Begin(4000, 100000, 1000, 0, ""));
            watcher(shownAgain, "live_x");
            begun(held, standIn(held, "live_c"), TestLive.Begin.of(25));
            watcher(held, "live_w");
            Stint.noDataForTest();
        }).after(40, () -> {
            check(held.view().isPresent(), () -> "it ended with no data");
            Stint.reloadForTest();
            check(shownAgain.view().isPresent(), () -> "a session with time left ended");
            check(held.view().isEmpty() && held.heard("ended FAILED alive=true watched=true") == 1, () -> "mended, a held session's deadline was not met: " + held.heard());
        }).after(2, () -> {
            // the reload again, its messages read on their own
            dev.acemagex.stint.net.Sender.clearForTest("live_x");
            Stint.reloadForTest();
        }).after(3, () -> {
            final List<String> got = dev.acemagex.stint.net.Sender.sentForTest("live_x");
            final int sum = got.indexOf(got.stream().filter(x -> x.startsWith("summary ")).findFirst().orElse(""));
            check(sum >= 0 && got.size() > sum + 1 && got.get(got.size() - 1).startsWith("live "), () -> "after a reload a watcher was sent " + got);
        });
    }

    /** A plot disturbed while its far end is not loaded ends only when all of it is. */
    private static void disturbAway(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> begun(plot, a, TestLive.Begin.of(40000))).after(5, () -> plot.forceFar(false)).when("the plot's far end to go", 2400, () -> !plot.farLoaded(), () ->
                plot.level.setBlock(plot.corner.offset(1, 0, 1), Blocks.DIRT.defaultBlockState(), 3)).after(40, () -> {
                    check(plot.view().isPresent() && plot.heard("ended") == 0, () -> "it ended with part of the plot missing: " + plot.heard());
                    plot.forceFar(true);
                }).when("the plot to fail", 400, () -> plot.view().isEmpty(), () -> {
                    check(plot.heard("ended FAILED alive=true watched=true") == 1, () -> "heard " + plot.heard());
                    check(at(plot, plot.far()) == Blocks.GOLD_BLOCK, () -> "ended did not reach the plot's far corner");
                });
        // water into the air above another's: it counts by its cause alone, so nothing finds it again once all of the plot
        // has gone and come back
        final Plot wet = another(s, plot, LONG);
        s.run(() -> {
            begun(wet, a, TestLive.Begin.of(40000));
            wet.forceFar(false);
        }).when("the wet plot's far end to go", 2400, () -> !wet.farLoaded(), () -> wet.level.setBlock(wet.corner.offset(1, 1, 1), Blocks.WATER.defaultBlockState(), 3)).after(40, () -> {
            check(wet.view().isPresent() && wet.heard("ended") == 0, () -> "it ended with part of the plot missing: " + wet.heard());
            // the first plot too: forced chunks this near keep these half there, and the game never tells their unload
            plot.force(false);
            wet.force(false);
        }).when("the wet plot to unload", 2400, () -> wet.heard("unloading") > 0 && !wet.anyLoaded(), () -> { }).after(100, () -> wet.force(true))
                .when("the wet plot to fail", 400, () -> wet.view().isEmpty(), () -> check(wet.heard("ended FAILED alive=true watched=true") == 1, () -> "heard " + wet.heard()));
    }

    /** Arguments given to a stint already in play are ignored; a touch whose live step breaks is refused; a miss on a tick ends the stint. */
    private static void inPlay(final Script s, final Plot plot, final FakePlayer a) {
        final ResourceLocation file = ResourceLocation.fromNamespaceAndPath("stint", "test/plot_input");
        final net.minecraft.world.item.ItemStack stick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
        final Plot other = another(s, plot);
        s.run(() -> {
            final StintStart first = begin(plot, a, file, TestLive.Begin.of(400));
            check(first instanceof StintStart.Begun && plot.heard().isEmpty(), () -> "with no stick it was answered " + said(first) + ", heard " + plot.heard());
            a.getInventory().add(stick.copy());
            final StintStart second = begin(plot, a, file, TestLive.Begin.of(400));
            check(second instanceof StintStart.Resumed, () -> "begun again in play it was answered " + said(second));
            check(plot.heard().equals(List.of("begun by live_a ticks=0 no args")), () -> "heard " + plot.heard());
            plot.counter().nextTick = ctx -> ctx.fail(0.5);
        }).after(5, () -> {
            check(plot.view().isEmpty() && plot.heard("ended COMPLETED") == 1, () -> "a miss on a tick left it, heard " + plot.heard());
            final StintStart first = begin(other, a, file, TestLive.Begin.of(400));
            check(first instanceof StintStart.Begun, () -> "the second plot was answered " + said(first));
            a.getInventory().add(stick.copy());
            a.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARRIER));
            final StintStart r = touch(other, a);
            check(r instanceof StintStart.Refused, () -> "a touch whose live step broke was answered " + said(r));
        });
    }

    /** The mechanic writes its state itself, and one its codec refuses leaves the last good one in the record. */
    private static void checkpoint(final Script s, final Plot plot, final FakePlayer a) {
        final long[] good = new long[2];
        final Supplier<Long> kept = () -> plot.rec().live.getCompound("value").getLong("ticks");
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(10, () -> {
            good[1] = kept.get(); // 0, or what the world's own save has just written
            plot.counter().nextTick = dev.acemagex.stint.api.LiveContext::checkpoint;
        }).after(3, () -> {
            good[0] = kept.get();
            check(good[0] > 5 && good[0] > good[1] && good[0] <= plot.counter().ticks, () -> "asked for on a tick, the checkpoint holds " + good[0] + " ticks of " + plot.counter().ticks);
            plot.counter().pad = TestLive.REFUSED;
        }).after(10, () -> {
            leave(plot, a);
            check(kept.get() == good[0], () -> "a state its codec refuses was written over the last good one: " + kept.get() + " ticks, not " + good[0]);
            check(plot.view().isPresent() && plot.heard("ended") == 0, () -> "a state its codec refuses ended the stint");
            Stint.restartForTest();
        }).when("the session to be read back", 40, () -> plot.heard("loaded") > 0, () ->
                check(plot.heard("loaded ticks=" + good[0] + " held=false") == 1, () -> "read back, it is not the last good one, " + good[0] + " ticks: " + plot.heard()));
    }

    private static void restart(final Script s, final Plot plot, final FakePlayer a) {
        final long[] ticks = new long[1];
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(30, () -> {
            ticks[0] = plot.counter().ticks;
            Stint.restartForTest();
        }).when("the session to be read back", 40, () -> plot.heard("loaded") > 0, () -> {
            check(plot.heard("loaded ticks=" + ticks[0] + " held=false") == 1, () -> "it had " + ticks[0] + " ticks, and heard " + plot.heard());
        }).after(10, () -> {
            check(plot.counter().ticks == ticks[0], () -> "it ticked with nobody holding");
            final StintStart again = touch(plot, a);
            check(again instanceof StintStart.Resumed, () -> "taking it up was answered " + said(again));
        }).after(10, () -> check(plot.counter().ticks > ticks[0], () -> "taken up after a restart, it does not tick"));
    }

    private static void saveReal(final Script s, final Plot plot, final FakePlayer a) {
        final long[] ticks = new long[1];
        // no block placed and no act: only the state in memory changes, and nothing else marks the record file
        s.run(() -> begun(plot, a, new TestLive.Begin(40000, 100000, 1000, 0, "")))
                .after(5, () -> plot.level.getServer().saveEverything(true, true, true))
                .after(100, () -> {
                    ticks[0] = plot.counter().ticks;
                    plot.level.getServer().saveEverything(true, true, true);
                }).when("the file on disk to hold " + "the counter as it was at the save", 100, () -> onDisk(plot) >= ticks[0] && ticks[0] > 90, () -> { });
    }

    /** The toy's ticks in the record file on disk, or -1. */
    private static long onDisk(final Plot plot) {
        final Path f = plot.level.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve(RecordFile.NAME + ".dat");
        if (!Files.exists(f)) return -1;
        try {
            final CompoundTag t = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()).getCompound("data");
            long best = -1;
            for (final Tag e : t.getList("targets", Tag.TAG_COMPOUND)) {
                final CompoundTag r = (CompoundTag) e;
                if (r.contains("live") && r.getCompound("live").getCompound("value").getInt("every") == 100000) best = Math.max(best, r.getCompound("live").getCompound("value").getLong("ticks"));
            }
            return best;
        } catch (final IOException ex) {
            // being written now: asked again next tick
            return -1;
        }
    }

    private static void save50(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            for (int i = 0; i < 50; i++) {
                final BlockPos c = plot.corner.offset(i % 8, 0, i / 8);
                final BoundingBox one = new BoundingBox(c);
                final StintStart r = engine().begin(a, PLOT, new Touched.Box(one), new TestLive.Begin(40000, 100000, 1000, 0, ""));
                check(r instanceof StintStart.Begun b, () -> "one of the fifty was answered " + said(r));
                final TargetIdentity id = ((StintStart.Begun) r).record().identity();
                engine().live(id, TestLive.Counter.class).orElseThrow().pad = "x".repeat(48 * 1024);
                // an act, so the engine knows the state changed
                engine().act(a, id, STEP, new TestLive.Act(1), ActSource.SERVER);
            }
        }).after(2, () -> {
            final long t0 = System.nanoTime();
            plot.level.getServer().overworld().getDataStorage().save();
            final long ms = (System.nanoTime() - t0) / 1_000_000;
            final long full = engine().file().all().stream().filter(r -> r.live != null && r.live.getCompound("value").getString("pad").length() == 48 * 1024).count();
            check(full == 50, () -> full + " of the 50 states were written");
            LOG.info("[stint-test] live-save-50: 50 live records of 48 KiB saved in {} ms", ms);
            for (final Rec r : List.copyOf(engine().file().all())) if (r.file.equals(PLOT)) engine().prune(r);
        });
    }

    private static void joins(final Plot plot, final FakePlayer p) {
        final StintStart s = touch(plot, p);
        check(s instanceof StintStart.Resumed, () -> p.getScoreboardName() + " joining was answered " + said(s));
    }

    private static int holders(final Plot plot) {
        return plot.view().orElseThrow().holders().size();
    }

    /** {@code n} ticks of a stand-in's own clock: a stand-in is in no level's tick list, so Heddle's activities hear them from the row. */
    private static void clock(final FakePlayer p, final int n) {
        for (int i = 0; i < n; i++) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
    }

    private static void join(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            watcher(plot, "live_w");
            dev.acemagex.stint.net.Sender.clearForTest("live_w");
            joins(plot, b);
            check(holders(plot) == 2, () -> "it has " + holders(plot) + " holders");
            check(plot.heard().get(plot.heard().size() - 1).equals("JOINED live_b holders=2"), () -> "heard " + plot.heard());
            joins(plot, b);
            check(plot.heard("JOINED") == 1, () -> "a holder touching again joined again: " + plot.heard());
        }).after(8, () -> {
            final List<String> got = dev.acemagex.stint.net.Sender.sentForTest("live_w");
            check(got.contains("holders 2"), () -> "a watcher was sent " + got);
            check(views("live_w").stream().anyMatch(x -> x.contains("holders=2")), () -> "no view shows two holders: " + got);
        });
    }

    private static void joinRefused(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            b.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARRIER));
            final StintStart r = touch(plot, b);
            check(r instanceof StintStart.NotThis, () -> "a player its mechanic does not take was answered " + said(r));
            check(holders(plot) == 1 && plot.heard("JOINED") == 0, () -> "that player joined");
            check(Sessions.activity(b, plot.key).isEmpty(), () -> "that player was given a session");
        });
    }

    private static void full(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        final FakePlayer c = standIn(plot, "live_c");
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            joins(plot, b);
            final StintStart r = touch(plot, c);
            check(r instanceof StintStart.Refused no && key(no.reason()).equals("stint.session.full"), () -> "a third in a party of two was answered " + said(r));
            c.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARRIER));
            final StintStart not = touch(plot, c);
            check(not instanceof StintStart.NotThis, () -> "a player its mechanic does not take was answered, on a full plot, " + said(not));
            c.getInventory().clearContent();
            leave(plot, b);
            joins(plot, c);
            check(holders(plot) == 2, () -> "a freed place was not taken");
        });
    }

    private static void actOrder(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            joins(plot, b);
            for (final ActResult r : List.of(act(plot, a, 2), act(plot, b, 3), act(plot, a, 1))) check(r instanceof ActResult.Taken, () -> "a holder's act was " + said(r));
            check(plot.counter().total == 6 && plot.counter().order.equals(List.of("live_a", "live_b", "live_a")), () -> "total " + plot.counter().total + ", order " + plot.counter().order);
        });
    }

    private static void actWatcher(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            final FakePlayer w = watcher(plot, "live_w");
            refused(act(plot, w, 2), "stint.act.not_holder");
            fromClient(clientAct(plot, 2), w);
            check(plot.counter().total == 0, () -> "a watcher's act counted");
        });
    }

    private static void oneLeaves(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        final long[] ticks = new long[1];
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            joins(plot, b);
            // 7 blocks from the plot's edge: within its 8
            b.moveTo(plot.corner.getX() + 8 + 7, plot.corner.getY(), plot.corner.getZ() + 4.5);
            clock(b, 40);
            check(holders(plot) == 2, () -> "a holder 7 blocks away lost their place: " + plot.heard());
            b.moveTo(plot.corner.getX() + 8 + 10, plot.corner.getY(), plot.corner.getZ() + 4.5);
            clock(b, 40);
            check(holders(plot) == 1 && plot.heard().get(plot.heard().size() - 1).equals("LEFT live_b TOO_FAR holders=1"), () -> "heard " + plot.heard());
            ticks[0] = plot.counter().ticks;
            refused(act(plot, b, 1), "stint.act.not_holder");
        }).after(20, () -> check(plot.counter().ticks >= ticks[0] + 18, () -> "with one holder left it stopped at " + plot.counter().ticks));
    }

    private static void lastLeaves(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        final long[] ticks = new long[1];
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            joins(plot, b);
        }).after(10, () -> {
            leave(plot, a);
            check(plot.rec().live.getCompound("value").getLong("ticks") == 0, () -> "a checkpoint was written with one holder still there");
            leave(plot, b);
            ticks[0] = plot.counter().ticks;
            check(plot.heard("LEFT") == 2 && plot.heard().get(plot.heard().size() - 1).equals("LEFT live_b OWNER holders=0"), () -> "heard " + plot.heard());
            check(plot.rec().live.getCompound("value").getLong("ticks") == ticks[0] && ticks[0] > 5, () -> "the checkpoint is not the state as the last one left");
        }).after(30, () -> check(plot.counter().ticks == ticks[0], () -> "nobody holds it, and it ticks"));
    }

    private static void idle(final Script s, final Plot plot, final FakePlayer a) {
        // real ticks: Heddle measures idleness on the world's clock, which stands still within one
        s.run(() -> begun(plot, a, TestLive.Begin.of(4000))).after(1300, () -> {
            clock(a, 40);
            check(holders(plot) == 1 && Sessions.activity(a, plot.key).isPresent(), () -> "a holder who did nothing for 1,300 ticks lost their place: " + plot.heard());
        });
    }

    /** A session resolved with nobody to finish it waits, and any holder's touch finishes it; one resolving as a holder leaves is finished by the other. */
    private static void finishedLate(final Script s, final Plot plot, final FakePlayer a) {
        final FakePlayer b = standIn(plot, "live_b");
        final Plot other = another(s, plot);
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            joins(plot, b);
            engine().completeByCommand(plot.rec(), Optional.empty());
            check(plot.view().isPresent() && plot.heard("ended") == 0, () -> "completed from a console it did not wait: " + plot.heard());
            final StintStart r = touch(plot, b);
            check(plot.view().isEmpty() && plot.heard("ended COMPLETED") == 1, () -> "a holder's touch was answered " + said(r) + ", heard " + plot.heard());
            begun(other, a, TestLive.Begin.of(4000));
            joins(other, b);
            other.counter().passOnLeaving = true;
            // one who cannot finish a stint: in creative
            b.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            Sessions.activity(b, other.key).ifPresent(Activity::end);
            check(other.view().isEmpty() && other.heard("ended COMPLETED") == 1, () -> "passing as a holder left, it waits: " + other.heard());
        });
    }

    private static void kinds(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            final StintStart r = begin(plot, a, ResourceLocation.fromNamespaceAndPath("stint", "test/plot_mark"), TestLive.Begin.of(400));
            check(r instanceof StintStart.Begun, () -> "begin answered " + said(r));
            check(HeddleApi.activities().get(a, Sessions.LIVE, plot.key).isPresent(), () -> "its holder has no live session");
            check(HeddleApi.activities().get(a, Sessions.KIND, plot.key).isEmpty(), () -> "its holder's first session still runs");
            check(plot.heard().equals(List.of("begun by live_a ticks=0")), () -> "heard " + plot.heard());
            check(holders(plot) == 1, () -> "it has " + holders(plot) + " holders");
        });
    }

    /** A stand-in watching the whole plot, as a client with all of its chunks. */
    private static FakePlayer watcher(final Plot plot, final String name) {
        final FakePlayer w = standIn(plot, name);
        dev.acemagex.stint.net.Sender.clearForTest(name);
        for (final ChunkPos c : plot.chunks) Stint.senderForTest().watchForTest(w, plot.level, c);
        return w;
    }

    /** The views a stand-in was sent, as a client reads them. */
    private static List<String> views(final String name) {
        return dev.acemagex.stint.net.Sender.sentForTest(name).stream().filter(x -> x.startsWith("live ")).toList();
    }

    private static String shown(final long ticks, final int total, final int holders) {
        return "live " + STEP + " stint:test_live View[ticks=" + ticks + ", total=" + total + ", holders=" + holders + "]";
    }

    private static void viewWatcher(final Script s, final Plot plot, final FakePlayer a) {
        final long[] end = new long[1];
        s.run(() -> {
            // a view every tick: five times what may be sent
            begun(plot, a, new TestLive.Begin(4000, 1, 1000, 0, ""));
            watcher(plot, "live_w");
        }).after(100, () -> {
            final int n = views("live_w").size();
            check(n >= 18 && n <= 22, () -> "a watcher who holds nothing was sent " + n + " views in 100 ticks, not about 20");
            end[0] = plot.counter().ticks;
            leave(plot, a);
        }).after(10, () -> {
            final List<String> v = views("live_w");
            check(plot.counter().ticks == end[0] && v.get(v.size() - 1).equals(shown(end[0], 0, 0)), () -> "it ended at " + end[0] + " ticks, and the last view is " + v.get(v.size() - 1));
        });
    }

    private static void viewJoiner(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, new TestLive.Begin(4000, 100000, 1000, 0, ""));
            check(act(plot, a, 2) instanceof ActResult.Taken, () -> "the act was refused");
        }).after(10, () -> {
            watcher(plot, "live_w");
            final List<String> got = dev.acemagex.stint.net.Sender.sentForTest("live_w");
            check(got.size() == 3 && got.get(0).startsWith("summary ") && got.get(1).equals("holders 1") && got.get(2).startsWith("live "), () -> "a new watcher was sent " + got);
            check(plot.heard("asked for a view") == 0 && views("live_w").get(0).contains("total=2"), () -> "it was not the latest view sent: " + views("live_w"));
            Stint.restartForTest();
            // one who watches before the plot is: as a player walking up to one nobody had loaded
            watcher(plot, "live_y");
            check(views("live_y").isEmpty(), () -> "a view was sent before the plot was watched");
        }).when("the session to be read back", 40, () -> plot.heard("loaded") > 0, () -> { }).after(2, () -> {
            check(views("live_y").equals(List.of(shown(plot.counter().ticks, 2, 0))), () -> "one who watched before the plot was loaded was sent " + views("live_y"));
            watcher(plot, "live_x");
            final List<String> v = views("live_x");
            check(plot.heard("asked for a view") == 2 && v.size() == 1 && v.get(0).equals(shown(plot.counter().ticks, 2, 0)), () -> "after a restart a new watcher was sent " + v + "; heard " + plot.heard());
        });
    }

    /** An act payload as a client builds it: the mechanic named by the step's shown data, its codec, the wire. */
    private static dev.acemagex.stint.net.Payloads.Act clientAct(final Plot plot, final int n) {
        final Rec r = plot.rec();
        final ResourceLocation m = dev.acemagex.stint.net.LiveWire.mechanic(engine().shown(r, 0)).orElseThrow(() -> new Failed("the step's shown data names no mechanic"));
        final byte[] bytes = dev.acemagex.stint.net.LiveWire.act(Stint.registry().mechanic(m).orElseThrow(), new TestLive.Act(n), plot.level.registryAccess());
        final io.netty.buffer.ByteBuf b = io.netty.buffer.Unpooled.buffer();
        try {
            dev.acemagex.stint.net.Payloads.Act.CODEC.encode(b, new dev.acemagex.stint.net.Payloads.Act(r.identity(), STEP, bytes));
            return dev.acemagex.stint.net.Payloads.Act.CODEC.decode(b);
        } finally {
            b.release();
        }
    }

    private static void fromClient(final dev.acemagex.stint.net.Payloads.Act act, final FakePlayer p) {
        Stint.receiveAct(act, p, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
    }

    private static void actClient(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            fromClient(clientAct(plot, 3), a);
            check(plot.counter().total == 3 && plot.counter().order.equals(List.of("live_a")), () -> "a client's act of 3 made the total " + plot.counter().total);
            // bytes that are no act of the toy's
            fromClient(new dev.acemagex.stint.net.Payloads.Act(plot.id(), STEP, new byte[] {1, 2, 3}), a);
            check(plot.counter().total == 3, () -> "unreadable bytes were taken as an act");
        });
    }

    private static void actRate(final Script s, final Plot plot, final FakePlayer a) {
        s.run(() -> {
            begun(plot, a, TestLive.Begin.of(4000));
            for (int i = 0; i < 30; i++) fromClient(clientAct(plot, 1), a);
            check(plot.counter().total == 20, () -> plot.counter().total + " of 30 acts in one tick were taken, not 20");
        }).after(5, () -> {
            final int before = plot.counter().total;
            for (int i = 0; i < 30; i++) fromClient(clientAct(plot, 1), a);
            final int more = plot.counter().total - before;
            check(more >= 4 && more <= 7, () -> more + " acts were taken five ticks later, not one a tick");
        });
    }

    /**
     * The drop is looked for until it shows. In the pack C2ME counts a chunk as loaded first and tells the entity manager in
     * a task of its own, which a server catching up on its ticks puts off; an item dropped in between is kept, but no
     * search finds it until then (B-197: seen when the row's ticks ran faster than 20 a second; never on a bare server).
     */
    private static void remains(final Script s, final Plot plot, final FakePlayer a) {
        final net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Stint.id(TestRemains.NAME));
        final Supplier<Integer> mine = () -> a.getInventory().countItem(item);
        final Supplier<List<ItemEntity>> there = () -> plot.level.getEntitiesOfClass(ItemEntity.class, new AABB(plot.corner).inflate(4), e -> e.getItem().is(item));
        s.run(() -> {
            final StintStart r = begin(plot, a, PLOT_REMAINS, TestLive.Begin.of(20));
            check(r instanceof StintStart.Begun, () -> "begin answered " + said(r));
        }).when("the held session to time out", 60, () -> plot.view().isEmpty(), () -> {
            check(mine.get() == 1, () -> "its holder has " + mine.get() + " remains, not 1");
            for (final BlockPos p : BlockPos.betweenClosed(plot.corner, plot.corner.offset(7, 0, 7))) plot.level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            final StintStart r = begin(plot, a, PLOT_REMAINS, TestLive.Begin.of(20));
            check(r instanceof StintStart.Begun, () -> "the second begin answered " + said(r));
            leave(plot, a);
        }).when("the unheld session to time out", 60, () -> plot.view().isEmpty(), () -> {
            check(mine.get() == 1, () -> "its old holder was given the second remains");
        }).when("the second remains to be found at the plot's corner", 200, () -> !there.get().isEmpty(), () -> {
            check(there.get().size() == 1, () -> there.get().size() + " remains lie at the plot's corner, not 1");
            check(mine.get() == 1, () -> "its old holder took the second remains");
            there.get().forEach(ItemEntity::discard);
        });
    }
}
