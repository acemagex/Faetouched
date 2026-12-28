package tinydoor;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Deque;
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
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays the scene's steps from the client's tick, with the window hidden, and writes one JSON line for each result into
 * results.jsonl. A step that fails ends the run. For a test copy of the game only.
 */
@Mod(value = "tinydoor", dist = Dist.CLIENT)
public final class Driver {

    static final Logger LOG = LoggerFactory.getLogger("TINYDOOR");
    private static final int STEP_LIMIT = 20 * 120;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    private int waited;

    public Driver() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        world();
        new Scene(this).script();
        client(() -> {
            final JsonObject o = new JsonObject();
            o.addProperty("part", "over");
            say(o);
            Minecraft.getInstance().stop();
        });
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
            mc.createWorldOpenFlows().createFreshLevel("tiny_door", new LevelSettings("tiny_door", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        until(() -> {
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null && server() != null && !server().getPlayerList().getPlayers().isEmpty();
        });
        for (final String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 5000", "weather clear"}) command(c);
        client(() -> Minecraft.getInstance().options.hideGui = true);
        ticks(40);
    }

    /** By name, as Iris is not on every reader's class path. */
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

    /**
     * Keeps a picture, and gives the share of it that is magenta, 0 to 1. Only what lies behind the wall and under the
     * floor is magenta, so any of it means that the camera saw through a block.
     */
    static double shot(final String name) {
        final Path to = Path.of("shots", name + ".png");
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            Files.createDirectories(to.getParent());
            img.writeToFile(to);
            int through = 0, n = 0;
            for (int x = 0; x < img.getWidth(); x += 2) {
                for (int y = 0; y < img.getHeight(); y += 2) {
                    final int abgr = img.getPixelRGBA(x, y), r = abgr & 0xFF, g = abgr >> 8 & 0xFF, b = abgr >> 16 & 0xFF;
                    if (Math.min(r, b) > 50 && Math.min(r, b) > g * 1.6) through++;
                    n++;
                }
            }
            return (double) through / n;
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static double round(final double v) {
        return Math.round(v * 1e5) / 1e5;
    }

    static synchronized void say(final JsonObject o) {
        try {
            Files.writeString(Path.of("results.jsonl"), o + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
