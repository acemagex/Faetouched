package failedjoin;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.DisconnectionDetails;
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
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A join that is made to fail, and an ordinary leave, each with the moment made certain in which the server settings are gone and
 * the game is still in the world. See README.md.
 */
@Mod(value = "failedjoin", dist = Dist.CLIENT)
public final class Driver {
    private static final Logger LOG = LoggerFactory.getLogger("FAILEDJOIN");
    private static final long STEP_LIMIT_NANOS = 420_000_000_000L;
    private static final long STRETCH_MS = 1000;
    private static final long HOLD_NANOS = 60_000_000_000L;
    private static final String WORLD = "failedjoin";
    /** What is played: "join", "leave" or both. */
    private static final String PARTS = System.getProperty("failedjoin.parts", "join,leave");

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private volatile boolean fail;
    private volatile boolean stretch;
    private volatile String onServer = "";
    /** Every mod's server settings are gone. NeoForge unloads them mod after mod, so one of them tells nothing about the next. */
    private volatile boolean gone;
    private String loaded = "";
    /** Ticks and pictures in a world whose server settings are gone, and what the mod's setting said then. */
    private int ticks;
    private int pictures;
    private final TreeMap<String, Integer> said = new TreeMap<>();
    private boolean busy;
    private boolean hidden;
    private long since;

