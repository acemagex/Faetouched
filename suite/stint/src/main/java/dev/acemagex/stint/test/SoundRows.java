package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.step.SetPropsPicks;
import dev.acemagex.stint.step.SoundPicks;
import dev.acemagex.stint.step.SoundStep;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Stint 0.17.0's server rows: one flaw found by ear and struck ({@code stint:test/sound}), on {@link VeinRows}' vein. Internal: test only. */
final class SoundRows {

    private SoundRows() {
    }

    private static final Direction OPEN = Direction.NORTH;
    private static final String SHOWN = " keys:sound=grid";

    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            // the row before may have tapped as the same stand-in: let the wait between taps pass
            case "sound-strike" -> CarveRows.later(row, 8, () -> strike(level, row));
            case "sound-leave" -> CarveRows.later(row, 8, () -> leave(level));
            default -> {
                return false;
            }
        }
        return true;
    }

    private static FakePlayer begin(final ServerLevel level, final BlockPos at) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(at).add(1.5, 0, -2));
        CarveRows.mark(Stint.engine(), p, at, OPEN);
        return p;
    }

    private static SoundStep.State state(final String key) {
        return new SoundStep().state().codec().parse(NbtOps.INSTANCE, VeinTest.state(key, "sound")).getOrThrow();
    }

    private static void click(final FakePlayer p, final RecordView r, final Anchor.Face at, final boolean blow) {
        new SoundPicks().picked(new PickEvent(p, new PickReport(SoundPicks.SCENE, r.identity(), SetPropsPicks.key(r.target().members().indexOf(at.pos()), at.face()),
                blow ? PickButton.USE : PickButton.ATTACK, PickPhase.CLICK, 1, List.of(PickSample.hit(at, at.face(), 0, 0)))));
    }

    // ---- sound-strike: nobody is told where the flaw is, no blow before a tap, and the blow's place is the score -------

    private static String strike(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, 48);
        VeinRows.lay(level, at, Blocks.CUT_RED_SANDSTONE);
        final FakePlayer p = begin(level, at);
        if (!VeinRows.open(level, at, "sound")) return "the stint did not reach its sounding (" + CarveRows.lastStart + ")";
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        final Anchor.Face flaw = state(key).flaw().orElse(null);
        if (flaw == null || flaw.face() != OPEN) return "with only the north side open, the flaw is at " + flaw;
        final String told = EarRows.told(level, at, SHOWN);
        if (told != null) return told;
        click(p, r, flaw, true);
        if (!VeinRows.open(level, at, "sound")) return "a blow before any tap was taken";
        EarRows.heard(key);
        click(p, r, flaw, false);
        click(p, r, flaw, false);
        final List<String> heard = EarRows.heard(key);
        if (!heard.equals(List.of("stint:vein.hollow 0.8")) || !VeinRows.open(level, at, "sound")) return "two taps at once on the flaw gave " + heard + ", the step open " + VeinRows.open(level, at, "sound");
        click(p, r, new Anchor.Face(flaw.pos(), OPEN.getOpposite(), 0.5F, 0.5F), true);
        if (!VeinRows.open(level, at, "sound")) return "a blow on a covered face was taken";
        // one cell along the face: a third of a block off, and with the file's radius of a half, a third of the score
        final Anchor.Face beside = new Anchor.Face(flaw.pos(), flaw.face(), flaw.u() < 0.4F ? flaw.u() + 1 / 3F : flaw.u() - 1 / 3F, flaw.v());
        TestScore.SCORES.remove(key);
        click(p, r, beside, true);
        CarveRows.later(row, 20, () -> {
            if (VeinRows.record(level, at).isPresent()) return "the blow did not end the stint: " + VeinRows.record(level, at).get().steps();
            for (final BlockPos m : VeinRows.members(at)) if (!level.getBlockState(m).isAir()) return "the vein was not taken whole";
            final OptionalDouble s = TestScore.SCORES.get(key);
            return s != null && s.isPresent() && Math.abs(s.getAsDouble() - 1 / 3.0) < 1e-3 ? null : "a blow one cell from the flaw scored " + s;
        });
        return CarveRows.GOING_ON;
    }

    // ---- sound-leave: no two veins alike, and the flaw outlasts its player, and each who takes it up taps first ------------

    private static String leave(final ServerLevel level) {
        final BlockPos at = CarveRows.place(level, 49);
        VeinRows.lay(level, at, Blocks.CUT_RED_SANDSTONE);
        final Set<Anchor.Face> flaws = new HashSet<>();
        for (int k = 0; k < 8; k++) {
            final FakePlayer p = begin(level, at);
            if (!VeinRows.open(level, at, "sound")) return "the stint did not reach its sounding (" + CarveRows.lastStart + ")";
            flaws.add(state(VeinRows.record(level, at).orElseThrow().identity().asKey()).flaw().orElseThrow());
            if (!EarRows.away(p, at)) return "a player fourteen blocks off still holds the vein";
            Stint.engine().prune(Stint.engine().file().at(level.dimension(), at).orElseThrow());
        }
        if (flaws.size() < 2) return "eight veins of one shape all hide their flaw at " + flaws;
        final FakePlayer p = begin(level, at);
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        click(p, r, state(key).flaw().orElseThrow(), false);
        final SoundStep.State before = state(key);
        final boolean left = EarRows.away(p, at);
        final FakePlayer q = CraftRows.second(level, at);
        q.moveTo(at.getX() + 1.5, at.getY(), at.getZ() - 2.0, 180F, 0F);
        CarveRows.mark(Stint.engine(), q, at, OPEN);
        if (!left || !before.heard() || !EarRows.holds(q, at) || !state(key).equals(new SoundStep.State(before.flaw(), false))) {
            return "the first left " + left + ", the second holds it " + EarRows.holds(q, at) + " (" + CarveRows.lastStart + "): " + before + " became " + state(key);
        }
        click(q, r, before.flaw().orElseThrow(), true);
        if (!VeinRows.open(level, at, "sound")) return "the second player's blow was taken before a tap of their own";
        click(q, r, before.flaw().orElseThrow(), false);
        click(q, r, before.flaw().orElseThrow(), true);
        return VeinRows.open(level, at, "sound") ? "the second player's blow, after their own tap, was refused" : null;
    }
}
