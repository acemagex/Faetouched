package dev.acemagex.pollard.client.lean;

import java.util.Optional;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/**
 * The light before each side of wood as thick as its block, for when smooth lighting is off. Then a side that lies on the edge
 * of its block is lit from the block before it, and any other, as one that is slanted, from inside its own, where no light
 * comes in solid wood. So each side brings along what it had upright: the game and Sodium take the brighter of the two.
 */
record FlatLight(int[] before) {

    /** None for wood that lets light into its block: that is lit as it is upright. Thicker wood than a block does too. */
    static Optional<FlatLight> of(final BlockState state, final BlockAndTintGetter level, final BlockPos at) {
        if (!state.isSolidRender(level, at)) return Optional.empty();
        final int[] before = new int[Direction.values().length];
        for (final Direction side : Direction.values()) before[side.ordinal()] = LevelRenderer.getLightColor(level, at.relative(side));
        return Optional.of(new FlatLight(before));
    }

    /** The face with this light on it; the one given stays as it is. */
    BakedQuad on(final BakedQuad quad) {
        final int[] all = quad.getVertices().clone();
        final int light = before[quad.getDirection().ordinal()];
        for (int at = IQuadTransformer.UV2; at < all.length; at += IQuadTransformer.STRIDE) all[at] = brighter(all[at], light);
        return new BakedQuad(all, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static int brighter(final int one, final int other) {
        return LightTexture.pack(Math.max(LightTexture.block(one), LightTexture.block(other)), Math.max(LightTexture.sky(one), LightTexture.sky(other)));
    }
}
