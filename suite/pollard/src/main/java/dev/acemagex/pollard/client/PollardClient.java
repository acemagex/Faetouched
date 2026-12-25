package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.pollard.Pollard;
import dev.acemagex.pollard.client.lean.LeanClient;
import dev.acemagex.pollard.fell.SawPicks;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.fell.WedgesPicks;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.item.PlumbLineItem;
import dev.acemagex.pollard.log.CutPicks;
import dev.acemagex.pollard.log.CutStep;
import dev.acemagex.pollard.log.Logs;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Pollard's client half: trees drawn as they lean, what a feller sees of the fall to come, and the plumb line. While nobody works on a tree or a log or measures one, a tick is three looks at nothing. */
@Mod(value = Pollard.MOD_ID, dist = Dist.CLIENT)
public final class PollardClient {

    public PollardClient(final IEventBus modBus, final ModContainer container) {
        LeanClient.register(modBus, container);
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.scene(SawPicks.SCENE, FellingView.INSTANCE);
            e.scene(WedgesPicks.SCENE, WedgesView.INSTANCE);
            e.scene(PlumbView.SCENE, PlumbView.INSTANCE);
            e.scene(CutPicks.SCENE, CutView.INSTANCE);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(Logs.FELLED_LOG.get(), LogRenderer::new));
        modBus.addListener(RegisterStintClientEvent.class, e -> {
            e.stepClient(SawStep.ID, FellingView.INSTANCE);
            e.stepClient(WedgesStep.ID, WedgesView.INSTANCE);
            e.stepClient(CutStep.LIMB, CutView.INSTANCE);
            e.stepClient(CutStep.BUCK, CutView.INSTANCE);
        });
        PlumbLineItem.hang = PlumbView.INSTANCE::hang;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            final Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.isPaused()) return;
            FellingView.INSTANCE.tick(mc.level);
            CutView.INSTANCE.tick(mc.level, mc.player);
            PlumbView.INSTANCE.tick(mc.player);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            FellingView.INSTANCE.clear();
            CutView.INSTANCE.clear();
            PlumbView.INSTANCE.takeIn();
        });
    }
}
