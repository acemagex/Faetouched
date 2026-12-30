package net.faetouched.fixes.fix.small;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fences and gates as they are drawn: posts and two rails, with room below, between and beside them. The game makes each a wall one and
 * a half blocks high, so that no creature leaps over it. All numbers are those of the game's models {@code fence_post}, {@code fence_side}
 * and {@code template_fence_gate}, in pixels.
 */
public final class ThinFences {

    /** The blocks that are drawn with those models. A fence of another look stays a wall. */
    private static final TagKey<Block> GAPS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("faetouched_fixes", "fence_gaps"));

    private static final VoxelShape[] FENCES = new VoxelShape[16];
    private static final VoxelShape GATE_ALONG_X = gate(0, false);
    private static final VoxelShape GATE_ALONG_Z = gate(0, true);
    private static final VoxelShape LOW_GATE_ALONG_X = gate(-3, false);
    private static final VoxelShape LOW_GATE_ALONG_Z = gate(-3, true);

    static {
        for (int i = 0; i < FENCES.length; i++) {
            VoxelShape all = box(6, 0, 6, 10, 16, 10);
            for (final int low : new int[] {6, 12}) {
                if ((i & 1) != 0) all = or(all, box(7, low, 0, 9, low + 3, 8));
                if ((i & 2) != 0) all = or(all, box(8, low, 7, 16, low + 3, 9));
                if ((i & 4) != 0) all = or(all, box(7, low, 8, 9, low + 3, 16));
                if ((i & 8) != 0) all = or(all, box(0, low, 7, 8, low + 3, 9));
            }
            FENCES[i] = all.optimize();
        }
    }

    private ThinFences() {
    }

    /** Whether whoever asks is small enough to pass a gap, and the block is one we know the look of. */
    public static boolean seesGaps(BlockState state, CollisionContext asks) {
        return asks instanceof EntityCollisionContext c && c.getEntity() instanceof LivingEntity body && TooSmall.is(body.getScale()) && state.is(GAPS);
    }

    /** A fence with rails to these sides. */
    public static VoxelShape fence(boolean north, boolean east, boolean south, boolean west) {
        return FENCES[(north ? 1 : 0) | (east ? 2 : 0) | (south ? 4 : 0) | (west ? 8 : 0)];
    }

    /**
     * A closed gate.
     *
     * @param alongX whether it runs from west to east
     * @param inWall whether it hangs between walls, three pixels lower
     */
    public static VoxelShape gate(boolean alongX, boolean inWall) {
        return inWall ? alongX ? LOW_GATE_ALONG_X : LOW_GATE_ALONG_Z : alongX ? GATE_ALONG_X : GATE_ALONG_Z;
    }

    private static VoxelShape gate(int y, boolean alongZ) {
        VoxelShape all = Shapes.empty();
        // two posts, the two halves of the middle, and the rails between
        for (int[] b : new int[][] {{0, 5, 2, 16}, {14, 5, 16, 16}, {6, 6, 10, 15}, {2, 6, 6, 9}, {2, 12, 6, 15}, {10, 6, 14, 9}, {10, 12, 14, 15}}) {
            all = or(all, alongZ ? box(7, b[1] + y, b[0], 9, b[3] + y, b[2]) : box(b[0], b[1] + y, 7, b[2], b[3] + y, 9));
        }
        return all.optimize();
    }

    private static VoxelShape or(VoxelShape a, VoxelShape b) {
        return Shapes.joinUnoptimized(a, b, BooleanOp.OR);
    }

    /** The game's own {@code Block.box} would load every block, which a unit test can't. */
    private static VoxelShape box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return Shapes.box(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
    }
}
