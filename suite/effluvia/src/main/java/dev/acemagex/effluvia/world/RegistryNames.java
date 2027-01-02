package dev.acemagex.effluvia.world;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.data.GameNames;
import dev.acemagex.effluvia.land.GivingBlock;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * {@link GameNames} from the game's registries.
 *
 * @param registries those of the world, or null to take every damage type for a real one
 */
record RegistryNames(RegistryAccess registries) implements GameNames {

    @Override
    public boolean has(final Kind kind, final String id) {
        final ResourceLocation at = ResourceLocation.parse(id);
        return switch (kind) {
            case BLOCK -> BuiltInRegistries.BLOCK.containsKey(at);
            case FLUID -> BuiltInRegistries.FLUID.containsKey(at);
            case ITEM -> BuiltInRegistries.ITEM.containsKey(at);
            case EFFECT -> BuiltInRegistries.MOB_EFFECT.containsKey(at);
            case PARTICLE -> BuiltInRegistries.PARTICLE_TYPE.get(at) instanceof SimpleParticleType;
            case EVENT -> BuiltInRegistries.GAME_EVENT.containsKey(at);
            case DAMAGE -> registries == null || registries.registryOrThrow(Registries.DAMAGE_TYPE).containsKey(at);
        };
    }

    @Override
    public Cloud cloud(final String block) {
        final Block b = block(block);
        if (b instanceof final CloudBlock cloud) {
            return cloud.look().rising() ? Cloud.RISING : Cloud.SINKING;
        }
        return b.getStateDefinition().getProperties().contains(CloudBlock.LAYERS) ? Cloud.FOREIGN : Cloud.NONE;
    }

    @Override
    public boolean gives(final String block) {
        return block(block) instanceof GivingBlock;
    }

    @Override
    public boolean stands(final String fluid) {
        return !BuiltInRegistries.FLUID.get(ResourceLocation.parse(fluid)).defaultFluidState().createLegacyBlock().isAir();
    }

    @Override
    public boolean air(final String block) {
        return block(block).defaultBlockState().isAir();
    }

    @Override
    public boolean hasState(final String block, final String property, final String value) {
        final Property<?> p = block(block).getStateDefinition().getProperty(property);
        return p != null && p.getValue(value).isPresent();
    }

    private static Block block(final String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }
}
