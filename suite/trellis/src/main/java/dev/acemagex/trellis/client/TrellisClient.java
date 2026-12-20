package dev.acemagex.trellis.client;

import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.world.PestEntity;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.wiring.client.GardenViews;
import net.minecraft.client.model.EndermiteModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.SilverfishModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Trellis's client half, a {@code @Mod} of its own for the client dist (the suite's rule 4). 0.1.0 draws the pests with
 * vanilla's models and their own textures (no new art: placeholders until segment 10's renderers and the author's own):
 * walking and burrowing pests as a silverfish, flying pests as an endermite. The tiles use vanilla textures through
 * their model files.
 */
@Mod(value = Trellis.MOD_ID, dist = Dist.CLIENT)
public final class TrellisClient {

    static final ResourceLocation SILVERFISH = ResourceLocation.withDefaultNamespace("textures/entity/silverfish.png");
    static final ResourceLocation ENDERMITE = ResourceLocation.withDefaultNamespace("textures/entity/endermite.png");

    public TrellisClient(final IEventBus modBus) {
        GardenViews.register(modBus);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(TrellisRegistry.WALKING_PEST.get(),
                    c -> new PestRenderer<>(c, new SilverfishModel<>(c.bakeLayer(ModelLayers.SILVERFISH)), SILVERFISH));
            e.registerEntityRenderer(TrellisRegistry.FLYING_PEST.get(),
                    c -> new PestRenderer<>(c, new EndermiteModel<>(c.bakeLayer(ModelLayers.ENDERMITE)), ENDERMITE));
            e.registerEntityRenderer(TrellisRegistry.BURROWING_PEST.get(),
                    c -> new PestRenderer<>(c, new SilverfishModel<>(c.bakeLayer(ModelLayers.SILVERFISH)), SILVERFISH));
        });
    }

    /** A placeholder: a vanilla model with the texture made for it. */
    static final class PestRenderer<T extends PestEntity, M extends EntityModel<T>> extends MobRenderer<T, M> {
        private final ResourceLocation texture;

        PestRenderer(final EntityRendererProvider.Context c, final M model, final ResourceLocation texture) {
            super(c, model, 0.3f);
            this.texture = texture;
        }

        @Override
        public ResourceLocation getTextureLocation(final T entity) {
            return texture;
        }
    }
}
