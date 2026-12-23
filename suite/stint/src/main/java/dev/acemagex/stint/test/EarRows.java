package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.net.Sender;
import dev.acemagex.stint.step.HammerPicks;
import dev.acemagex.stint.step.HammerStep;
import dev.acemagex.stint.step.SetProps;
import dev.acemagex.stint.step.SetPropsPicks;
import dev.acemagex.stint.step.Sounding;
import dev.acemagex.stint.step.VeinFaces;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Stint 0.15.0's server rows: a vein worked by ear ({@code stint:test/ear}), its flaws sounded and its wedges driven, on
 * {@link VeinRows}' vein. Internal: test only.
 */
final class EarRows {

    private EarRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            // the row before may have tapped as the same stand-in: let the wait between taps pass
            case "ear-sound" -> CarveRows.later(row, 8, () -> {
                sound(level, row);
                return CarveRows.GOING_ON;
            });
            case "ear-wedge" -> CarveRows.later(row, 8, () -> {
                wedge(level, row);
                return CarveRows.GOING_ON;
            });
            case "ear-leave" -> leave(level, row);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static final Direction OPEN = Direction.NORTH;

    private static FakePlayer begin(final ServerLevel level, final String row, final BlockPos at) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(at).add(1.5, 0, -2));
        CarveRows.mark(Stint.engine(), p, at, OPEN);
        if (VeinRows.open(level, at, "spikes")) return p;
        CarveRows.fail(row, "the vein's stint did not reach its spikes (" + CarveRows.lastStart + ")");
        return null;
    }

    private static List<Anchor.Face> flaws(final String key) {
        return new SetProps().state().codec().parse(NbtOps.INSTANCE, VeinTest.state(key, "spikes")).getOrThrow().ideals();
    }

    /** A click on the vein's face as the client sends it; {@code use}: it sets a spike, else it taps the rock. */
    private static void click(final FakePlayer p, final RecordView r, final Anchor.Face at, final boolean use) {
        new SetPropsPicks().picked(new PickEvent(p, new PickReport(SetPropsPicks.SCENE, r.identity(), SetPropsPicks.key(r.target().members().indexOf(at.pos()), at.face()),
                use ? PickButton.USE : PickButton.ATTACK, PickPhase.CLICK, 1, List.of(PickSample.hit(at, at.face(), 0, 0)))));
    }

    /** The answers given to a target's taps since the last call. */
    private static List<String> heard(final String key) {
        return drain(Sounding.TEST_HEARD, key);
    }

    private static List<String> drain(final List<String> log, final String key) {
        synchronized (log) {
            final List<String> out = log.stream().filter(s -> s.startsWith(key + " ")).map(s -> s.substring(key.length() + 1)).toList();
            log.removeIf(s -> s.startsWith(key + " "));
            return out;
        }
    }

    /** What a watching client may be sent of each step: a flaw, a distance, a score or a grip under any name is one key too many. */
    private static final String SPIKES = " keys:spikes=count,grid,lenient,max_gap,min_spacing,pose,prop,set,sounding,take_back";
    private static final String HAMMER = " keys:hammer=props,strained,wedge";
    private static int watchers;

    /** Null when a client who comes to look now is sent the open step with the allowed keys and no others, else what it was sent. */
    private static String told(final ServerLevel level, final BlockPos at, final String allowed) {
        // a new one each time: a watcher who has the chunk is not sent it again
        final String name = "ear_w" + ++watchers;
        final FakePlayer w = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
        w.moveTo(at.getX(), at.getY(), at.getZ() - 4.0);
        Sender.clearForTest(name);
        Stint.senderForTest().watchForTest(w, level, new ChunkPos(at));
        final List<String> sent = Sender.sentForTest(name).stream().filter(s -> s.startsWith("summary")).toList();
        final String step = allowed.substring(0, allowed.indexOf('=') + 1);
        final List<String> of = sent.stream().flatMap(s -> java.util.Arrays.stream(s.split("(?= keys:)"))).map(s -> s.split(" (?!keys:)")[0]).filter(s -> s.startsWith(step)).toList();
        return !of.isEmpty() && of.stream().allMatch(allowed::equals) ? null : "a watching client is sent " + of + ", not" + allowed + ": " + sent;
    }

    // ---- ear-sound: no client is told where a flaw is, a tap tells how near, and a spike quiets its flaw ------------

    private static void sound(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, 42);
        VeinRows.lay(level, at, Blocks.CHISELED_COPPER);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        final String told = told(level, at, SPIKES);
        if (told != null) {
            CarveRows.fail(row, told);
            return;
        }
        final List<Anchor.Face> flaws = flaws(key);
        // all but the north side is rock; dig one flaw open, and the rock over the others keeps them from sounding hollow
        final Anchor.Face flaw = flaws.stream().filter(f -> f.face() != OPEN).findFirst().orElse(flaws.get(0));
        final Set<BlockPos> members = new HashSet<>(r.target().members());
        level.setBlock(flaw.pos().relative(flaw.face()), Blocks.AIR.defaultBlockState(), 3);
        if (!VeinFaces.exposed(members, VeinFaces.full(level), flaw.pos(), flaw.face())) {
            CarveRows.fail(row, "the flaw did not dig open: " + flaw);
            return;
        }
        heard(key);
        click(p, r, flaw, false);
        click(p, r, flaw, false);
        final List<String> first = heard(key);
        if (first.size() != 1) {
            CarveRows.fail(row, "two taps at once were answered " + first.size() + " times: " + first);
            return;
        }
        if (!first.get(0).equals("stint:vein.hollow 0.6")) {
            CarveRows.fail(row, "a tap on an open flaw was answered " + first);
            return;
        }
        if (!VeinTest.props(key, "spikes").isEmpty()) {
            CarveRows.fail(row, "a tap set a spike");
            return;
        }
        // with a spike on it the flaw is quiet, and the tap tells of the others
        CarveRows.later(row, 8, () -> {
            click(p, r, flaw, true);
            if (VeinTest.props(key, "spikes").size() != 1) return "no spike was set on the flaw: " + VeinTest.props(key, "spikes");
            // the spikes that stand are everybody's to see
            final String then = told(level, at, SPIKES.replace(",take_back", ",stint:props,take_back"));
            if (then != null) return "with a spike set, " + then;
            heard(key);
            click(p, r, flaw, false);
            final List<String> after = heard(key);
            if (after.size() != 1 || after.get(0).equals("stint:vein.hollow 0.6")) return "a flaw with its spike still answers: " + after;
            return null;
        });
    }

    // ---- ear-wedge: a tap rings and drives nothing, and a wedge driven ahead strains the rock ------------------------

    private static void tap(final FakePlayer p, final RecordView r, final String prop) {
        new HammerPicks().picked(new PickEvent(p, new PickReport(HammerPicks.SCENE, r.identity(), prop, PickButton.USE, PickPhase.CLICK, 1,
                List.of(PickSample.hit(new Anchor.Face(r.target().members().get(0), OPEN, 0.5F, 0.5F), OPEN, 0, 0)))));
    }

    private static HammerStep.State wedges(final String key) {
        return new HammerStep().state().codec().parse(NbtOps.INSTANCE, VeinTest.state(key, "hammer")).getOrThrow();
    }

    private static void wedge(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, 43);
        VeinRows.lay(level, at, Blocks.CHISELED_COPPER);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        tap(p, r, "p0");
        for (final float u : new float[] {0.1F, 0.5F, 0.9F}) click(p, r, new Anchor.Face(at, OPEN, u, u), true);
        if (!VeinRows.open(level, at, "hammer")) {
            CarveRows.fail(row, "three spikes did not open the wedges: " + VeinRows.record(level, at).map(x -> x.steps().toString()).orElse("no record"));
            return;
        }
        drain(HammerStep.TEST_SOUNDS, key);
        tap(p, r, "p0");
        tap(p, r, "p0");
        final List<String> slack = drain(HammerStep.TEST_SOUNDS, key);
        if (!slack.equals(List.of("stint:vein.wedge 0.7")) || wedges(key).struck() != 0) {
            CarveRows.fail(row, "two taps at once on a slack wedge gave " + slack + " and " + wedges(key).struck() + " blow(s)");
            return;
        }
        // grips of 1, home at 2: p0 even, p0 again a strain, then the slack ones
        VeinRows.strike(p, r, "p0");
        VeinRows.strike(p, r, "p0");
        final List<String> two = drain(HammerStep.TEST_SOUNDS, key);
        if (!two.equals(List.of("stint:vein.wedge 1.15", "stint:vein.strain")) || wedges(key).good() != 1 || !wedges(key).strained().equals(List.of("p0"))) {
            CarveRows.fail(row, "a wedge driven ahead gave " + two + ", " + wedges(key));
            return;
        }
        final String told = told(level, at, HAMMER);
        if (told != null) {
            CarveRows.fail(row, told);
            return;
        }
        if (!VeinTest.props(key, "spikes").get(0).startsWith("p0 driven")) {
            CarveRows.fail(row, "a wedge at its home tightness is not home: " + VeinTest.props(key, "spikes"));
            return;
        }
        TestScore.SCORES.remove(key);
        for (final String k : List.of("p1", "p2", "p1", "p2")) VeinRows.strike(p, VeinRows.record(level, at).orElseThrow(), k);
        CarveRows.later(row, 20, () -> {
            if (VeinRows.record(level, at).isPresent()) return "every wedge home did not end the stint: " + VeinRows.record(level, at).get().steps();
            for (final BlockPos m : VeinRows.members(at)) if (!level.getBlockState(m).isAir()) return "the vein was not taken whole";
            final java.util.OptionalDouble s = TestScore.SCORES.get(key);
            return s != null && s.isPresent() && Math.abs(s.getAsDouble() - 5 / 6.0) < 1e-6 ? null : "five good blows of six scored " + s;
        });
    }

    // ---- ear-leave: no two veins' flaws alike, and what a vein hides outlasts its player and serves the next -----------

    /** Off beyond the reach a stint keeps its player in, and seen to be. */
    private static boolean away(final FakePlayer p, final BlockPos at) {
        p.moveTo(at.getX() + 1.5, at.getY(), at.getZ() - 14.0, 180F, 0F);
        CraftRows.ticks(p, 20);
        return !holds(p, at);
    }

    private static boolean holds(final FakePlayer p, final BlockPos at) {
        return Stint.engine().file().at(p.serverLevel().dimension(), at).filter(r -> Stint.engine().sessions().holds(p, r)).isPresent();
    }

    private static void leave(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, 47);
        VeinRows.lay(level, at, Blocks.CHISELED_COPPER);
        final Set<List<Anchor.Face>> layouts = new HashSet<>();
        for (int k = 0; k < 6; k++) {
            final FakePlayer p = begin(level, row, at);
            if (p == null) return;
            layouts.add(flaws(VeinRows.record(level, at).orElseThrow().identity().asKey()));
            if (!away(p, at)) {
                CarveRows.fail(row, "a player fourteen blocks off still holds the vein");
                return;
            }
            Stint.engine().prune(Stint.engine().file().at(level.dimension(), at).orElseThrow());
        }
        if (layouts.size() < 2) {
            CarveRows.fail(row, "six veins of one shape all hide their flaws in the same places: " + layouts);
            return;
        }
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        final List<Anchor.Face> flaws = flaws(key);
        click(p, r, new Anchor.Face(at, OPEN, 0.1F, 0.1F), true);
        final boolean left = away(p, at);
        click(p, r, new Anchor.Face(at, OPEN, 0.5F, 0.5F), true);
        if (!left || VeinTest.props(key, "spikes").size() != 1) {
            CarveRows.fail(row, "left " + left + ", and the one who left set a spike: " + VeinTest.props(key, "spikes"));
            return;
        }
        final FakePlayer q = CraftRows.second(level, at);
        q.moveTo(at.getX() + 1.5, at.getY(), at.getZ() - 2.0, 180F, 0F);
        CarveRows.mark(Stint.engine(), q, at, OPEN);
        if (!holds(q, at) || !flaws(key).equals(flaws)) {
            CarveRows.fail(row, "a second player took the vein over " + holds(q, at) + " (" + CarveRows.lastStart + "), its flaws at " + flaws(key) + ", not " + flaws);
            return;
        }
        for (final float u : new float[] {0.5F, 0.9F}) click(q, r, new Anchor.Face(at, OPEN, u, u), true);
        if (!VeinRows.open(level, at, "hammer")) {
            CarveRows.fail(row, "the second player's two spikes beside the first's did not open the wedges: " + VeinTest.props(key, "spikes"));
            return;
        }
        VeinRows.strike(q, r, "p0");
        final HammerStep.State before = wedges(key);
        final boolean gone = away(q, at);
        p.moveTo(at.getX() + 1.5, at.getY(), at.getZ() - 2.0, 180F, 0F);
        CarveRows.mark(Stint.engine(), p, at, OPEN);
        if (!gone || !holds(p, at) || before.struck() != 1 || !wedges(key).equals(before)) {
            CarveRows.fail(row, "the first player back " + holds(p, at) + ", the second gone " + gone + ": the wedges were " + before + " and are " + wedges(key));
            return;
        }
        VeinRows.strike(p, r, "p0");
        if (wedges(key).good() != 1 || !wedges(key).strained().equals(List.of("p0"))) {
            CarveRows.fail(row, "the blow after the return was not judged by the one before: " + wedges(key));
            return;
        }
        CarveRows.ok(row);
    }
}
