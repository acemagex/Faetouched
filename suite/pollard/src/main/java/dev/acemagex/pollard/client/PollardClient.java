package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.pollard.Pollard;
import dev.acemagex.pollard.fell.SawPicks;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.fell.WedgesPicks;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.item.PlumbLineItem;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Pollard's client half: what a feller sees of the fall to come, and the plumb line. While nobody fells or measures a tree, a tick is two looks at nothing. */
@Mod(value = Pollard.MOD_ID, dist = Dist.CLIENT)
public final class PollardClient {

    public PollardClient(final IEventBus modBus) {
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.scene(SawPicks.SCENE, FellingView.INSTANCE);
            e.scene(WedgesPicks.SCENE, WedgesView.INSTANCE);
            e.scene(PlumbView.SCENE, PlumbView.INSTANCE);
        });
        modBus.addListener(RegisterStintClientEvent.class, e -> {
            e.stepClient(SawStep.ID, FellingView.INSTANCE);
            e.stepClient(WedgesStep.ID, WedgesView.INSTANCE);
        });
        PlumbLineItem.hang = PlumbView.INSTANCE::hang;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            final Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.isPaused()) return;
            FellingView.INSTANCE.tick(mc.level);
            PlumbView.INSTANCE.tick(mc.player);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            FellingView.INSTANCE.clear();
            PlumbView.INSTANCE.takeIn();
        });
    }
}
