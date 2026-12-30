package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PropMove;
import dev.acemagex.heddle.api.PropPose;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** The beat's tally and the drive's timings (docs/api-sketch-0.2.md, sections 4.2 and 4.3), with no game. */
class BeatAndDriveTest {

    @Test
    void theScoreIsTheShareOfBeatsHit() {
        final byte[] none = new byte[12];
        assertEquals(0, BeatTally.share(none), "no hits: 0, the floor's rough Cut");
        final byte[] all = new byte[12];
        for (int b = 0; b < 12; b++) assertTrue(BeatTally.hit(all, b, true));
        assertEquals(1, BeatTally.share(all));
        final byte[] some = new byte[12];
        for (int b = 0; b < 8; b++) BeatTally.hit(some, b, true);
        assertEquals(8 / 12.0, BeatTally.share(some), 1e-12, "8 of 12: fair from 8, as the contract's numbers have it");
        assertEquals(0, BeatTally.share(new byte[0]));
    }

    @Test
    void aBeatIsRecordedOnceAndAWrongBlockCountsMissed() {
        final byte[] t = new byte[4];
        assertTrue(BeatTally.hit(t, 0, false));
        assertEquals(BeatTally.MISSED, t[0], "Heddle took the hit, at the wrong block");
        assertFalse(BeatTally.hit(t, 0, true), "a beat is recorded once");
        assertFalse(BeatTally.record(t, 4, BeatTally.HIT), "out of range");
        assertFalse(BeatTally.record(t, -1, BeatTally.HIT));
        assertEquals(0, BeatTally.hits(t));
        assertEquals(1, BeatTally.resolved(t));
    }

    @Test
    void leavingCountsTheBeatsLeftAsMissed() {
        final byte[] t = new byte[10];
        for (int b = 0; b < 3; b++) BeatTally.hit(t, b, true);
        // the session ends at beat 3: the step passes with what it has; nothing else is hit
        assertEquals(0.3, BeatTally.share(t), 1e-12);
    }

    @Test
    void theRightBlockIsAnyMemberOrTheBeatsNotch() {
        final List<BlockPos> bar = List.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0));
        final CompoundTag vein = new CompoundTag();
        vein.putString("aim", "vein");
        assertTrue(BeatStep.rightBlock(vein, bar, 5, bar.get(2)));
        assertFalse(BeatStep.rightBlock(vein, bar, 5, new BlockPos(9, 9, 9)));
        final Web w = Web.of(VeinFaces.surface(new HashSet<>(bar), p -> p.getY() < 0),
                List.of(VeinFaces.cell(bar.get(0), Direction.UP, 1, 0, 0), VeinFaces.cell(bar.get(2), Direction.UP, 1, 0, 0)), 3, 32).orElseThrow();
        final CompoundTag notch = new CompoundTag();
        notch.putString("aim", "notch");
        w.write(notch);
        final Web read = Web.read(notch).orElseThrow();
        for (int b = 0; b < read.notches().size(); b++) {
            final BlockPos right = read.notchBlock(b);
            assertTrue(BeatStep.rightBlock(notch, bar, b, right), "beat " + b + " at its notch");
            for (final BlockPos m : bar) if (!m.equals(right)) assertFalse(BeatStep.rightBlock(notch, bar, b, m), "beat " + b + " at " + m);
        }
        assertFalse(BeatStep.rightBlock(notch, bar, read.notches().size(), read.notchBlock(0)), "a beat past the last notch");
    }

    @Test
    void theDriveIsStaggeredAndALateWatcherDrawsTheMomentReached() {
        assertEquals(100, Drive.startOf(100, 0, 4));
        assertEquals(112, Drive.startOf(100, 3, 4));
        assertEquals(3 * 4 + 8, Drive.length(4, 4, 8), "(k - 1) x stagger + drive ticks");
        assertEquals(0, Drive.length(0, 4, 8));
        final PropPose from = PropPose.DEFAULT;
        final PropPose to = Drive.sunk(from, 0.35);
        assertEquals(-0.35, to.offset().y, 1e-9);
        final PropMove m = new PropMove(from, Drive.startOf(100, 2, 4), 8, Ease.LINEAR);
        assertEquals(0, m.share(105), 1e-9, "before its own start, the third spike has not moved");
        assertEquals(0.5, m.share(112), 1e-9, "a watcher arriving at 112 draws it half way");
        assertEquals(1, m.share(200), 1e-9);
    }

    @Test
    void aSetPropRisesThenSettles() {
        final SetProps.Settings s = new SetProps.Settings(new dev.acemagex.heddle.api.PropModel.Model(
                net.minecraft.resources.ResourceLocation.parse("test:heddle_prop/spike")), java.util.Optional.empty(), 2, 1.5, 12,
                PropPose.DEFAULT, 6, java.util.Optional.empty());
        final var line = SetProps.line(s, "p0", new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), 1000);
        assertEquals("set", line.state());
        final PropMove mv = line.move().orElseThrow();
        assertEquals(1000, mv.startTick());
        assertEquals(6, mv.lengthTicks());
        assertEquals(SetProps.SET_RISE, mv.from().offset().y, 1e-9);
        assertTrue(line.pick().isEmpty(), "a spike has no shape of its own, so a hammer strikes close round where it stands");
    }
}
