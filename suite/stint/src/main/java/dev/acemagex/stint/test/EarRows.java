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
            case "ear-sound" -> sound(level, row);
            case "ear-wedge" -> wedge(level, row);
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

    // ---- ear-sound: no client is told where a flaw is, a tap tells how near, and a spike quiets its flaw ------------

    private static void sound(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, 42);
        VeinRows.lay(level, at, Blocks.CHISELED_COPPER);
        final FakePlayer watcher = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("ear_w".getBytes()), "ear_w"));
        watcher.moveTo(at.getX(), at.getY(), at.getZ() - 4.0);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        Sender.clearForTest("ear_w");
        Stint.senderForTest().watchForTest(watcher, level, new ChunkPos(at));
        final String sent = String.join("\n", Sender.sentForTest("ear_w"));
        if (!sent.contains("sounding")) {
            CarveRows.fail(row, "the watcher was sent nothing of the open step, so this shows nothing: " + sent);
            return;
        }
        for (final String tell : List.of("ideals", "accuracy", "score:")) {
            if (sent.contains(tell)) {
                CarveRows.fail(row, "a client is sent \"" + tell + "\", which tells of the flaws: " + sent);
                return;
            }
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
        final List<String> slack = drain(HammerStep.TEST_SOUNDS, key);
        if (!slack.equals(List.of("stint:vein.wedge 0.7")) || wedges(key).struck() != 0) {
            CarveRows.fail(row, "a tap on a slack wedge gave " + slack + " and " + wedges(key).struck() + " blow(s)");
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
}
