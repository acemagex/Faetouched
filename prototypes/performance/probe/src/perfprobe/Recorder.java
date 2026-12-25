package perfprobe;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/** Hangs the recorder on the game's own events. */
public final class Recorder {
    private Recorder() {
    }

    public static final Logger LOG = LoggerFactory.getLogger("PERFPROBE");
    private static long layerStart;

    static void start(Path dir) throws Exception {
        Rec.open(dir);
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((GameShuttingDownEvent e) -> stop());
        if (Rec.LIGHT) return;
        Watch.start();
        bus.addListener(EventPriority.HIGHEST, (RenderFrameEvent.Pre e) -> {
            Rec.begin(Rec.RENDER);
            Rec.Gpu.mark(0);
        });
        bus.addListener(EventPriority.LOWEST, (RenderFrameEvent.Post e) -> Rec.end(Rec.RENDER));
        bus.addListener(EventPriority.HIGHEST, (RenderGuiEvent.Pre e) -> Rec.begin(Rec.HUD));
        bus.addListener(EventPriority.LOWEST, (RenderGuiEvent.Post e) -> Rec.end(Rec.HUD));
        bus.addListener(EventPriority.HIGHEST, (RenderGuiLayerEvent.Pre e) -> {
            if (!Rec.light) layerStart = System.nanoTime();
        });
        bus.addListener(EventPriority.LOWEST, (RenderGuiLayerEvent.Post e) -> {
            if (!Rec.light) Rec.sum("hud " + e.getName(), System.nanoTime() - layerStart);
        });
        bus.addListener(EventPriority.HIGHEST, (ScreenEvent.Render.Pre e) -> Rec.begin(Rec.SCREEN));
        bus.addListener(EventPriority.LOWEST, (ScreenEvent.Render.Post e) -> Rec.end(Rec.SCREEN));
        bus.addListener(EventPriority.LOWEST, Recorder::stage);
        bus.addListener((ChunkEvent.Load e) -> {
            if (!(e.getLevel() instanceof ServerLevel)) return;
            Rec.CHUNKS.increment();
            if (e.isNewChunk()) Rec.NEW_CHUNKS.increment();
        });
        bus.addListener((ClientTickEvent.Post e) -> context());
    }

    public static void stop() {
        Watch.stop = true;
        Rec.close();
    }

    private static void stage(RenderLevelStageEvent e) {
        var s = e.getStage();
        if (s == RenderLevelStageEvent.Stage.AFTER_SKY) Rec.stage(Rec.SKY);
        else if (s == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            Rec.stage(Rec.TERRAIN);
            Rec.Gpu.mark(2);
        } else if (s == RenderLevelStageEvent.Stage.AFTER_ENTITIES) Rec.stage(Rec.ENTITIES);
        else if (s == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            Rec.stage(Rec.BLOCK_ENTITIES);
            Rec.Gpu.mark(3);
        } else if (s == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) Rec.stage(Rec.TRANSLUCENT);
        else if (s == RenderLevelStageEvent.Stage.AFTER_PARTICLES) Rec.stage(Rec.PARTICLES);
        else if (s == RenderLevelStageEvent.Stage.AFTER_LEVEL) Rec.stage(Rec.WEATHER);
    }

    /** What the player is doing, for the meter: dimension, open screen, speed, flying or not. No place, no names. */
    private static int ticks;
    private static Vec3 last;

    private static void context() {
        if (++ticks % 20 != 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            last = null;
            Watch.context = "-," + screen(mc) + ",0,-";
            return;
        }
        Vec3 p = mc.player.position();
        double speed = last == null ? 0 : Math.min(999, p.distanceTo(last));
        last = p;
        Watch.context = mc.level.dimension().location() + "," + screen(mc) + "," + Math.round(speed * 10) / 10.0 + ","
                + (mc.player.isFallFlying() ? "gliding" : mc.player.getAbilities().flying ? "flying" : mc.player.isPassenger() ? "riding" : "walking");
    }

    private static String screen(Minecraft mc) {
        return mc.screen == null ? "-" : mc.screen.getClass().getSimpleName();
    }
}
