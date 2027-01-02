package dev.acemagex.effluvia.land;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.effluvia.cloud.CloudBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * {@code effluvia:pocket}: a hollow with gas in it under the floor of a sea or a lake, with a whole wall all round, things on its
 * bottom that may give off more, and above it a stained floor with places that bubble. It is put at the lowest water over the floor.
 * Everything it is made of is the world's own file's to say.
 */
public final class PocketFeature extends Feature<PocketFeature.Pocket> {

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "effluvia");

    /** How far above the floor under its middle a column's floor is looked for. */
    private static final int UP = 4;
    /** With the wall and the stain round it, it stays within the chunks a feature may write to. */
    private static final int RADIUS = 6;

    static {
        FEATURES.register("pocket", () -> new PocketFeature(Pocket.CODEC));
    }

    /** So many blocks of a kind. */
    public record Some(BlockStateProvider state, IntProvider count) {
        static final Codec<Some> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("state").forGetter(Some::state),
                IntProvider.codec(0, 64).fieldOf("count").forGetter(Some::count)).apply(i, Some::new));
    }

    /**
     * @param gas    a cloud, as it lies in each cell
     * @param filled how much of the hollow holds it, from the end the gas moves to
     * @param radius of the hollow, beside its middle column
     * @param height of its middle
     * @param roof   blocks between the hollow and the water, at its middle
     * @param wall   what all round it is turned to
     * @param floor  what the sea floor over it is turned to
     * @param spread the share of the floor beside it, two blocks far, that is turned too
     * @param litter on its bottom, in place of the wall there
     * @param seep   in the floor right over gas, in place of the floor there
     * @param host   in the water over its middle
     */
    public record Pocket(BlockStateProvider gas, float filled, IntProvider radius, IntProvider height, int roof, BlockStateProvider wall,
                         BlockStateProvider floor, float spread, Optional<Some> litter, Optional<Some> seep,
                         Optional<BlockStateProvider> host) implements FeatureConfiguration {
        static final Codec<Pocket> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("gas").forGetter(Pocket::gas),
                Codec.floatRange(0, 1).optionalFieldOf("filled", 1F).forGetter(Pocket::filled),
                IntProvider.codec(1, RADIUS).fieldOf("radius").forGetter(Pocket::radius),
                IntProvider.codec(1, 8).fieldOf("height").forGetter(Pocket::height),
                Codec.intRange(1, 4).optionalFieldOf("roof", 1).forGetter(Pocket::roof),
                BlockStateProvider.CODEC.fieldOf("wall").forGetter(Pocket::wall),
                BlockStateProvider.CODEC.fieldOf("floor").forGetter(Pocket::floor),
                Codec.floatRange(0, 1).optionalFieldOf("spread", 0F).forGetter(Pocket::spread),
                Some.CODEC.optionalFieldOf("litter").forGetter(Pocket::litter),
                Some.CODEC.optionalFieldOf("seep").forGetter(Pocket::seep),
                BlockStateProvider.CODEC.optionalFieldOf("host").forGetter(Pocket::host)).apply(i, Pocket::new));
    }

    private PocketFeature(final Codec<Pocket> codec) {
        super(codec);
    }

    public static void register(final IEventBus modBus) {
        FEATURES.register(modBus);
    }

    @Override
    public boolean place(final FeaturePlaceContext<Pocket> at) {
        final WorldGenLevel level = at.level();
        final Pocket is = at.config();
        final RandomSource random = at.random();
        final BlockPos middle = at.origin();
        final int radius = is.radius().sample(random);
        final int height = is.height().sample(random);
        final int top = middle.getY() - 1 - is.roof();
        if (!water(level, middle) || top - height <= level.getMinBuildHeight()) {
            return false;
        }

        // The hollow: flat on top, deepest in the middle, nowhere nearer to the water than one block.
        final Set<BlockPos> hollow = new LinkedHashSet<>();
        final List<BlockPos> floor = new ArrayList<>();
        final int seen = radius + 2;
        for (int dx = -seen; dx <= seen; dx++) {
            for (int dz = -seen; dz <= seen; dz++) {
                final int away = dx * dx + dz * dz;
                if (away > (seen + 0.5) * (seen + 0.5)) {
                    continue;
                }
                final int ground = ground(level, middle.offset(dx, 0, dz), top - height);
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                final boolean inside = away <= (radius + 0.5) * (radius + 0.5) && (away == 0 || away <= (radius - 0.5) * (radius - 0.5) || random.nextFloat() < 0.7F);
                final int deep = Math.max(1, (int) Math.round(height * Math.sqrt(1 - away / ((radius + 1.0) * (radius + 1.0)))));
                boolean over = false;
                for (int y = Math.min(top, ground - 1); inside && y > top - deep; y--) {
                    hollow.add(new BlockPos(middle.getX() + dx, y, middle.getZ() + dz));
                    over = true;
                }
                // Solid up to where the look began: the real floor lies higher.
                if (ground < middle.getY() + UP && (over || random.nextFloat() < is.spread())) {
                    floor.add(new BlockPos(middle.getX() + dx, ground, middle.getZ() + dz));
                }
            }
        }

        final Set<BlockPos> walls = new LinkedHashSet<>();
        for (final BlockPos cell : hollow) {
            for (final Direction side : Direction.values()) {
                final BlockPos next = cell.relative(side);
                if (!hollow.contains(next)) {
                    walls.add(next);
                }
            }
        }
        if (hollow.isEmpty() || hollow.stream().anyMatch(p -> fixed(level, p)) || walls.stream().anyMatch(p -> fixed(level, p))) {
            return false;
        }

        // The wall before the hollow, so that gas never finds a gap.
        walls.forEach(p -> put(level, p, is.wall(), random));
        floor.stream().filter(p -> !fixed(level, p)).forEach(p -> put(level, p, is.floor(), random));
        fill(level, is, random, hollow);
        is.litter().ifPresent(s -> some(level, random, s, walls.stream().filter(p -> hollow.contains(p.above())).toList()));
        is.seep().ifPresent(s -> some(level, random, s, floor.stream()
                .filter(p -> !p.equals(middle.below()) && level.getBlockState(p.below()).getBlock() instanceof CloudBlock && water(level, p.above())).toList()));
        is.host().ifPresent(h -> put(level, middle, h, random));
        return true;
    }

    private void fill(final WorldGenLevel level, final Pocket is, final RandomSource random, final Set<BlockPos> hollow) {
        final List<BlockPos> cells = new ArrayList<>(hollow);
        final boolean rising = !(is.gas().getState(random, cells.getFirst()).getBlock() instanceof final CloudBlock c) || c.look().rising();
        final Comparator<BlockPos> byHeight = Comparator.comparingInt(BlockPos::getY);
        cells.sort(rising ? byHeight.reversed() : byHeight);
        final int full = Math.round(is.filled() * cells.size());
        for (int i = 0; i < cells.size(); i++) {
            if (i < full) {
                put(level, cells.get(i), is.gas(), random);
            } else {
                setBlock(level, cells.get(i), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private void some(final WorldGenLevel level, final RandomSource random, final Some of, final List<BlockPos> places) {
        final List<BlockPos> mixed = Util.toShuffledList(places.stream(), random);
        final int count = Math.min(of.count().sample(random), mixed.size());
        mixed.subList(0, count).forEach(p -> put(level, p, of.state(), random));
    }

    private void put(final WorldGenLevel level, final BlockPos pos, final BlockStateProvider what, final RandomSource random) {
        setBlock(level, pos, what.getState(random, pos));
    }

    /** The height of the ground in this column, or the least number if there is none between just above the middle's floor and {@code down}. */
    private static int ground(final WorldGenLevel level, final BlockPos at, final int down) {
        final BlockPos.MutableBlockPos p = at.mutable();
        for (int y = at.getY() + UP; y > down; y--) {
            final BlockState state = level.getBlockState(p.setY(y));
            if (state.blocksMotion()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean water(final WorldGenLevel level, final BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    /** What the world's other features leave alone too, and anything with something in it. */
    private static boolean fixed(final WorldGenLevel level, final BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.FEATURES_CANNOT_REPLACE) || state.hasBlockEntity();
    }
}
