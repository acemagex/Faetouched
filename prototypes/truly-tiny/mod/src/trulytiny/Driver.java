package trulytiny;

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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
@Mod(value = "trulytiny", dist = Dist.CLIENT)
public final class Driver {

    static final Logger LOG = LoggerFactory.getLogger("TRULYTINY");
    private static final String WORLD = "truly_tiny";
    private static final int STEP_LIMIT = 20 * 120;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    /** The section that is played, and whether one before it broke off since anybody asked. */
    private String section = "";
    private volatile boolean broke;
    private int waited;

    public Driver() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        world();
        // listed once the world is open: while the mods load no item of theirs can be asked for yet
        section("the scene is listed");
        client(() -> {
            new Scene(this).script();
            client(() -> {
                say(part("over"));
                Minecraft.getInstance().stop();
            });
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
            LOG.error("STEP FAILED {}", section, t);
            while (!steps.isEmpty() && !(steps.peek() instanceof Section)) steps.poll();
            if (steps.isEmpty()) mc.stop();
            final JsonObject o = part("stopped");
            o.addProperty("what", section);
            o.addProperty("why", String.valueOf(t.getMessage()));
            say(o);
            broke = true;
            waited = 0;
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

    private record Section(Runnable begins) implements BooleanSupplier {
        @Override
        public boolean getAsBoolean() {
            begins.run();
            return true;
        }
    }

    /** From here to the next one the steps belong together: when one of them fails, the rest are left out and the next section begins. */
    void section(final String name) {
        steps.add(new Section(() -> section = name));
    }

    /** Whether a section broke off since this was last asked. */
    boolean broke() {
        final boolean was = broke;
        broke = false;
        return was;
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
        server(() -> say(text));
    }

    /** On the server's thread. What the game answers goes to the log: a command that is refused throws nothing. */
    static void say(final String text) {
        final CommandSource log = new CommandSource() {
            @Override
            public void sendSystemMessage(final Component answer) {
                LOG.info("/{}: {}", text, answer.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        server().getCommands().performPrefixedCommand(player().createCommandSourceStack().withSource(log).withPermission(4), text);
    }

    static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    static ServerPlayer player() {
        return server().getPlayerList().getPlayers().getFirst();
    }

    // ---- the world --------------------------------------------------------------------------------------------------

    private void world() {
        ticks(20);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.createWorldOpenFlows().createFreshLevel(WORLD, new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        inTheWorld();
        for (final String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 5000", "weather clear"}) command(c);
        client(() -> Minecraft.getInstance().options.hideGui = true);
        ticks(40);
    }

    private void inTheWorld() {
        until(() -> {
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null && server() != null && !server().getPlayerList().getPlayers().isEmpty();
        });
    }

    /** Leaves the world as the pause screen does, and opens it again. Both from outside the tick, as a click would. */
    void leaveAndJoin() {
        client(() -> Minecraft.getInstance().tell(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.level.disconnect();
            mc.disconnect();
            mc.setScreen(new TitleScreen());
        }));
        until(() -> Minecraft.getInstance().level == null && server() == null && Minecraft.getInstance().screen instanceof TitleScreen);
        ticks(20);
        client(() -> Minecraft.getInstance().tell(() -> Minecraft.getInstance().createWorldOpenFlows().openWorld(WORLD, () -> LOG.error("the world was not opened"))));
        until(() -> {
            // "experimental settings", should a mod have made the world so: go on without a backup, as the second button does
            if (Minecraft.getInstance().screen instanceof BackupConfirmScreen s && s.children().get(1) instanceof Button b) b.onPress();
            return Minecraft.getInstance().level != null;
        });
        inTheWorld();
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
     * Keeps a picture, and gives the share of it that is magenta, 0 to 1. Only what lies behind the wall, under the
     * floor and above the ceiling is magenta, so any of it means that the camera saw through a block.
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
                    if (Math.min(r, b) > 50 && Math.min(r, b) > g * 2.2) through++; // at 1.6 a shader made the skin's purple eyes count
                    n++;
                }
            }
            return round((double) through / n);
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static double round(final double v) {
        return Math.round(v * 1e5) / 1e5;
    }

    static JsonObject part(final String name) {
        final JsonObject o = new JsonObject();
        o.addProperty("part", name);
        return o;
    }

    static synchronized void say(final JsonObject o) {
        try {
            Files.writeString(Path.of("results.jsonl"), o + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
