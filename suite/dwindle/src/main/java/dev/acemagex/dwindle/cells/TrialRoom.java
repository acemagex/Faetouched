package dev.acemagex.dwindle.cells;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The small house of the trial of two sizes (docs/tiny-blocks.md), tiny block for tiny block the same in both: a room with a door, a
 * lamp and its lever, a chest, and a ladder to a loft under the roof. Its door looks south.
 */
final class TrialRoom {

    /** The house without its eaves: along x and along z. */
    static final int WIDE = 13;
    static final int DEEP = 11;
    /** Where the door is, along x. */
    static final int DOOR = 6;

    private TrialRoom() {
    }

    /**
     * @param x0 the west wall
     * @param y0 the ground, of which the floor is a part
     * @param z0 the back wall
     */
    static void build(final Plan p, final int x0, final int y0, final int z0) {
        final int x1 = x0 + WIDE - 1;
        final int z1 = z0 + DEEP - 1;
        p.fill(x0, y0, z0, x1, y0, z1, Blocks.SPRUCE_PLANKS);

        // walls, on a foot of stone, between posts
        for (int y = 1; y <= 5; y++) {
            final Block of = y == 1 ? Blocks.COBBLESTONE : Blocks.WHITE_TERRACOTTA;
            for (int x = x0; x <= x1; x++) {
                p.put(x, y0 + y, z0, of);
                p.put(x, y0 + y, z1, of);
            }
            for (int z = z0; z <= z1; z++) {
                p.put(x0, y0 + y, z, of);
                p.put(x1, y0 + y, z, of);
            }
            for (final int x : new int[] {x0, x1}) for (final int z : new int[] {z0, z1}) p.put(x, y0 + y, z, Blocks.OAK_LOG);
        }
        roof(p, x0, y0 + 5, z0);

        // windows
        for (int y = 2; y <= 3; y++) {
            for (final int x : new int[] {x0 + 2, x0 + 3, x0 + 9, x0 + 10}) p.put(x, y0 + y, z1, Blocks.GLASS_PANE);
            for (int z = 4; z <= 6; z++) {
                p.put(x0, y0 + y, z0 + z, Blocks.GLASS_PANE);
                p.put(x1, y0 + y, z0 + z, Blocks.GLASS_PANE);
            }
        }
        for (int y = 7; y <= 8; y++) {
            p.put(x0, y0 + y, z0 + 5, Blocks.GLASS_PANE);
            p.put(x1, y0 + y, z0 + 5, Blocks.GLASS_PANE);
        }

        door(p, x0 + DOOR, y0 + 1, z1);
        p.put(x0 + DOOR + 1, y0 + 3, z1 + 1, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH));

        // the loft over the back half, with a lamp in its floor. The ladder stands on a post at its edge, so that one climbs straight on over
        // it: beside a ladder on the far wall, somebody of half a block falls into the hole
        p.fill(x0 + 1, y0 + 5, z0 + 1, x1 - 1, y0 + 5, z0 + 5, Blocks.OAK_PLANKS);
        p.put(x0 + 6, y0 + 5, z0 + 4, Blocks.REDSTONE_LAMP);
        p.fill(x0 + 2, y0 + 1, z0 + 5, x0 + 2, y0 + 4, z0 + 5, Blocks.OAK_LOG);
        for (int y = 1; y <= 5; y++) p.put(x0 + 2, y0 + y, z0 + 6, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        p.put(x0 + 1, y0 + 6, z0 + 5, Blocks.OAK_FENCE);
        p.fill(x0 + 3, y0 + 6, z0 + 5, x1 - 1, y0 + 6, z0 + 5, Blocks.OAK_FENCE);
        p.fill(x0 + 9, y0 + 6, z0 + 2, x0 + 10, y0 + 6, z0 + 3, Blocks.HAY_BLOCK);
        p.put(x0 + 7, y0 + 6, z0 + 2, chest(Direction.SOUTH));

        // the lever stands beside the door, where a hand finds it
        p.put(x0 + DOOR + 2, y0 + 2, z1 - 1, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH));

