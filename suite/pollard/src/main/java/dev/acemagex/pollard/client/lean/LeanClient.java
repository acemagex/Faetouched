package dev.acemagex.pollard.client.lean;

import com.dtteam.dynamictrees.registry.DTRegistries;
import dev.acemagex.pollard.tree.Trunk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Trees drawn as they lean, and the player's switch for it. */
public final class LeanClient {

    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue LEANING;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        LEANING = b.comment("Whether trees are drawn as they lean. How they fall is the same either way, and a plumb line tells it too.")
                .translation("pollard.configuration.leaning_trees").define("leaning_trees", true);
        SPEC = b.build();
    }

    private LeanClient() {
    }

    public static void register(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> Leaning.INSTANCE.begin(LEANING.get())));
        modBus.addListener(FMLLoadCompleteEvent.class, e -> e.enqueueWork(SeenAgain::tell));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            if (e.getConfig().getSpec() == SPEC && Leaning.INSTANCE.want(LEANING.get())) Minecraft.getInstance().execute(LeanClient::drawAnew);
        });
        modBus.addListener(ModelEvent.ModifyBakingResult.class, e -> SlantedWood.wrap(e.getModels(), Trunk::isWood));
        // after Dynamic Trees' own, which it takes the place of
        modBus.addListener(EventPriority.LOWEST, EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(DTRegistries.FALLING_TREE.get(), FallingLean::new));
        NeoForge.EVENT_BUS.addListener(LevelEvent.Load.class, e -> {
            if (e.getLevel() instanceof final ClientLevel level) Leaning.INSTANCE.entered(level);
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof final ClientLevel level) Leaning.INSTANCE.left(level);
        });
    }

    private static void drawAnew() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.levelRenderer.allChanged();
    }
}
