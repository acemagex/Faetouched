package dev.acemagex.dwindle.client;

import dev.acemagex.dwindle.Dwindle;
import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.dwindle.net.GrowMessage;
import dev.acemagex.dwindle.tiny.WayBack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Dwindle's client half: the camera, most of it in the mixins, how tiny blocks look, and the key to grow back. */
@Mod(value = Dwindle.MOD_ID, dist = Dist.CLIENT)
public final class DwindleClient {

    private static final KeyMapping GROW = new KeyMapping(WayBack.KEY, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.KEY_HOME, "key.categories.dwindle");

    public DwindleClient(final IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(GROW));
        TinyModels.register(modBus);
        Torches.register(NeoForge.EVENT_BUS);
        Flame.register(modBus);
        TinyLooks.register(modBus, NeoForge.EVENT_BUS);
        TinyHands.register(modBus, NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            final Minecraft game = Minecraft.getInstance();
            Specks.follow(game.level);
            boolean pressed = false;
            while (GROW.consumeClick()) pressed = true;
            // one of normal size presses it for nothing, and a server without Dwindle never made them small
            if (pressed && game.player != null && game.player.getScale() < 1 && game.getConnection() != null && game.getConnection().hasChannel(GrowMessage.TYPE)) {
                PacketDistributor.sendToServer(new GrowMessage());
            }
        });
        // first, since the others multiply what stands there
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ComputeFovModifierEvent.class, Eyes::widens);
    }
}
