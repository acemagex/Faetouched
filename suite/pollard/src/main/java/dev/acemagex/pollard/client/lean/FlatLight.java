package dev.acemagex.pollard.client.lean;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/**
 * The light before each side of a block of wood, for when smooth lighting is off. Then the game lights a side that lies on the
 * edge of its block, or beyond it, from the block before it, and any other from its own. A slanted side lies on no edge, so in
 * solid wood, where no light comes, it would be black. So each side brings along what it has upright: the game and Sodium take
 * the brighter of the two.
 */
record FlatLight(int[] before) {

    /** As near to the edge as the game calls being on it. */
    private static final float NEAR = 1.0E-4F;

    static FlatLight of(final BlockState state, final BlockAndTintGetter level, final BlockPos at) {
        final int[] before = new int[Direction.values().length];
        // asked for the wood, as the game does: a neighbour that glows by itself doesn't make this glow
        for (final Direction side : Direction.values()) before[side.ordinal()] = LevelRenderer.getLightColor(level, state, at.relative(side));
        return new FlatLight(before);
    }

    /** The slanted face with the light it has upright; the one given stays as it is. */
    BakedQuad on(final BakedQuad slanted, final BakedQuad upright) {
        if (!onTheEdge(upright)) return slanted;
        final int[] all = slanted.getVertices().clone();
        final int light = before[slanted.getDirection().ordinal()];
        for (int at = IQuadTransformer.UV2; at < all.length; at += IQuadTransformer.STRIDE) all[at] = brighter(all[at], light);
        return new BakedQuad(all, slanted.getTintIndex(), slanted.getDirection(), slanted.getSprite(), slanted.isShade(), slanted.hasAmbientOcclusion());
    }

    private static boolean onTheEdge(final BakedQuad upright) {
        final Direction to = upright.getDirection();
        final int[] all = upright.getVertices();
        for (int at = IQuadTransformer.POSITION; at < all.length; at += IQuadTransformer.STRIDE) {
            final float out = Float.intBitsToFloat(all[at + to.getAxis().ordinal()]);
            if (to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? out <= 1 - NEAR : out >= NEAR) return false;
        }
        return true;
    }

    private static int brighter(final int one, final int other) {
        return LightTexture.pack(Math.max(LightTexture.block(one), LightTexture.block(other)), Math.max(LightTexture.sky(one), LightTexture.sky(other)));
    }
}