    public Driver() {
        // where AStages' stopwatch threw as well
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (fail) throw new IllegalStateException("this join is made to fail");
        });
        // the game unloads them itself right after this event; in an ordinary leave it is done a second earlier, so that pictures are drawn without them
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerStoppedEvent.class, e -> {
            if (!stretch) return;
            ConfigTracker.INSTANCE.unloadConfigs(ModConfig.Type.SERVER);
            onServer = ask();
            gone = true;
            if (fail) return;
            try {
                Thread.sleep(STRETCH_MS);
            } catch (final InterruptedException x) {
                Thread.currentThread().interrupt();
            }
        });
        // The one tick between the lost connection and the page. In play it comes before the server has stopped, or after it if the
        // game was busy for so long, as it is when it enters a world of the whole pack: here it always waits.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Pre.class, e -> {
            final Minecraft mc = Minecraft.getInstance();
            if (!stretch || mc.level == null || mc.player == null || mc.player.connection.getConnection().isConnected()) return;
            final long begun = System.nanoTime();
            while (!gone && System.nanoTime() - begun < HOLD_NANOS) Thread.onSpinWait();
            if (!gone) return;
            if (ticks++ == 0) LOG.info("PROOF WINDOW the game ticks in a world without server settings, screen {}", mc.screen);
            said.merge(ask(), 1, Integer::sum);
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (stretch && Minecraft.getInstance().level != null && gone) pictures++;
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientTickEvent.Post.class, e -> tick());

        until(() -> Minecraft.getInstance().screen instanceof TitleScreen);
        ticks(20);
        make();
        leave(false);
        if (PARTS.contains("join")) failedJoin();
        if (PARTS.contains("leave")) {
            open();
            leave(true);
        }
        client(() -> {
            LOG.info("PROOF OVER");
            Minecraft.getInstance().stop();
        });
    }

    // ---- the scenes -------------------------------------------------------------------------------------------------

    private void make() {
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.createWorldOpenFlows().createFreshLevel(WORLD, new LevelSettings(WORLD, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        inTheWorld();
        client(() -> {
            loaded = ask();
            check("a player in survival is in the world, and the setting can be read", !Minecraft.getInstance().player.getAbilities().instabuild && answered(loaded), loaded);
        });
    }

    private void open() {
        client(() -> Minecraft.getInstance().createWorldOpenFlows().openWorld(WORLD, () -> { }));
        inTheWorld();
    }

    private void failedJoin() {
        client(() -> {
            begin();
            fail = true;
            Minecraft.getInstance().createWorldOpenFlows().openWorld(WORLD, () -> { });
        });
        until(() -> {
            repair();
            final Minecraft mc = Minecraft.getInstance();
            return mc.screen instanceof DisconnectedScreen && mc.level == null;
        });
        ticks(10);
        client(() -> {
            fail = false;
            final Minecraft mc = Minecraft.getInstance();
            final Field f = DisconnectedScreen.class.getDeclaredField("details");
            f.setAccessible(true);
            final String reason = ((DisconnectionDetails) f.get(mc.screen)).reason().getString();
            check("a failed join: the player sees the page", !reason.isBlank(), reason);
            shot("failed-join");
            check("a failed join: the game ticked in the world without server settings", ticks == 1, ticks + " ticks");
            check("a failed join: the setting answered", said.keySet().stream().allMatch(Driver::answered) && !said.isEmpty(), said + ", with the settings loaded " + loaded);
            end("a failed join");
            mc.setScreen(new TitleScreen());
        });
        ticks(20);
    }

    /** As "Save and Quit to Title" does it. */
    private void leave(final boolean stretched) {
        client(() -> {
            if (stretched) begin();
            final Minecraft mc = Minecraft.getInstance();
            mc.level.disconnect();
            mc.disconnect();
            mc.setScreen(new TitleScreen());
        });
        until(() -> Minecraft.getInstance().screen instanceof TitleScreen && Minecraft.getInstance().level == null);
        if (stretched) client(() -> end("an ordinary leave"));
        ticks(20);
    }

    private void begin() {
        ticks = 0;
        pictures = 0;
        said.clear();
        onServer = "";
        gone = false;
        stretch = true;
    }

    private void end(final String what) {
        stretch = false;
        check(what + ": pictures were drawn in the world without server settings", pictures > 0, pictures + " pictures");
        check(what + ": on the server's thread the error stayed", onServer.contains("before config is loaded"), onServer);
    }

    private static boolean answered(final String s) {
        return s.equals("true") || s.equals("false");
    }

    /** Effortless Building Expanded's setting that ended the game, asked as the mod asks. */
    private static String ask() {
        try {
            final Object replace = Class.forName("sophisticated.building.ServerConfig").getField("survivalReplace").get(null);
            final Object value = replace.getClass().getField("enabled").get(replace);
            final Method get = Class.forName("sophisticated.building.config.ConfigValue").getMethod("get");
            return String.valueOf(get.invoke(value));
        } catch (final java.lang.reflect.InvocationTargetException e) {
            return String.valueOf(e.getCause());
        } catch (final ReflectiveOperationException e) {
            return "NOT ASKED: " + e;
        }
    }

    // ---- steps ------------------------------------------------------------------------------------------------------

    private void inTheWorld() {
        until(() -> {
            repair();
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null;
        });
        ticks(60);
    }

    /** A world that no "create world" screen made: in the whole pack BCLib asks whether it should repair it. */
    private static void repair() {
        final Object screen = Minecraft.getInstance().screen;
        if (screen == null || !screen.getClass().getSimpleName().equals("ConfirmFixScreen")) return;
        try {
            final Method m = screen.getClass().getDeclaredMethod("resolve", boolean.class, boolean.class);
            m.setAccessible(true);
            m.invoke(screen, false, true);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (!hidden) {
            hidden = true;
            GLFW.glfwHideWindow(mc.getWindow().getWindow());
        }
        // opening and leaving a world tick the game from within a step
        if (busy || mc.getOverlay() != null || steps.isEmpty()) return;
        if (since == 0) since = System.nanoTime();
        busy = true;
        try {
            if (steps.peek().getAsBoolean()) {
                steps.poll();
                since = 0;
            } else if (System.nanoTime() - since > STEP_LIMIT_NANOS) {
                throw new IllegalStateException("a step was not done in time, screen " + mc.screen);
            }
        } catch (final RuntimeException | LinkageError e) {
            // the crash that is looked for must reach the game
            if (stretch && ticks > 0) throw e;
            LOG.error("STEP FAILED", e);
            steps.clear();
            mc.stop();
        } finally {
            busy = false;
        }
    }

    private interface Step {
        void run() throws Exception;
    }

    private void client(final Step r) {
        steps.add(() -> {
            try {
                r.run();
            } catch (final RuntimeException e) {
                throw e;
            } catch (final Exception e) {
                throw new IllegalStateException(e);
            }
            return true;
        });
    }

    private void until(final BooleanSupplier done) {
        steps.add(done);
    }

    private void ticks(final int n) {
        final int[] left = {n};
        steps.add(() -> left[0]-- <= 0);
    }

    private static void check(final String what, final boolean ok, final Object detail) {
        final JsonObject o = new JsonObject();
        o.addProperty("check", what);
        o.addProperty("ok", ok);
        o.addProperty("detail", String.valueOf(detail));
        LOG.info("PROOF {}", o);
    }

    private static void shot(final String name) throws Exception {
        Files.createDirectories(Path.of("shots"));
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            img.writeToFile(Path.of("shots", name + ".png"));
        }
    }
}
