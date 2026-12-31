package lobbydoor;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class LobbyDoorClient {
    private LobbyDoorClient() {}

    static void listen(IEventBus bus) {
        bus.addListener((RegisterShadersEvent e) -> {
            try { e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("lobbydoor", "door"), DefaultVertexFormat.POSITION), s -> Door.shader = s); } catch (IOException x) { throw new IllegalStateException(x); }
        });
        // the save's own player stands still on the client too, or gravity and water would move them away from where the server has them
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Pre e) -> { if (e.getEntity() instanceof LocalPlayer && Sessions.inBack()) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> SaveOpener.tick());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RenderFrameEvent.Pre e) -> Door.beforeFrame(e.getPartialTick()));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> Door.drawInLobby(e));
        if (System.getProperty("lobbydoor.scene") == null) return;
        Scene scene = new Scene(System.getProperty("lobbydoor.scene"));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, scene::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, scene::frame);
    }
}
