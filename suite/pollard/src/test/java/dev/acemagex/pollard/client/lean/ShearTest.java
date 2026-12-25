package dev.acemagex.pollard.client.lean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.pollard.client.lean.Leaning.Slant;
import dev.acemagex.pollard.rules.Bend;
import dev.acemagex.pollard.rules.Lean;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Wood is slanted block by block, and the blocks of one trunk meet without a step. */
class ShearTest {

    /** The corners of a block's face in the game's format: x, y, z, colour, u, v, light, normal. */
    private static final int EACH = 8;
    private static final Bend BEND = Bend.of(new Lean(7, 0.6, -0.8), 8);

    /** The side of a trunk half a block thick, bottom to top of its block. */
    private static BakedQuad side() {
        final float[][] corners = {{0.25F, 1}, {0.25F, 0}, {0.75F, 0}, {0.75F, 1}};
        final int[] all = new int[4 * EACH];
        for (int c = 0; c < 4; c++) {
            all[c * EACH] = Float.floatToRawIntBits(corners[c][0]);
            all[c * EACH + 1] = Float.floatToRawIntBits(corners[c][1]);
            all[c * EACH + 2] = Float.floatToRawIntBits(0.25F);
            for (int i = 3; i < EACH; i++) all[c * EACH + i] = 1000 * c + i;
        }
        return new BakedQuad(all, 3, Direction.NORTH, null, true, false);
    }

    private static Vec3 corner(final BakedQuad quad, final int c) {
        final int[] all = quad.getVertices();
        return new Vec3(Float.intBitsToFloat(all[c * EACH]), Float.intBitsToFloat(all[c * EACH + 1]), Float.intBitsToFloat(all[c * EACH + 2]));
    }

    @Test
    void onlyWhereTheCornersAreChanges() {
        final BakedQuad before = side();
        final BakedQuad after = Shear.moved(before, new Slant(BEND, 4)::at);
        assertArrayEquals(side().getVertices(), before.getVertices(), "the model's own face was changed");
        for (int c = 0; c < 4; c++) {
            assertEquals(corner(before, c).y, corner(after, c).y);
            for (int i = 3; i < EACH; i++) assertEquals(1000 * c + i, after.getVertices()[c * EACH + i]);
        }
        assertEquals(3, after.getTintIndex());
        assertSame(Direction.NORTH, after.getDirection());
        assertTrue(after.isShade() && !after.hasAmbientOcclusion());
    }

    /** Each block is moved as a whole by the bend at its lower end, and its faces slanted on from there. */
    @Test
    void oneBlockEndsWhereTheNextBegins() {
        for (int up = 0; up < 40; up++) {
            final BakedQuad below = Shear.moved(side(), new Slant(BEND, up)::at);
            final BakedQuad above = Shear.moved(side(), new Slant(BEND, up + 1)::at);
            for (final int[] meet : new int[][] {{0, 1}, {3, 2}}) {
                final Vec3 top = corner(below, meet[0]).add(BEND.at(up)).subtract(0, 1, 0);
                final Vec3 bottom = corner(above, meet[1]).add(BEND.at(up + 1));
                assertTrue(top.distanceTo(bottom) < 1e-6, "a step of " + top.distanceTo(bottom) + " at " + (up + 1));
            }
        }
    }

    /** The light a corner gets is worked out while the wood is slanted and not yet moved: so little changes it by little. */
    @Test
    void withinABlockTheSlantIsSmall() {
        for (int up = 0; up < 40; up++) assertTrue(new Slant(BEND, up).at(1).length() < 0.125, "at " + up);
    }
}
