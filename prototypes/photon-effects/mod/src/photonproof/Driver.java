package photonproof;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Plays the proof's steps from the client's tick, with the window hidden. A step that fails ends the run. */
@Mod(value = "photonproof", dist = Dist.CLIENT)
public final class Driver {

    static final Logger LOG = LoggerFactory.getLogger("PHOTONPROOF");
    private static final int STEP_LIMIT = 2400;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    private int waited;
    /** Frame times in nanoseconds while a cost is being measured; null otherwise. */
    long[] frames;
    int frameCount;
    private long lastFrame, tickBegan;
    /** What the client's ticks took while a cost was being measured. */
    long tickNanos;
    int tickCount;

    public Driver() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Pre.class, e -> tickBegan = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Post.class, e -> {
            if (frames == null) return;
            tickNanos += System.nanoTime() - tickBegan;
            tickCount++;
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> frame());
        world();
        final java.util.List<String> scenes = java.util.List.of(System.getProperty("photonproof.scenes", "gobo,player").split(","));
        if (scenes.contains("gobo")) GoboScene.add(this);
        if (scenes.contains("cost")) CostScene.add(this);
        if (scenes.contains("player")) PlayerScene.add(this);
        if (scenes.contains("machine")) MachineScene.add(this);
        if (scenes.contains("orb")) OrbScene.add(this);
        if (scenes.contains("orb-cost")) OrbScene.addCost(this);
        client(() -> {
            LOG.info("PROOF OVER");
            Minecraft.getInstance().stop();
        });
    }

    private void frame() {
        final long now = System.nanoTime();
        if (frames != null && lastFrame != 0 && frameCount < frames.length) frames[frameCount++] = now - lastFrame;
        lastFrame = now;
    }

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (!hidden) {
            hidden = true;
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
        }
        if (mc.getOverlay() != null || steps.isEmpty()) return;
        boolean done = false;
        try {
            done = steps.peek().getAsBoolean();
            if (!done && ++waited > STEP_LIMIT) throw new IllegalStateException("not done after " + STEP_LIMIT + " ticks, screen " + mc.screen);
        } catch (final Throwable t) {
            LOG.error("STEP FAILED", t);
            steps.clear();
            mc.stop();
            return;
        }
        if (done) {
            steps.poll();
            waited = 0;
        }
    }

    // ---- steps ------------------------------------------------------------------------------------------------------

    void client(final Step r) {
        steps.add(() -> {
            try {
                r.run();
            } catch (final Exception e) {
                throw new IllegalStateException(e);
            }
            return true;
        });
    }

    interface Step {
        void run() throws Exception;
    }

    void until(final BooleanSupplier done) {
        steps.add(done);
    }

    void ticks(final int n) {
        final int[] left = {n};
        steps.add(() -> left[0]-- <= 0);
    }

    void command(final String text) {
        client(() -> Minecraft.getInstance().player.connection.sendCommand(text));
    }

    private void world() {
        ticks(20);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.createWorldOpenFlows().createFreshLevel("proof", new LevelSettings("proof", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        until(() -> Minecraft.getInstance().level != null && Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null);
        for (final String c : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 18000", "weather clear",
                "fill -12 -61 8 12 -50 8 minecraft:black_concrete", "tp @s 0.5 -60 0.5 0 0"}) command(c);
        client(() -> Minecraft.getInstance().options.hideGui = true);
        ticks(60);
    }

    static void shaders(final boolean on) throws Exception {
        final Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
        final Object iris = api.getMethod("getInstance").invoke(null);
        Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(api.getMethod("getConfig").invoke(iris), on);
        if ((boolean) api.getMethod("isShaderPackInUse").invoke(iris) != on) throw new IllegalStateException("the shader pack is not " + (on ? "on" : "off"));
    }

    // ---- what is seen and written -----------------------------------------------------------------------------------

    /** Keeps a picture, and gives the mean colour of its middle, 0 to 255 a part. */
    static double[] shot(final String name) throws Exception {
        Files.createDirectories(Path.of("shots"));
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            img.writeToFile(Path.of("shots", name + ".png"));
            final int w = img.getWidth(), h = img.getHeight();
            final double[] sum = new double[3];
            int n = 0;
            for (int x = w * 3 / 10; x < w * 7 / 10; x += 2) {
                for (int y = h / 4; y < h * 3 / 4; y += 2) {
                    final int abgr = img.getPixelRGBA(x, y);
                    for (int i = 0; i < 3; i++) sum[i] += abgr >> 8 * i & 0xFF;
                    n++;
                }
            }
            for (int i = 0; i < 3; i++) sum[i] /= n;
            return sum;
        }
    }

    static JsonArray rounded(final double... v) {
        final JsonArray a = new JsonArray();
        for (final double d : v) a.add(Math.round(d * 100) / 100.0);
        return a;
    }

    static void say(final JsonObject o) {
        LOG.info("PROOF {}", o);
    }

    static void check(final String what, final boolean ok) {
        final JsonObject o = new JsonObject();
        o.addProperty("check", what);
        o.addProperty("ok", ok);
        say(o);
    }
}
