package dev.acemagex.effluvia.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.Surroundings;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * What the reactions of one level read and do in it beside gas. It drops nothing itself. Server thread only. A data load
 * makes a new one: what a block is taken for is worked out once, and tags may have changed.
 */
public final class WorldSurroundings implements Surroundings {

    private static final Logger LOG = LogUtils.getLogger();
    /** Vanilla crops grow only in this much light, so gas beside a darker one would tick it for nothing. */
    private static final int LIGHT_TO_GROW = 9;
    private static final float WARM = 1.0F;
    /** Blocks above a cell looked through for shade, from the top. */
    private static final int SHADE_REACH = 64;
    private static final double SPREAD = 0.3;
    private static final double PARTICLE_SPEED = 0.02;

    private final ServerLevel level;
    private final List<Bleaching> bleaches;
    private final Predicate<BlockState> shades;
    private final Map<Reaction.Partner, Predicate<BlockState>> partners = new IdentityHashMap<>();
    /** What a block bleaches into, itself if it does not. */
    private final Map<BlockState, BlockState> bleached = new Reference2ObjectOpenHashMap<>();
    private final Set<String> warned = new HashSet<>();

    private record Bleaching(Predicate<BlockState> from, BlockState to, Set<Block> spared) {
    }

    /** @param shades the blocks that let light through and still count as shade for {@link Condition#SKY} */
    public WorldSurroundings(final ServerLevel level, final List<Definitions.Bleach> bleaches, final Predicate<BlockState> shades) {
        this.level = level;
        this.shades = shades;
        this.bleaches = bleaches.stream().map(b -> {
            final Set<Block> spared = new HashSet<>();
            b.except().forEach(id -> spared.add(block(id)));
            spared.add(block(b.to()));
            return new Bleaching(isBlock(b.from()), block(b.to()).defaultBlockState(), spared);
        }).toList();
    }

    private static Block block(final String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static <T> TagKey<T> tag(final ResourceKey<Registry<T>> registry, final String ref) {
        return TagKey.create(registry, ResourceLocation.parse(ref.substring(1)));
    }

    private static Predicate<BlockState> isBlock(final String ref) {
        if (ref.startsWith("#")) {
            final TagKey<Block> tag = tag(Registries.BLOCK, ref);
            return s -> s.is(tag);
        }
        final Block block = block(ref);
        return s -> s.is(block);
    }

    private static Predicate<FluidState> isFluid(final String ref) {
        if (ref.startsWith("#")) {
            final TagKey<Fluid> tag = tag(Registries.FLUID, ref);
            return s -> s.is(tag);
        }
        final Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(ref));
        return s -> s.getType() == fluid;
    }

    // --- Partners ---

