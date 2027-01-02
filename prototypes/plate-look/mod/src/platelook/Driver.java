package platelook;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Plays the scene's steps from the client's tick, with the window hidden. A step that fails is a failed check, and the scene goes on until too many have. For a test copy of the game only. */
@Mod(value = "platelook", dist = Dist.CLIENT)
public final class Driver {

    private static final Logger LOG = LoggerFactory.getLogger("PLATELOOK");
    private static final int STEP_LIMIT = 20 * 60;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    private int waited;
    private int failed;

    public Driver(final IEventBus modBus) {
        // the pack's items of both scenes, which its startup scripts register there
        modBus.addListener(RegisterEvent.class, e -> {
            for (final String id : new String[] {"armour_knee_flat", "armour_knee", "pattern_pickaxe_head", "pattern_axe_head", "haft_pickaxe_head", "haft_axe_head"}) {
                e.register(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("faetouched", id), () -> new Item(new Item.Properties()));
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> frame());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        world();
        switch (System.getProperty("platelook.scene", "plate")) {
            case "patterns" -> new Patterns(this).script();
            case "board" -> new Boards(this).script();
            default -> new Scene(this).script();
        }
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
            mc.createWorldOpenFlows().createFreshLevel("plate", new LevelSettings("plate", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        until(() -> {
            final Minecraft mc = Minecraft.getInstance();
            return mc.level != null && mc.player != null && mc.screen == null && server() != null && !server().getPlayerList().getPlayers().isEmpty();
        });
        for (final String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 5000", "weather clear"}) command(c);
        client(Driver::grabbed);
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

    // ---- the player's hands: the game's own handlers, as GLFW calls them ------------------------------------------------

    /** The hidden window never has the mouse, and without it a click only asks for it. */
    private static void grabbed() {
        try {
            final Field f = MouseHandler.class.getDeclaredField("mouseGrabbed");
            f.setAccessible(true);
            f.setBoolean(Minecraft.getInstance().mouseHandler, true);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void mouse(final String name, final Class<?>[] types, final Object... with) {
        try {
            final Method m = MouseHandler.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            m.invoke(Minecraft.getInstance().mouseHandler, with);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void button(final int button, final boolean down) {
        mouse("onPress", new Class<?>[] {long.class, int.class, int.class, int.class}, Minecraft.getInstance().getWindow().getWindow(), button, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    /** The mouse moved so many pixels. */
    static void move(final double x, final double y) {
        try {
            for (final Object[] to : new Object[][] {{"xpos", x}, {"ypos", y}}) {
                final Field f = MouseHandler.class.getDeclaredField((String) to[0]);
                f.setAccessible(true);
                to[1] = f.getDouble(Minecraft.getInstance().mouseHandler) + (double) to[1];
                if (to[0].equals("ypos")) mouse("onMove", new Class<?>[] {long.class, double.class, double.class}, Minecraft.getInstance().getWindow().getWindow(), xWanted, to[1]);
                else xWanted = (double) to[1];
            }
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double xWanted;

    static void wheel(final double by) {
        mouse("onScroll", new Class<?>[] {long.class, double.class, double.class}, Minecraft.getInstance().getWindow().getWindow(), 0.0, by);
    }

    /** Held for a moment, so that it repeats: the game counts every repeat as a click, and an even number of them would undo a switch. */
    void key(final int key) {
        for (final int action : new int[] {GLFW.GLFW_PRESS, GLFW.GLFW_REPEAT, GLFW.GLFW_REPEAT, GLFW.GLFW_REPEAT, GLFW.GLFW_RELEASE}) {
            client(() -> Minecraft.getInstance().keyboardHandler.keyPress(Minecraft.getInstance().getWindow().getWindow(), key, 0, action, 0));
            ticks(1);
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