        p.put(x0 + 10, y0 + 1, z0 + 1, chest(Direction.SOUTH));
        p.fill(x0 + 3, y0 + 1, z0 + 1, x0 + 5, y0 + 2, z0 + 1, Blocks.BOOKSHELF);
        p.put(x0 + 7, y0 + 1, z0 + 1, Blocks.CRAFTING_TABLE);
        p.put(x0 + 7, y0 + 2, z0 + 1, Blocks.POTTED_POPPY);
        p.fill(x0 + 4, y0 + 1, z0 + 5, x0 + 8, y0 + 1, z0 + 8, Blocks.RED_CARPET);
        p.put(x0 + 10, y0 + 1, z0 + 6, Blocks.OAK_FENCE);
        p.put(x0 + 10, y0 + 2, z0 + 6, Blocks.OAK_PRESSURE_PLATE);
        p.put(x0 + 10, y0 + 1, z0 + 7, stair(Blocks.OAK_STAIRS, Direction.SOUTH));
        p.put(x0 + 10, y0 + 1, z0 + 5, stair(Blocks.OAK_STAIRS, Direction.NORTH));
    }

    private static void door(final Plan p, final int x, final int y, final int z) {
        final BlockState shut = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        p.put(x, y, z, shut.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.put(x, y + 1, z, shut.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** From the eaves up to the ridge, and the wall beneath it at both ends. */
    private static void roof(final Plan p, final int x0, final int y0, final int z0) {
        for (int k = 0; k <= DEEP / 2; k++) {
            for (int x = x0 - 1; x <= x0 + WIDE; x++) {
                p.put(x, y0 + k, z0 - 1 + k, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
                p.put(x, y0 + k, z0 + DEEP - k, stair(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
            }
            for (int z = z0 + k; z < z0 + DEEP - k; z++) {
                if (k == 0) continue;
                p.put(x0, y0 + k, z, Blocks.WHITE_TERRACOTTA);
                p.put(x0 + WIDE - 1, y0 + k, z, Blocks.WHITE_TERRACOTTA);
            }
        }
        p.fill(x0 - 1, y0 + DEEP / 2 + 1, z0 + DEEP / 2, x0 + WIDE, y0 + DEEP / 2 + 1, z0 + DEEP / 2, Blocks.DARK_OAK_SLAB);
    }

    private static BlockState stair(final Block of, final Direction up) {
        return of.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, Half.BOTTOM);
    }

    private static BlockState chest(final Direction to) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, to);
    }

    /** Bare lawn from edge to edge. */
    static void garden(final Plan p, final int ground) {
        p.fill(0, 0, 0, p.side() - 1, ground - 1, p.side() - 1, Blocks.DIRT);
        p.fill(0, ground, 0, p.side() - 1, ground, p.side() - 1, Blocks.GRASS_BLOCK);
    }

    /** Flowers and grass here and there, the same at every laying. */
    static void flowers(final Plan p, final int ground) {
        final Block[] kinds = {Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.SHORT_GRASS, Blocks.CORNFLOWER};
        int n = 0;
        for (int z = 0; z < p.side(); z++) {
            for (int x = 0; x < p.side(); x++) {
                if ((x * 7 + z * 13 + x * z) % 11 != 0 || !p.get(x, ground, z).is(Blocks.GRASS_BLOCK) || !p.get(x, ground + 1, z).isAir()) continue;
                p.put(x, ground + 1, z, kinds[n++ % kinds.length]);
            }
        }
    }

    /** Three steps up to a platform, two blocks wide: a way up without a ladder. */
    static void steps(final Plan p, final int x, final int ground, final int z) {
        for (int k = 0; k < 3; k++) {
            for (int side = 0; side < 2; side++) {
                for (int under = 1; under <= k; under++) p.put(x + k, ground + under, z + side, Blocks.STONE_BRICKS);
                p.put(x + k, ground + 1 + k, z + side, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
            }
        }
        p.fill(x + 3, ground + 1, z, x + 5, ground + 3, z + 1, Blocks.STONE_BRICKS);
    }

    static BlockState gate() {
        return Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH);
    }
}