    @Override
    public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
        final BlockPos pos = new BlockPos(x, y, z);
        final BlockState state = ReadyBlocks.at(level, pos);
        return state != null && partners.computeIfAbsent(partner, WorldSurroundings::test).test(state)
                && (!(partner instanceof final Reaction.OfBlock b) || !b.growing() || isGrowing(pos, state));
    }

    private static Predicate<BlockState> test(final Reaction.Partner partner) {
        return switch (partner) {
            case final Reaction.OfGas g -> throw new IllegalArgumentException("a gas is no block: " + g);
            case final Reaction.OfBlock b -> isBlock(b.ref()).and(s -> b.state().entrySet().stream()
                    .allMatch(e -> e.getValue().equals(valueOf(s, s.getBlock().getStateDefinition().getProperty(e.getKey())))));
            case final Reaction.OfFluid f -> {
                final Predicate<FluidState> is = isFluid(f.ref());
                // The fluid's own block: a waterlogged block or a water plant holds a source too, and is no such block.
                yield s -> !s.getFluidState().isEmpty() && is.test(s.getFluidState())
                        && (!f.source() || s.getFluidState().isSource() && s == s.getFluidState().createLegacyBlock());
            }
        };
    }

    private static <T extends Comparable<T>> String valueOf(final BlockState state, final Property<T> property) {
        return property == null ? null : property.getName(state.getValue(property));
    }

    private boolean isGrowing(final BlockPos pos, final BlockState state) {
        try {
            return state.getBlock() instanceof final BonemealableBlock crop && level.getRawBrightness(pos, 0) >= LIGHT_TO_GROW
                    && crop.isValidBonemealTarget(level, pos, state);
        } catch (final RuntimeException e) {
            warnOnce("asking whether a crop can grow", pos, e);
            return false;
        }
    }

    // --- Conditions ---

    @Override
    public boolean holds(final int x, final int y, final int z, final Condition condition) {
        final BlockPos pos = new BlockPos(x, y, z);
        return switch (condition) {
            case ALWAYS -> true;
            case ULTRAWARM -> level.dimensionType().ultraWarm();
            case DAY -> level.isDay();
            case STORM -> level.isThundering() && level.isRainingAt(pos);
            case WARM -> level.getBiome(pos).value().getBaseTemperature() >= WARM;
            case SNOWY -> level.getBiome(pos).value().coldEnoughToSnow(pos);
            case SKY -> level.canSeeSky(pos) && !isShaded(pos);
        };
    }

    private boolean isShaded(final BlockPos pos) {
        final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = top - 1; y > pos.getY() && y >= top - SHADE_REACH; y--) {
            if (shades.test(level.getBlockState(at.set(pos.getX(), y, pos.getZ())))) {
                return true;
            }
        }
        return false;
    }

    // --- Block results ---

    @Override
    public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
        final BlockState state = ReadyBlocks.at(level, new BlockPos(x, y, z));
        return state != null && switch (result) {
            case final Reaction.SetState s -> with(state, s.state()) != null;
            // Crop sticks standing in lava burn at a random tick, and drop what they are made of.
            case final Reaction.Tick t -> !state.getFluidState().is(FluidTags.LAVA);
            default -> true;
        };
    }

    @Override
    public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
        final BlockPos pos = new BlockPos(x, y, z);
        return switch (result) {
            case final Reaction.MakeGas g -> throw new IllegalArgumentException("not a block: " + g);
            case final Reaction.PutBlock b -> set(pos, block(b.block()).defaultBlockState());
            case final Reaction.PutFluid f -> {
                final FluidState fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(f.fluid())).defaultFluidState();
                final boolean dries = f.atPartner() && level.dimensionType().ultraWarm() && fluid.is(FluidTags.WATER);
                yield set(pos, dries ? Blocks.AIR.defaultBlockState() : fluid.createLegacyBlock());
            }
            case final Reaction.SetState s -> {
                final BlockState to = with(level.getBlockState(pos), s.state());
                yield to != null && set(pos, to);
            }
            case final Reaction.Tick t -> tick(pos, t.times());
        };
    }

    private boolean set(final BlockPos pos, final BlockState state) {
        return Writes.set(level, pos, state, Block.UPDATE_ALL);
    }

    /** The state with these properties changed and the others kept, or null if it lacks one or its value. */
    private static BlockState with(final BlockState state, final Map<String, String> changes) {
        BlockState to = state;
        for (final Map.Entry<String, String> e : changes.entrySet()) {
            final Property<?> property = state.getBlock().getStateDefinition().getProperty(e.getKey());
            to = property == null ? null : with(to, property, e.getValue());
            if (to == null) {
                return null;
            }
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState with(final BlockState state, final Property<T> property, final String value) {
        final Optional<T> to = property.getValue(value);
        return to.isPresent() ? state.setValue(property, to.get()) : null;
    }

    private boolean tick(final BlockPos pos, final int times) {
        try {
            for (int i = 0; i < times; i++) {
                // Read again each time: a tick can change it.
                level.getBlockState(pos).randomTick(level, pos, level.getRandom());
            }
            return true;
        } catch (final RuntimeException e) {
            warnOnce("a random tick given by a reaction", pos, e);
            return false;
        }
    }

    /** Another mod's block threw: said once for each block, and the reaction goes without it. */
    private void warnOnce(final String what, final BlockPos pos, final RuntimeException e) {
        final String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        if (warned.add(what + block)) {
            LOG.warn("{} failed on {} at {}", what, block, pos.toShortString(), e);
        }
    }

    // --- Bursts, vibrations, bleaching ---

    @Override
    public void explode(final int x, final int y, final int z, final double power, final boolean fire, final boolean breaksBlocks) {
        try {
            level.explode(null, null, null, x + 0.5, y + 0.5, z + 0.5, (float) power, fire,
                    breaksBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        } catch (final RuntimeException e) {
            Writes.warnOnce("an explosion", new BlockPos(x, y, z), e);
        }
    }

    @Override
    public void particles(final int x, final int y, final int z, final String particle, final int count) {
        if (BuiltInRegistries.PARTICLE_TYPE.get(ResourceLocation.parse(particle)) instanceof final SimpleParticleType type) {
            for (final ServerPlayer player : level.players()) {
                level.sendParticles(player, type, true, x + 0.5, y + 0.5, z + 0.5, count, SPREAD, SPREAD, SPREAD, PARTICLE_SPEED);
            }
        }
    }

    @Override
    public void vibrate(final int x, final int y, final int z, final String event) {
        BuiltInRegistries.GAME_EVENT.getHolder(ResourceLocation.parse(event))
                .ifPresent(e -> level.gameEvent(null, e, new Vec3(x + 0.5, y + 0.5, z + 0.5)));
    }

    @Override
    public void bleach(final int x, final int y, final int z, final int radius) {
        final BlockPos centre = new BlockPos(x, y, z);
        for (final BlockPos pos : BlockPos.betweenClosed(centre.offset(-radius, -radius, -radius), centre.offset(radius, radius, radius))) {
            final BlockState state = pos.distSqr(centre) > radius * radius ? null : ReadyBlocks.at(level, pos);
            if (state == null) {
                continue;
            }
            final BlockState to = bleached.computeIfAbsent(state, this::bleach);
            if (to != state) {
                set(pos.immutable(), to);
            }
        }
    }

    /** The first entry that fits decides, also when it spares the block. A block that holds things is left alone. */
    private BlockState bleach(final BlockState state) {
        for (final Bleaching b : bleaches) {
            if (b.from.test(state)) {
                return state.hasBlockEntity() || b.spared.contains(state.getBlock()) ? state : b.to;
            }
        }
        return state;
    }
}
