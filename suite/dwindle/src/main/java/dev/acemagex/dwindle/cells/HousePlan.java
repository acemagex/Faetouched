package dev.acemagex.dwindle.cells;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The small house of {@code /dwindle house} (docs/tiny-blocks.md), tiny block for tiny block: a room with a loft in one real block, and
 * its front garden in another. Walls, roof and floor are whole tiny blocks; what a hand is laid on is a small piece. Its door looks
 * south.
 */
final class HousePlan {

    /** The house without its eaves: along x and along z. */
    private static final int WIDE = 13;
    private static final int DEEP = 11;
    /** From the ground to the floor of the loft. */
    private static final int HIGH = 4;
    /** The west wall and the back wall. */
    private static final int WEST = 1;
    private static final int BACK = 2;
    /** Where the door is, along x. */
    private static final int DOOR = WEST + 6;
    private static final int LAST = TinyCells.SIDE - 1;

    private HousePlan() {
    }

    /** The real block that the house stands in. */
    static TinyCells house() {
        final Plan p = garden(Direction.NORTH);
        build(p);
        return lawn(p);
    }

    /** The one before it. */
    static TinyCells front() {
        final Plan p = garden(Direction.SOUTH);
        p.put(DOOR, 1, LAST, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
        return lawn(p);
    }

    /** For tests: a house without a fence, so that it stands beside others like it. */
    static TinyCells inARow() {
        final Plan p = new Plan(EnumSet.noneOf(Direction.class));
        build(p);
        return lawn(p);
    }

    // ---- outside ----------------------------------------------------------------------------------------------------

    /** A fence on three sides, and the path to the door. */
    private static Plan garden(final Direction end) {
        final Set<Direction> ends = EnumSet.of(Direction.WEST, Direction.EAST, end);
        final Plan p = new Plan(ends);
        for (final Direction d : ends) {
            for (int i = 0; i <= LAST; i++) p.put(d == Direction.WEST ? 0 : d == Direction.EAST ? LAST : i, 1, d == Direction.NORTH ? 0 : d == Direction.SOUTH ? LAST : i, Blocks.OAK_FENCE);
        }
        p.fill(DOOR, 0, 0, DOOR, 0, LAST, Blocks.GRAVEL);
        return p;
    }

    /** Grass wherever the ground is still bare, and flowers here and there, the same at every laying. */
    private static TinyCells lawn(final Plan p) {
        final Block[] kinds = {Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.SHORT_GRASS, Blocks.CORNFLOWER};
        int n = 0;
        for (int z = 0; z <= LAST; z++) {
            for (int x = 0; x <= LAST; x++) {
                if (!p.get(x, 0, z).isAir()) continue;
                p.put(x, 0, z, Blocks.GRASS_BLOCK);
                if ((x * 7 + z * 13 + x * z) % 11 == 0 && p.get(x, 1, z).isAir()) p.put(x, 1, z, kinds[n++ % kinds.length]);
            }
        }
        return p.done();
    }

    // ---- the house --------------------------------------------------------------------------------------------------

    private static void build(final Plan p) {
        final int east = WEST + WIDE - 1;
        final int front = BACK + DEEP - 1;
        p.fill(WEST, 0, BACK, east, 0, front, Blocks.SPRUCE_PLANKS);

        // walls, on a foot of stone, between posts
        for (int y = 1; y <= HIGH; y++) {
            final Block of = y == 1 ? Blocks.COBBLESTONE : Blocks.WHITE_TERRACOTTA;
            p.fill(WEST, y, BACK, east, y, BACK, of);
            p.fill(WEST, y, front, east, y, front, of);
            p.fill(WEST, y, BACK, WEST, y, front, of);
            p.fill(east, y, BACK, east, y, front, of);
            for (final int x : new int[] {WEST, east}) for (final int z : new int[] {BACK, front}) p.put(x, y, z, Blocks.OAK_LOG);
        }
        roof(p);

        // windows down to the floor: the eyes of somebody tiny are not a whole block above it
        for (final int x : new int[] {WEST + 2, WEST + 3, WEST + 9, WEST + 10}) p.fill(x, 1, front, x, 2, front, Blocks.GLASS_PANE);
        for (final int x : new int[] {WEST, east}) {
            p.fill(x, 1, BACK + 4, x, 2, BACK + 6, Blocks.GLASS_PANE);
            p.fill(x, HIGH + 1, BACK + 5, x, HIGH + 2, BACK + 5, Blocks.GLASS_PANE);
        }

        // the loft over the back half, with a lamp in its floor. The ladder stands on a post at its edge, so that one climbs straight on over
        // it: beside a ladder on the far wall, somebody of less than a block falls into the hole
        p.fill(WEST + 1, HIGH, BACK + 1, east - 1, HIGH, BACK + 5, Blocks.OAK_PLANKS);
        p.put(WEST + 6, HIGH, BACK + 4, Blocks.REDSTONE_LAMP);
        p.fill(WEST + 2, 1, BACK + 5, WEST + 2, HIGH - 1, BACK + 5, Blocks.OAK_LOG);
        p.put(WEST + 1, HIGH + 1, BACK + 5, Blocks.OAK_FENCE);
        p.fill(WEST + 3, HIGH + 1, BACK + 5, east - 1, HIGH + 1, BACK + 5, Blocks.OAK_FENCE);
        p.fill(WEST + 9, HIGH + 1, BACK + 2, WEST + 10, HIGH + 1, BACK + 3, Blocks.HAY_BLOCK);

        p.fill(WEST + 3, 1, BACK + 1, WEST + 5, 2, BACK + 1, Blocks.BOOKSHELF);
        p.fill(WEST + 4, 1, BACK + 5, WEST + 8, 1, BACK + 8, Blocks.RED_CARPET);
        // tables: slabs, with small things standing on them
        p.fill(WEST + 10, 1, BACK + 5, WEST + 10, 1, BACK + 6, Blocks.OAK_SLAB);
        p.put(WEST + 5, HIGH + 1, BACK + 2, Blocks.OAK_SLAB);
        furnish(p, front);
    }

    /** The small pieces. Two of them fit side by side into a tiny block, so places here are twice as large. */
    private static void furnish(final Plan p, final int front) {
        // two leaves fill one tiny block, and lie against its outer side
        p.fill(DOOR, 1, front, DOOR, 1, front, Blocks.AIR);
        leaf(p, 2 * DOOR, 2, 2 * front + 1, DoorHingeSide.LEFT);
        leaf(p, 2 * DOOR + 1, 2, 2 * front + 1, DoorHingeSide.RIGHT);

        // beside the door, where a hand finds it
        p.small(2 * (DOOR + 2), 3, 2 * front - 1, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.NORTH));
        for (int y = 2; y < 2 * (HIGH + 1); y++) p.small(2 * (WEST + 2), y, 2 * (BACK + 6), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));

