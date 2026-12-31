package dev.acemagex.stint.api.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.acemagex.heddle.api.client.SheetMesh;
import dev.acemagex.stint.api.marks.MarkPlan;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a mark's rings cost (0.28.0): they are laid once for each side they are seen from, and not in every frame. */
class MarkRingsTest {

    private static final MarkPlan PLATE = new MarkPlan(new MarkPlan.Form(0.5, 0.56, 1, 0.02, 0.12, 0.14),
            List.of(new MarkPlan.Mark(0.1, 0.05, 2), new MarkPlan.Mark(-0.1, 0, 1)), 0.07, new MarkPlan.Dents(4, 1, 0.02));

    /** Two plates with the same marks side by side share their rings, and a frame draws both: kept for one eye alone, they were laid twice a frame. */
    @Test
    void platesWithTheSameMarksEachKeepTheirRings() {
        final MarkRings rings = MarkRings.of(PLATE, MarkState.START, SheetMesh.of(PLATE.sheet(MarkState.START)));
        final Vec3 one = new Vec3(0, 0.8, 1.3), other = new Vec3(1.2, 0.8, 0.6);
        final List<SheetMesh.Patch> seen = rings.dueRings(one);
        assertFalse(seen.isEmpty());
        assertNotSame(seen, rings.dueRings(other), "from another side they lie another way");
        assertSame(seen, rings.dueRings(one));
        assertSame(seen, rings.dueRings(one.add(0.001, 0, 0)), "a step too small to see lays nothing");
    }
}
