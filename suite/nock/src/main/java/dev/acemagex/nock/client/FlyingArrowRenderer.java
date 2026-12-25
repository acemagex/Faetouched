package dev.acemagex.nock.client;

import dev.acemagex.nock.arrow.FlyingArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** An arrow of Nock's in flight: for now it looks as the game's own. */
final class FlyingArrowRenderer extends ArrowRenderer<FlyingArrow> {

    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/projectiles/arrow.png");

    FlyingArrowRenderer(final EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(final FlyingArrow arrow) {
        return TEXTURE;
    }
}
