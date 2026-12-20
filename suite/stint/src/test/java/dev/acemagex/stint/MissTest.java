package dev.acemagex.stint;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Touched;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Stint 0.3.1 (B-168): an air click, handed on by Heddle as a miss at the end of the pick ray, touches nothing. */
class MissTest {

    @Test
    void aMissTouchesNothingAndABlockHitTouchesItsBlock() {
        final BlockPos vein = new BlockPos(64, 150, 0);
        final Vec3 end = Vec3.atCenterOf(vein);
        // the miss carries the block at the ray's end, as Heddle's UnusedUseService builds it
        assertTrue(Stint.touched(BlockHitResult.miss(end, Direction.UP, vein)).isEmpty(), "an air click is no touch");
        // control: a hit on the same block is a touch of that block
        assertTrue(Stint.touched(new BlockHitResult(end, Direction.UP, vein, false)).filter(t -> t instanceof Touched.Block b && b.pos().equals(vein)).isPresent());
    }
}