        p.small(2 * (WEST + 10), 2, 2 * (BACK + 1), chest());
        p.small(2 * (WEST + 7), 2 * (HIGH + 1), 2 * (BACK + 1), chest());
        p.small(2 * (WEST + 7), 2, 2 * (BACK + 1), Blocks.CRAFTING_TABLE.defaultBlockState());

        p.small(2 * (WEST + 10), 3, 2 * (BACK + 5), Blocks.CANDLE.defaultBlockState());
        p.small(2 * (WEST + 10) + 1, 3, 2 * (BACK + 6), Blocks.POTTED_POPPY.defaultBlockState());
        p.small(2 * (WEST + 5), 2 * (HIGH + 1) + 1, 2 * (BACK + 2), Blocks.LANTERN.defaultBlockState());
        // under the eaves
        p.small(2 * (DOOR + 1), 2 * HIGH - 1, 2 * (front + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void leaf(final Plan p, final int x, final int y, final int z, final DoorHingeSide hinge) {
        final BlockState shut = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HINGE, hinge);
        p.small(x, y, z, shut.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        p.small(x, y + 1, z, shut.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** From the eaves up to the ridge, and the wall beneath it at both ends. */
    private static void roof(final Plan p) {
        for (int k = 0; k <= DEEP / 2; k++) {
            for (int x = WEST - 1; x <= WEST + WIDE; x++) {
                p.put(x, HIGH + k, BACK - 1 + k, stair(Direction.SOUTH));
                p.put(x, HIGH + k, BACK + DEEP - k, stair(Direction.NORTH));
            }
            if (k > 0) for (final int x : new int[] {WEST, WEST + WIDE - 1}) p.fill(x, HIGH + k, BACK + k, x, HIGH + k, BACK + DEEP - k - 1, Blocks.WHITE_TERRACOTTA);
        }
        p.fill(WEST - 1, HIGH + DEEP / 2 + 1, BACK + DEEP / 2, WEST + WIDE, HIGH + DEEP / 2 + 1, BACK + DEEP / 2, Blocks.DARK_OAK_SLAB);
    }

    private static BlockState stair(final Direction up) {
        return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, Half.BOTTOM);
    }

    private static BlockState chest() {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
    }
}
