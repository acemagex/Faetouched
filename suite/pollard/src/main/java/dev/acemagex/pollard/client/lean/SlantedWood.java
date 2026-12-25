package dev.acemagex.pollard.client.lean;

import dev.acemagex.pollard.client.lean.Leaning.Slant;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Dynamic Trees' model of a kind of wood, whose faces are slanted where a leaning tree stands. Asked for its faces any other
 * way, as by a tree that falls or a log that lies, it gives them as they are.
 */
final class SlantedWood extends BakedModelWrapper<BakedModel> {

    private static final ModelProperty<Slant> SLANT = new ModelProperty<>();
    private static final ModelProperty<FlatLight> LIGHT = new ModelProperty<>();

    private SlantedWood(final BakedModel wood) {
        super(wood);
    }

    /** Puts one about the model of every state of these blocks. */
    static void wrap(final Map<ModelResourceLocation, BakedModel> models, final Predicate<Block> wood) {
        final Map<BakedModel, SlantedWood> wrapped = new IdentityHashMap<>();
        for (final Block block : BuiltInRegistries.BLOCK) {
            if (!wood.test(block)) continue;
            for (final BlockState state : block.getStateDefinition().getPossibleStates()) {
                final ModelResourceLocation at = BlockModelShaper.stateToModelLocation(state);
                final BakedModel model = models.get(at);
                if (model != null && !(model instanceof SlantedWood)) models.put(at, wrapped.computeIfAbsent(model, SlantedWood::new));
            }
        }
    }

    @Override
    public ModelData getModelData(final BlockAndTintGetter level, final BlockPos at, final BlockState state, final ModelData data) {
        final ModelData own = super.getModelData(level, at, state, data);
        final Optional<Slant> slant = Leaning.INSTANCE.slant(state, level, at);
        if (slant.isEmpty()) return own;
        final ModelData.Builder leaning = own.derive().with(SLANT, slant.get());
        if (!Minecraft.useAmbientOcclusion()) leaning.with(LIGHT, FlatLight.of(state, level, at));
        return leaning.build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource random, final ModelData data, @Nullable final RenderType type) {
        final List<BakedQuad> faces = super.getQuads(state, side, random, data, type);
        final Slant slant = data.get(SLANT);
        if (slant == null || faces.isEmpty()) return faces;
        final FlatLight light = data.get(LIGHT);
        return faces.stream().map(upright -> {
            final BakedQuad slanted = Shear.moved(upright, slant::at);
            return light == null ? slanted : light.on(slanted, upright);
        }).toList();
    }
}
