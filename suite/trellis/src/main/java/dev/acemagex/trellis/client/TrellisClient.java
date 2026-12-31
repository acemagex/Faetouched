package dev.acemagex.trellis.client;

import dev.acemagex.heddle.api.client.HudQuery;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.world.LastPlanted;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.wiring.client.GardenViews;
import dev.acemagex.trellis.wiring.client.RingRow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EndermiteModel;
import net.minecraft.client.model.SilverfishModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Trellis's client half, a {@code @Mod} of its own for the client dist (the suite's rule 4). The tiles are block models,
 * plants and weeds by their kind ({@link TileModels}); the pests vanilla's models, by their type ({@link PestLook}): walking
 * and burrowing pests a silverfish, flying pests an endermite.
 */
@Mod(value = Trellis.MOD_ID, dist = Dist.CLIENT)
public final class TrellisClient {

    static final ResourceLocation SILVERFISH = ResourceLocation.withDefaultNamespace("textures/entity/silverfish.png");
    static final ResourceLocation ENDERMITE = ResourceLocation.withDefaultNamespace("textures/entity/endermite.png");

    public TrellisClient(final IEventBus modBus) {
        GardenViews.register(modBus);
        TileModels.register(modBus);
        SeedLook.register(modBus);
        PickOutline.register();
        PressInput.register();
        WheelInput.register();
        final GardenHud hud = new GardenHud();
        if (Trellis.TEST) RingRow.register(() -> hud.visible(new HudQuery(Minecraft.getInstance().player)));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> LastPlanted.left());
        // another server behind the same connection: no logging out is said
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> LastPlanted.left());
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.hudPiece(GardenHud.ID, hud));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(TrellisRegistry.WALKING_PEST.get(),
                    c -> new PestLook<>(c, new SilverfishModel<>(c.bakeLayer(ModelLayers.SILVERFISH)), SILVERFISH));
            e.registerEntityRenderer(TrellisRegistry.FLYING_PEST.get(),
                    c -> new PestLook<>(c, new EndermiteModel<>(c.bakeLayer(ModelLayers.ENDERMITE)), ENDERMITE));
            e.registerEntityRenderer(TrellisRegistry.BURROWING_PEST.get(),
                    c -> new PestLook<>(c, new SilverfishModel<>(c.bakeLayer(ModelLayers.SILVERFISH)), SILVERFISH));
        });
    }
}
