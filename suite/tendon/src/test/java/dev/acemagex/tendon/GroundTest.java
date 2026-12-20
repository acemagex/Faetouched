package dev.acemagex.tendon;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.tendon.client.LevelGround;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** The ground read from block shapes built by hand, in the measures of the game's own (the plain tests start no registry). */
class GroundTest {

    private static final VoxelShape HALF = Shapes.box(0, 0, 0, 1, 0.5, 1);

    private static double top(final Map<String, VoxelShape> blocks, final double x, final double z, final double highest) {
        return new LevelGround((bx, by, bz) -> blocks.get(bx + "," + by + "," + bz)).top(x, z, highest, highest - 3);
    }

    @Test
    void aStairIsHighAtItsBackWhicheverWayItFaces() {
        final double[][] backs = {{0, 0, 1, 0.5}, {0, 0.5, 1, 1}, {0, 0, 0.5, 1}, {0.5, 0, 1, 1}}; // north, south, west, east
        for (final double[] b : backs) {
            final VoxelShape stair = Shapes.or(HALF, Shapes.box(b[0], 0.5, b[1], b[2], 1, b[3]));
            final Map<String, VoxelShape> w = Map.of("-3,64,7", stair);
            for (final double x : new double[] {0.2, 0.8}) {
                for (final double z : new double[] {0.2, 0.8}) {
                    final boolean back = x > b[0] && x < b[2] && z > b[1] && z < b[3];
                    assertEquals(back ? 65 : 64.5, top(w, -3 + x, 7 + z, 66), 0, "back " + b[0] + "," + b[1] + " at " + x + "," + z);
                }
            }
        }
    }

    @Test
    void aBlockIsReadOnceAFrameAndAfreshInTheNext() {
        final Map<String, VoxelShape> w = new HashMap<>();
        w.put("0,64,0", HALF);
        final int[] reads = {0};
        final LevelGround g = new LevelGround((x, y, z) -> {
            reads[0]++;
            return w.get(x + "," + y + "," + z);
        });
        assertEquals(64.5, g.top(0.2, 0.2, 66, 63), 0);
        final int first = reads[0];
        assertEquals(64.5, g.top(0.9, 0.7, 66, 63), 0, "another place on the same block");
        assertEquals(first, reads[0], "nothing is read twice");
        w.put("0,64,0", Shapes.block());
        g.forget();
        assertEquals(65, g.top(0.2, 0.2, 66, 63), 0, "the block changed, and the next frame sees it");
        // blocks that fall on the same place in the table push each other out and are never mixed up
        for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) w.put(x + ",60," + z, (x + z & 1) == 0 ? HALF : Shapes.block());
        g.forget();
        for (int round = 0; round < 2; round++) for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) {
            assertEquals((x + z & 1) == 0 ? 60.5 : 61, g.top(x + 0.5, z + 0.5, 62, 59), 0, x + ", " + z);
        }
    }

    @Test
    void whatCanBeStoodOnIsTheHighestInReachAndNotBuried() {
        final Map<String, VoxelShape> w = new HashMap<>();
        for (int y = 60; y <= 63; y++) w.put("0," + y + ",0", Shapes.block());
        assertEquals(64, top(w, 0.5, 0.5, 65.25), 0, "full blocks");
        w.put("0,64,0", Shapes.box(0, 0, 0, 1, 0.375, 1));
        assertEquals(64.375, top(w, 0.5, 0.5, 65.25), 0, "snow on them");
        w.put("0,64,0", Shapes.empty());
        assertEquals(64, top(w, 0.5, 0.5, 65.25), 0, "grass on them");
        w.put("0,64,0", Shapes.box(0.375, 0, 0.375, 0.625, 1.5, 0.625));
        assertEquals(64, top(w, 0.1, 0.1, 65.25), 0, "beside a fence post");
        assertEquals(Double.NaN, top(w, 0.5, 0.5, 65.25), 0, "a fence post is too high, and the block under it is buried");
        assertEquals(65.5, top(w, 0.5, 0.5, 65.5), 0, "high enough for the post");
        // a wall taller than a step gives no foothold, and neither do the blocks inside it
        w.put("0,64,0", Shapes.block());
        w.put("0,65,0", Shapes.block());
        w.put("0,66,0", Shapes.block());
        assertEquals(Double.NaN, top(w, 0.5, 0.5, 65.25), 0, "a wall");
        // an upper slab over a gap: the ground in the gap is free
        w.put("0,64,0", Shapes.empty());
        w.put("0,65,0", Shapes.box(0, 0.5, 0, 1, 1, 1));
        w.remove("0,66,0");
        assertEquals(64, top(w, 0.5, 0.5, 65.25), 0, "under an upper slab");
        assertEquals(Double.NaN, top(Map.of(), 0.5, 0.5, 65.25), 0, "a hole");
    }
}
