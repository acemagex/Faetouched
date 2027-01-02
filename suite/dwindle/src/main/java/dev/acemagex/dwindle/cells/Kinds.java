package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Which blocks a tiny hand has to do with (docs/tiny-hands.md), and how many each is worth. */
public final class Kinds {

    /** Small furniture, which comes at half the size of a tiny block. */
    private static final TagKey<Block> SMALL = TagKey.create(Registries.BLOCK, Dwindle.id("small"));
    /** Blocks that no tiny hand sets down or carves: what would stand there and not do its work. */
    private static final TagKey<Block> NOT_YET = TagKey.create(Registries.BLOCK, Dwindle.id("not_tiny_yet"));

    private static final IntegerProperty[] SEVERAL = {BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS, BlockStateProperties.LAYERS, BlockStateProperties.FLOWER_AMOUNT};

    private Kinds() {
    }

    /** Whether it can stand there as a whole tiny block: nothing that holds something, does something, stands in several at once, or leaves a bucket behind. */
    public static boolean whole(final BlockState s) {
        final Block b = s.getBlock();
        return !(b instanceof EntityBlock) && !several(s) && !s.hasProperty(BlockStateProperties.BED_PART) && !s.isSignalSource() && b.defaultDestroyTime() >= 0
                && b.asItem() instanceof BlockItem item && !(item instanceof SolidBucketItem) && !s.is(NOT_YET) && !s.is(SMALL);
    }

    /** Whether it is one part of something that stands in two blocks at once, or in three, as another mod's tall doors do: each says which. */
    private static boolean several(final BlockState s) {
        return s.getProperties().stream().anyMatch(p -> p instanceof EnumProperty<?> && p.getValue("lower").isPresent() && p.getValue("upper").isPresent());
    }

    /** Whether it is small furniture. A kind is always of one size, so a number of them in the bag is clear. */
    public static boolean small(final BlockState s) {
        final Block b = s.getBlock();
        // a pot is small with whatever stands in it: another mod may have told nobody of its potted plants
        final Block of = b instanceof FlowerPotBlock pot ? pot.getEmptyPot() : b;
        return of.defaultBlockState().is(SMALL) && (!(b instanceof EntityBlock) || b instanceof ChestBlock) && b.defaultDestroyTime() >= 0 && of.asItem() instanceof BlockItem;
    }

    /** What was set down for it, and how many of each: a pot with a flower in it was both, and the flower a plain one. */
    public static Map<Kind, Integer> paid(final Piece of) {
        final Map<Kind, Integer> out = new LinkedHashMap<>();
        if (of.state().getBlock() instanceof FlowerPotBlock pot && pot.getEmptyPot() != pot) {
            out.put(new Kind(Kind.of(pot.getEmptyPot()).id(), of.own()), 1);
            out.merge(Kind.of(pot.getPotted()), 1, Integer::sum);
        } else {
            out.put(of.kind(), pieces(of.state()));
        }
        return out;
    }

    /** How many of this kind one real one makes. */
    public static int each(final Block b) {
        return small(b.defaultBlockState()) ? TinyCells.SIZE * (Spot.PARTS - 1) : TinyCells.SIZE;
    }

    /**
     * Whether it is carved, pixel by pixel: a plain full block, for which one item was set down. The pixels of a stair wouldn't come out even
     * with the tiny stairs that its item makes.
     */
    public static boolean carved(final BlockGetter level, final BlockPos pos, final BlockState s) {
        return whole(s) && pieces(s) == 1 && s.getRenderShape() == RenderShape.MODEL && s.getFluidState().isEmpty() && !s.isStickyBlock()
                && s.isCollisionShapeFullBlock(level, pos) && Block.isShapeFullBlock(s.getShape(level, pos));
    }

    /** The state of a {@link #carved} block as it would be with nothing beside it: what it has of its neighbours doesn't make it another one. */
    static BlockState alone(final BlockState s) {
        BlockState out = s.hasProperty(BlockStateProperties.DISTANCE) ? s.setValue(BlockStateProperties.DISTANCE, LeavesBlock.DECAY_DISTANCE) : s;
        if (out.hasProperty(BlockStateProperties.SNOWY)) out = out.setValue(BlockStateProperties.SNOWY, false);
        if (s.getBlock() instanceof HugeMushroomBlock) for (final BooleanProperty side : PipeBlock.PROPERTY_BY_DIRECTION.values()) out = out.setValue(side, true);
        return out;
    }

    /** How many were set down for it: a double slab is two, and of what stands in two places one half counts. */
    public static int pieces(final BlockState s) {
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return 0;
        if (s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return 0;
        if (s.hasProperty(BlockStateProperties.SLAB_TYPE)) return s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
        for (final IntegerProperty p : SEVERAL) if (s.hasProperty(p)) return s.getValue(p);
        return 1;
    }
}
