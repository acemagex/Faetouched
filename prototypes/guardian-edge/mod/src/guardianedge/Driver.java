package guardianedge;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.world.GuardNet;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Stands at the edge of a guarded land of 48 blocks, looks at it, counts and times it, with the window hidden. A step that fails ends the run. */
@Mod(value = "guardianedge", dist = Dist.CLIENT)
public final class Driver {
    private static final Logger LOG = LoggerFactory.getLogger("GUARDIANEDGE");
    private static final int STEP_LIMIT = 1200;
    private static final int GROUND = -60;
    private static final double RADIUS = 48;

    private final Deque<BooleanSupplier> steps = new ArrayDeque<>();
    private boolean hidden;
    private int waited;
    private long[] frames;
    private int frameCount;
    private long lastFrame;
    private long tickBegan;
    private long tickNanos;
    private int tickCount;

    public Driver() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Pre.class, e -> tickBegan = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientTickEvent.Post.class, e -> {
            if (frames != null) {
                tickNanos += System.nanoTime() - tickBegan;
                tickCount++;
            }
            tick();
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> {
            final long now = System.nanoTime();
            if (frames != null && lastFrame != 0 && frameCount < frames.length) frames[frameCount++] = now - lastFrame;
            lastFrame = now;
        });
        world();
        lock();
        for (final boolean shaders : new boolean[] {false, true}) {
            client(() -> shaders(shaders));
            ticks(shaders ? 100 : 20);
            look("day", 6000, shaders);
            look("night", 18000, shaders);
            for (final boolean on : new boolean[] {false, true, true, false, false, true, true, false}) cost(on, shaders);
        }
        freed();
        client(() -> {
            LOG.info("PROOF OVER");
            Minecraft.getInstance().stop();
        });
    }

    // ---- the scene --------------------------------------------------------------------------------------------------

    /** Flat ground, a wall that the sphere goes through, and a pig that guards 48 blocks round x 0. */
    private void world() {
        ticks(20);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            mc.createWorldOpenFlows().createFreshLevel("edge", new LevelSettings("edge", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        });
        until(() -> Minecraft.getInstance().level != null && Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null);
        for (final String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 6000", "weather clear",
            "tp @s 2.5 -60 0.5 -90 0", "fill 44 -60 8 52 -48 16 minecraft:stone", "summon minecraft:pig 0.5 -60 0.5 {NoAI:0b}"}) command(c);
        ticks(100);
        command("instinct guard set @n[type=minecraft:pig]");
        until(() -> lands().size() == 1 && lands().values().iterator().next().land() != null);
        ticks(90); // its land is read, a chunk in a tick
        client(() -> {
            final Area a = lands().values().iterator().next();
            check("the client has the area: 48 blocks, with a floor 15 down", a.radius() == RADIUS && a.under() == 15 && a.holds(40, GROUND, 0) && a.holds(0, GROUND - 14, 0) && !a.holds(0, GROUND - 16.5, 0));
            check("far inside it sees no motes", motes() == 0);
        });
    }

    /** From outside in, with the words on the screen; and a block that it may not break. */
    private void lock() {
        command("tp @s 56.5 -60 0.5 90 10");
        ticks(40);
        command("tp @s 44.5 -60 0.5 90 30");
        ticks(20);
        client(() -> shot("1-coming-in"));
        ticks(80);
        final BlockPos under = new BlockPos(42, GROUND - 1, 0);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            check("there is a block to break", !mc.level.getBlockState(under).isAir());
            mc.gameMode.startDestroyBlock(under, Direction.UP);
        });
        ticks(4);
        client(() -> shot("2-refused"));
        ticks(10);
        client(() -> {
            final Minecraft mc = Minecraft.getInstance();
            check("the block is there still, on the screen and on the server", !mc.level.getBlockState(under).isAir() && !mc.getSingleplayerServer().overworld().getBlockState(under).isAir());
            mc.options.hideGui = true;
        });
    }

    /** The edge from within, along it and from outside: pictures with it and, as a control, without. */
    private void look(final String when, final int time, final boolean shaders) {
        final String as = when + (shaders ? "-shaders" : "");
        command("time set " + time);
        final String[][] views = {{"within", "tp @s 42.5 -60 0.5 -90 -5"}, {"along", "tp @s 47.5 -60 -10.5 0 -5"}, {"outside", "tp @s 56.5 -60 0.5 90 -5"}};
        for (final String[] v : views) {
            command(v[1]);
            ticks(90);
            client(() -> {
                places(as + " " + v[0]);
                shot("3-" + v[0] + "-" + as);
            });
        }
        client(() -> hold(false));
        ticks(80);
        client(() -> {
            check(as + ": the control has no motes", motes() == 0);
            shot("4-outside-" + as + "-none");
            hold(true);
        });
    }

    /** Every mote there is lies on the sphere, near the eye, in the open and above the floor. */
    private void places(final String where) throws Exception {
        final Minecraft mc = Minecraft.getInstance();
        final Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        final Vec3 home = new Vec3(0.5, GROUND, 0.5);
        int n = 0;
        double worst = 0;
        double far = 0;
        int shut = 0;
        for (final Object run : (List<?>) get(layered(), "runs")) {
            final Method now = run.getClass().getDeclaredMethod("now");
            now.setAccessible(true);
            final Object place = now.invoke(run);
            final Method at = place.getClass().getDeclaredMethod("at");
            at.setAccessible(true);
            final Vec3 p = (Vec3) at.invoke(place);
            n++;
            worst = Math.max(worst, Math.abs(p.distanceTo(home) - RADIUS));
            far = Math.max(far, p.distanceTo(eye));
            if (!mc.level.getBlockState(BlockPos.containing(p)).getCollisionShape(mc.level, BlockPos.containing(p)).isEmpty()) shut++;
        }
        final JsonObject o = new JsonObject();
        o.addProperty("view", where);
        o.addProperty("motes", n);
        o.addProperty("off the sphere, at most", worst);
        o.addProperty("from the eye, at most", far);
        o.addProperty("in a block", shut);
        o.addProperty("its own words", String.valueOf(get(GuardNet.client, "last")));
        say(o);
        // At most some 200 by suite/instinct/docs/guardians.md; 76 to 192 were counted at today's rate (2026-12-30).
        check(where + ": some motes, few, on the sphere, near by and in the open", n > 5 && n < 250 && worst < 0.5 && far < 25 && shut == 0);
    }

    /** What it takes, beside the edge and looking along it, in turns with none of it. */
    private void cost(final boolean on, final boolean shaders) {
        client(() -> hold(on));
        command("tp @s 47.5 -60 -10.5 0 -5");
        ticks(80);
        client(() -> {
            final Object meter = get(layered(), "all");
            set(meter, "tickNanos", 0L);
            set(meter, "drawNanos", 0L);
            frameCount = 0;
            tickNanos = 0;
            tickCount = 0;
            frames = new long[200_000];
        });
        ticks(100);
        client(() -> {
            final long[] f = Arrays.copyOf(frames, frameCount);
            frames = null;
            Arrays.sort(f);
            final Object meter = get(layered(), "all");
            final JsonObject o = new JsonObject();
            o.addProperty("cost", on ? "the edge" : "nothing");
            o.addProperty("shaders", shaders);
            o.addProperty("motes", motes());
            o.addProperty("frames", f.length);
            o.addProperty("ms a frame, mean", Arrays.stream(f).average().orElse(0) / 1e6);
            o.addProperty("ms a frame, middle", f[f.length / 2] / 1e6);
            o.addProperty("ms a client tick", tickNanos / 1e6 / tickCount);
            o.addProperty("ms a frame that Heddle draws them in", (long) get(meter, "drawNanos") / 1e6 / f.length);
            o.addProperty("ms a tick that Heddle moves them in", (long) get(meter, "tickNanos") / 1e6 / tickCount);
            o.addProperty("choosing the places", String.valueOf(get(GuardNet.client, "last")));
            say(o);
        });
        client(() -> hold(true));
    }

    private void freed() {
        command("kill @e[type=minecraft:pig]");
        ticks(80);
        client(() -> {
            Minecraft.getInstance().options.hideGui = false;
            check("the land is free, and its edge is gone", lands().isEmpty() && motes() == 0);
        });
    }

    // ---- what is looked into ----------------------------------------------------------------------------------------

    private final Map<Object, Area> kept = new HashMap<>();

    @SuppressWarnings("unchecked")
    private static Map<Object, Area> lands() {
        try {
            return (Map<Object, Area>) get(GuardNet.client, "lands");
        } catch (final Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Takes the land away from the client, or gives it back: the control. */
    private void hold(final boolean on) {
        if (on) {
            lands().putAll(kept);
            kept.clear();
        } else {
            kept.putAll(lands());
            lands().clear();
        }
    }

    private static Object layered() throws Exception {
        return get(HeddleClientApi.effects(), "layered");
    }

    private static int motes() throws Exception {
        final Method live = layered().getClass().getDeclaredMethod("live");
        live.setAccessible(true);
        return (int) live.invoke(layered());
    }

    private static Object get(final Object of, final String field) throws Exception {
        final Field f = of.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(of);
    }

    private static void set(final Object of, final String field, final Object to) throws Exception {
        final Field f = of.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(of, to);
    }

    private static void shaders(final boolean on) throws Exception {
        final Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
        final Object iris = api.getMethod("getInstance").invoke(null);
        Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(api.getMethod("getConfig").invoke(iris), on);
        if ((boolean) api.getMethod("isShaderPackInUse").invoke(iris) != on) throw new IllegalStateException("the shader pack is not " + (on ? "on" : "off"));
    }

    private static void shot(final String name) throws Exception {
        Files.createDirectories(Path.of("shots"));
        try (NativeImage img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            img.writeToFile(Path.of("shots", name + ".png"));
        }
    }

    private static void say(final JsonObject o) {
        LOG.info("PROOF {}", o);
    }

    private static void check(final String what, final boolean ok) {
        final JsonObject o = new JsonObject();
        o.addProperty("check", what);
        o.addProperty("ok", ok);
        say(o);
    }

    // ---- steps ------------------------------------------------------------------------------------------------------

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

    private interface Step {
        void run() throws Exception;
    }

    private void client(final Step r) {
        steps.add(() -> {
            try {
                r.run();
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

    private void command(final String text) {
        client(() -> Minecraft.getInstance().player.connection.sendCommand(text));
    }
}
