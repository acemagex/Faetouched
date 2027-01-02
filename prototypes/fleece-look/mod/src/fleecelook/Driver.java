package fleecelook;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Plays the scene's steps from the client's tick, with the window hidden. A step that fails is a failed check, and the scene goes on until too many have. For a test copy of the game only. */
@Mod(value = "fleecelook", dist = Dist.CLIENT)
public final class Driver {

    private static final Logger LOG = LoggerFactory.getLogger("FLEECELOOK");
    private static final int STEP_LIMIT = 20 * 60;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    private int waited;
    private int failed;

    public Driver() {
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> frame());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        world();
        new Scene(this).script();
        client(() -> {
            LOG.info("PROOF OVER");
            Minecraft.getInstance().stop();
        });
    }

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (!hidden) {
            hidden = true;
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
        }
        // a hidden window has no focus, and the game turns nobody's look in one that has none
        mc.setWindowActive(true);
        if (mc.getOverlay() != null || steps.isEmpty()) return;
        boolean done = false;
        try {
            done = steps.peek().getAsBoolean();
            if (!done && ++waited > STEP_LIMIT) throw new IllegalStateException("not done after " + STEP_LIMIT + " ticks, screen " + mc.screen);
        } catch (final Throwable t) {
            LOG.error("STEP FAILED", t);
            check("a step went through, but for " + t, false);
            if (++failed > 8 || mc.level == null) {
                steps.clear();
                mc.stop();
                return;
            }
            done = true;
        }
        if (done) {
            steps.poll();
            waited = 0;
        }
    }

    // ---- steps ------------------------------------------------------------------------------------------------------

    void client(final Runnable r) {
        steps.add(() -> {
            r.run();
            return true;
        });
    }

    void until(final BooleanSupplier done) {
        steps.add(done);
    }

    void ticks(final int n) {
        final int[] left = {n};
        steps.add(() -> left[0]-- <= 0);
    }

    /** On the server's thread; the next step begins when it is done. */
    void server(final Runnable r) {
        final CompletableFuture<?>[] f = new CompletableFuture<?>[1];
        steps.add(() -> {
            if (f[0] == null) f[0] = server().submit(r);
            if (!f[0].isDone()) return false;
            f[0].join();
            return true;
        });
    }

    void command(final String text) {
        server(() -> server().getCommands().performPrefixedCommand(player().createCommandSourceStack().withPermission(4), text));
    }

    static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    static ServerPlayer player() {
        return server().getPlayerList().getPlayers().getFirst();
    }

    private void world() {
        ticks(20);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.createWorldOpenFlows().createFreshLevel("fleece", new LevelSettings("fleece", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        until(() -> {
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null && server() != null && !server().getPlayerList().getPlayers().isEmpty();
        });
        for (final String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 5000", "weather clear"}) command(c);
        ticks(40);
    }

    /** By name, as Iris is not on the compiler's path. */
    static void shaders(final boolean on) {
        try {
            final Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            final Object iris = api.getMethod("getInstance").invoke(null), config = api.getMethod("getConfig").invoke(iris);
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            if ((boolean) api.getMethod("isShaderPackInUse").invoke(iris) != on) throw new IllegalStateException("the shader pack is not " + (on ? "on" : "off"));
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- what is seen and written -----------------------------------------------------------------------------------

    static void shot(final String name) {
        final Path to = Path.of("shots", name + ".png");
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            Files.createDirectories(to.getParent());
            img.writeToFile(to);
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The picture as it is now, one number for each of its points. */
    static int[] pixels() {
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            return img.getPixelsRGBA();
        }
    }

    /** How much of a picture differs from another by more than a shade, in percent. */
    static double differs(final int[] a, final int[] b) {
        int n = 0;
        for (int i = 0; i < a.length; i++) {
            for (int shift = 0; shift < 24; shift += 8) {
                if (Math.abs((a[i] >> shift & 255) - (b[i] >> shift & 255)) > 3) {
                    n++;
                    break;
                }
            }
        }
        return 100.0 * n / a.length;
    }

    /**
     * How much light and dark a picture has in it where two others differ: the spread of its brightness there, as a share
     * of the mean.
     */
    static double uneven(final int[] of, final int[] a, final int[] b) {
        double sum = 0, squares = 0;
        int n = 0;
        for (int i = 0; i < of.length; i++) {
            if (Math.abs(light(a[i]) - light(b[i])) < 3) continue;
            final double v = light(of[i]);
            sum += v;
            squares += v * v;
            n++;
        }
        final double mean = sum / n;
        return Math.sqrt(squares / n - mean * mean) / mean;
    }

    /** How far two pictures are apart where they differ at all: the mean change of brightness there, and how much of the picture that is. */
    static String apart(final int[] a, final int[] b) {
        long sum = 0;
        int n = 0;
        for (int i = 0; i < a.length; i++) {
            final int by = Math.abs(light(a[i]) - light(b[i]));
            sum += by;
            if (by > 0) n++;
        }
        return n == 0 ? "no difference" : String.format(Locale.ROOT, "%.1f of 255 on %.2f%% of the picture", (double) sum / n, 100.0 * n / a.length);
    }

    private static int light(final int abgr) {
        return ((abgr & 255) * 54 + (abgr >> 8 & 255) * 183 + (abgr >> 16 & 255) * 19) >> 8;
    }

    // ---- frames -----------------------------------------------------------------------------------------------------

    private long last;
    private final List<Double> frames = new ArrayList<>();

    private void frame() {
        final long now = System.nanoTime();
        if (last != 0) frames.add((now - last) / 1e6);
        last = now;
    }

    void watchFrames() {
        frames.clear();
    }

    int frames() {
        return frames.size();
    }

    double medianFrame() {
        return frames.stream().sorted().skip(frames.size() / 2).findFirst().orElseThrow();
    }

    static void note(final String what, final String is) {
        final JsonObject o = new JsonObject();
        o.addProperty(what, is);
        LOG.info("PROOF {}", o);
    }

    static void check(final String what, final boolean ok) {
        final JsonObject o = new JsonObject();
        o.addProperty("check", what);
        o.addProperty("ok", ok);
        LOG.info("PROOF {}", o);
    }
}
