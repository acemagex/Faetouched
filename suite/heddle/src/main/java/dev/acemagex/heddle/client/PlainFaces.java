package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.client.OwnFace;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** A model with faces of its own where nothing knows how to draw them: every one carries its darkness in its colour. Internal. */
final class PlainFaces extends BakedModelWrapper<BakedModel> {

    PlainFaces(final BakedModel model) {
        super(model);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource random, final ModelData data, @Nullable final RenderType type) {
        return OwnFace.plain(super.getQuads(state, side, random, data, type));
    }
}
