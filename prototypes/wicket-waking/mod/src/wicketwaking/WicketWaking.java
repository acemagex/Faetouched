package wicketwaking;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.core.registries.Registries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.opengl.GL33C;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Opens Wicket's waking screen and its menu with a progress of its own, takes pictures and measures. See README.md. */
@Mod(value = "wicketwaking", dist = Dist.CLIENT)
public final class WicketWaking {
    private static final Logger LOG = LoggerFactory.getLogger("WICKETWAKING");
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Gson GSON = new Gson();
    private static final Path OUT = Path.of("wicketwaking");
    private static final Component LINE = Component.literal("Every block and item gets its name");

    private record Step(int section, String name, BooleanSupplier run) {}

    private final List<Step> steps = new ArrayList<>();
    private int section, at, waited, skips;
    private double says;
    private Screen waking;
    /** What the picture showed, frame by frame, while a scene listens. */
    private List<double[]> seen;

    public WicketWaking() {
        pictures(1280, 720, 0);
        pictures(640, 480, 2);
        steady();
        cost();
        room();
        // with a world saved: without one the game goes straight to making one
        rows();
        section++;
        act("quit", () -> { line("end"); MC.stop(); });
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> { if (seen != null && waking != null) seen.add(new double[] {System.nanoTime() / 1e9, says, shown()}); });
    }

    // ---------------------------------------------------------------- the sections

    private void pictures(final int wide, final int high, final int scale) {
        final String size = wide + "x" + high;
        begin("pictures " + size);
        act("the window", () -> { MC.options.guiScale().set(scale); MC.getWindow().setWindowed(wide, high); });
        ticks(20);
        act("its size", () -> { MC.resizeDisplay(); fact("the window is " + size, MC.getWindow().getWidth() == wide && MC.getWindow().getHeight() == high, "letters " + MC.getWindow().getGuiScale() + ", " + MC.getWindow().getGuiScaledWidth() + "x" + MC.getWindow().getGuiScaledHeight()); });
        for (final int percent : new int[] {0, 30, 70, 100}) {
            act("wake " + percent, () -> { says = percent / 100.0; MC.setScreen(waking()); });
            // at 0 it creeps on by itself: the picture comes early
            ticks(percent == 0 ? 6 : 100);
            act("look " + percent, () -> {
                fact(size + ", told " + percent + " %: the screen stands", MC.screen == waking, "shows " + Math.round(1000 * shown()) / 10.0 + " %");
                untouched(size + " waking");
                shot("waking-" + size + "-" + String.format("%03d", percent));
            });
        }
        act("the menu without a room", () -> MC.setScreen(menu()));
        ticks(20);
        act("choose a row", () -> { key(258); key(258); });
        ticks(20);
        act("look at it", () -> { untouched(size + " menu"); fits(size + " menu"); shot("menu-outside-" + size); });
    }

    /** Ten seconds without news, and news that goes back: the picture goes on and never back. */
    private void steady() {
        begin("steady");
        act("the window", () -> { MC.options.guiScale().set(0); MC.getWindow().setWindowed(1280, 720); });
        ticks(20);
        act("half", () -> { says = 0.5; MC.setScreen(waking()); });
        ticks(100);
        final NativeImage[] first = {null};
        act("a picture", () -> first[0] = Screenshot.takeScreenshot(MC.getMainRenderTarget()));
        ticks(20);
        act("listen", () -> seen = new ArrayList<>());
        ticks(200);
        act("ten seconds without news", () -> {
            final List<double[]> l = seen;
            seen = null;
            int still = 0;
            for (double from = l.getFirst()[0]; from + 1 < l.getLast()[0]; from++) {
                final double a = near(l, from), b = near(l, from + 1);
                if (b <= a) still++;
            }
            fact("ten seconds without news: it goes on in every one of them", still == 0 && l.getLast()[0] - l.getFirst()[0] > 9, l.size() + " pictures, from " + l.getFirst()[2] + " to " + l.getLast()[2]);
            try (NativeImage a = first[0]; NativeImage b = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                int other = 0;
                for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) if (a.getPixelRGBA(x, y) != b.getPixelRGBA(x, y)) other++;
                final double share = other / (double) (a.getWidth() * a.getHeight());
                fact("meanwhile the picture moves", share > 0.2, Math.round(100 * share) + " % of its points changed");
            }
        });
        ticks(20);
        act("listen again", () -> { seen = new ArrayList<>(); says = 0.2; });
        ticks(40);
        act("a leap", () -> says = 0.9);
        ticks(60);
        act("and back", () -> says = 0);
        ticks(40);
        act("done", () -> says = 1);
        ticks(100);
        act("news that leap", () -> {
            final List<double[]> l = seen;
            seen = null;
            double back = 0, leap = 0;
            for (int i = 1; i < l.size(); i++) {
                final double step = l.get(i)[2] - l.get(i - 1)[2];
                back = Math.min(back, step);
                leap = Math.max(leap, step);
            }
            fact("news that leap and go back: it never goes back", back == 0, back);
            fact("news that leap: no picture leaps", leap < 0.06, "at most " + Math.round(1000 * leap) / 10.0 + " % from one picture to the next");
            fact("told that the castle stands: every window is lit", l.getLast()[2] == 1, l.getLast()[2]);
        });
        act("Escape", () -> { skips = 0; key(256); });
        ticks(2);
        act("it was heard once", () -> fact("Escape runs what the opener asked for, once", skips == 1 && MC.screen == waking, skips + ", " + MC.screen));
    }

    /** One picture's time for the processor and for the graphics card, with nothing else on the screen. The game's own title beside it. */
    private void cost() {
        begin("cost");
        act("no limit", () -> { MC.options.framerateLimit().set(260); MC.options.enableVsync().set(false); says = 1; });
        final Screen[] title = {null};
        act("the title for comparison", () -> { title[0] = new TitleScreen(); title[0].init(MC, MC.getWindow().getGuiScaledWidth(), MC.getWindow().getGuiScaledHeight()); });
        // by turns, so that a computer that grows warm harms both alike
        for (int round = 0; round < 2; round++) {
            measure("waking", g -> waking.render(g, 0, 0, 0));
            measure("title", g -> title[0].render(g, 0, 0, 0));
            measure("menu", g -> menu.render(g, 0, 0, 0));
        }
        act("the limit again", () -> MC.options.framerateLimit().set(60));
    }

    private Screen menu;

    private void measure(final String what, final Consumer<GuiGraphics> draws) {
        final Meter[] m = {null};
        act("measure " + what, () -> {
            waking = waking();
            waking.init(MC, MC.getWindow().getGuiScaledWidth(), MC.getWindow().getGuiScaledHeight());
            menu = menu();
            menu.init(MC, MC.getWindow().getGuiScaledWidth(), MC.getWindow().getGuiScaledHeight());
            MC.setScreen(m[0] = new Meter(draws));
        });
        add("measured " + what, () -> {
            if (!m[0].done() && waited < 1200) return false;
            line("cost", "what", what, "pictures", m[0].n, "processorMs", m[0].middle(m[0].cpu), "graphicsMs", m[0].middle(m[0].gpu), "worstProcessorMs", m[0].worst(m[0].cpu), "bytes", m[0].middle(m[0].bytes));
            fact("measured: " + what, m[0].done(), m[0].n + " pictures");
            return true;
        });
    }

    private static final class Meter extends Screen {
        static final int WARM = 100, COUNT = 300;
        private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        final Consumer<GuiGraphics> draws;
        final double[] cpu = new double[COUNT], gpu = new double[COUNT], bytes = new double[COUNT];
        final int query = GL33C.glGenQueries();
        int n = -WARM;

        Meter(final Consumer<GuiGraphics> draws) {
            super(Component.empty());
            this.draws = draws;
        }

        boolean done() { return n >= COUNT; }

        @Override
        public void render(final GuiGraphics g, final int x, final int y, final float t) {
            g.flush();
            GL33C.glFinish();
            final long own = THREADS.getCurrentThreadAllocatedBytes(), from = System.nanoTime();
            GL33C.glBeginQuery(GL33C.GL_TIME_ELAPSED, query);
            draws.accept(g);
            g.flush();
            GL33C.glEndQuery(GL33C.GL_TIME_ELAPSED);
            final long to = System.nanoTime(), made = THREADS.getCurrentThreadAllocatedBytes() - own;
            final long graphics = GL33C.glGetQueryObjectui64(query, GL33C.GL_QUERY_RESULT);
            if (n >= 0 && n < COUNT) {
                cpu[n] = (to - from) / 1e6;
                gpu[n] = graphics / 1e6;
                bytes[n] = made;
            }
            n++;
        }

        double middle(final double[] all) {
            final double[] s = all.clone();
            Arrays.sort(s);
            return s[COUNT / 2];
        }

        double worst(final double[] all) {
            final double[] s = all.clone();
            Arrays.sort(s);
            return s[COUNT * 99 / 100];
        }

        @Override
        public void removed() { GL33C.glDeleteQueries(query); }
    }

    /** Every row by key, as a player would, and back again. */
    private void rows() {
        begin("rows");
        final String[] leads = {"SelectWorldScreen", "JoinMultiplayerScreen", "OptionsScreen", "ModListScreen"};
        final Screen[] m = {null};
        for (int i = 0; i < leads.length; i++) {
            final int row = i;
            act("open the menu", () -> MC.setScreen(m[0] = menu()));
            // the mouse points at another row first, and only the last one chosen may be lit
            act("the mouse on another row", () -> {
                final AbstractWidget other = (AbstractWidget) MC.screen.children().get((row + 1) % 5);
                MC.screen.mouseMoved(other.getX() + 9, other.getY() + 9);
                fact("the mouse chooses the row it moves onto", MC.screen.getFocused() == other, MC.screen.getFocused());
            });
            ticks(5);
            // opened by key, the menu has its first row chosen already
            act("choose row " + i, () -> { for (int k = 0; k < 6 && MC.screen.getFocused() != MC.screen.children().get(row); k++) key(258); });
            act("press it", () -> { if (MC.screen.getFocused() != MC.screen.children().get(row)) throw new IllegalStateException("chosen: " + MC.screen.getFocused()); key(257); });
            ticks(10);
            act("look", () -> fact("row " + (row + 1) + " leads to " + leads[row], MC.screen != null && MC.screen.getClass().getSimpleName().equals(leads[row]), MC.screen));
            act("Escape", () -> key(256));
            ticks(5);
            act("back", () -> fact("Escape leads from " + leads[row] + " back to the castle's menu", MC.screen == m[0], MC.screen));
        }
    }

    /** The menu over a room, made of the blocks of Wicket's own. */
    private void room() {
        begin("room");
        act("make a world", () -> {
            final LevelSettings s = new LevelSettings("look", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("look", s, new WorldOptions(7, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), MC.screen);
        });
        until("in the world", 180, () -> MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && MC.screen == null);
        act("a room", () -> {
            for (final String c : new String[] {
                "fill -6 99 -6 6 106 6 deepslate_bricks hollow", "fill -6 99 -6 6 99 6 deepslate_tiles", "fill -3 100 -6 3 104 -6 bookshelf", "fill -1 100 -6 1 103 -6 dark_oak_planks",
                "setblock -4 100 -4 lantern", "setblock 4 100 -4 lantern", "setblock -4 104 0 glowstone", "setblock 4 104 0 glowstone", "fill -2 100 -2 2 100 3 red_carpet",
                "gamerule doMobSpawning false", "tp @a 0.5 100 4.5 180 2"}) MC.getSingleplayerServer().getCommands().performPrefixedCommand(MC.getSingleplayerServer().createCommandSourceStack(), c);
            MC.options.hideGui = true;
        });
        ticks(60);
        act("the menu", () -> MC.setScreen(menu()));
        ticks(3);
        act("choose a row", () -> key(258));
        ticks(20);
        act("look", () -> { untouched("menu in a room"); fits("menu in a room"); shot("menu-room-1280x720"); });
        act("small", () -> { MC.options.guiScale().set(2); MC.getWindow().setWindowed(640, 480); });
        ticks(20);
        act("look at it small", () -> { MC.resizeDisplay(); });
        ticks(5);
        act("and a picture", () -> { fits("menu in a room, small"); shot("menu-room-640x480"); key(256); });
        ticks(3);
        act("back in the room", () -> { fact("Escape leads from the menu back into the room", MC.screen == null && MC.level != null, MC.screen); shot("room"); });
    }

    // ---------------------------------------------------------------- Wicket's two, which are its own

    private Screen waking() {
        waking = make("dev.acemagex.wicket.client.WakingScreen", new Class<?>[] {DoubleSupplier.class, Supplier.class, Runnable.class}, (DoubleSupplier) () -> says, (Supplier<Component>) () -> LINE, (Runnable) () -> skips++);
        return waking;
    }

    private static Screen menu() { return make("dev.acemagex.wicket.client.CastleMenu", new Class<?>[0]); }

    private static Screen make(final String name, final Class<?>[] takes, final Object... gives) {
        try {
            final Constructor<?> c = Class.forName(name).getDeclaredConstructor(takes);
            c.setAccessible(true);
            return (Screen) c.newInstance(gives);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private double shown() {
        try {
            final Method m = waking.getClass().getDeclaredMethod("shown");
            m.setAccessible(true);
            return (double) m.invoke(waking);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static double near(final List<double[]> l, final double time) {
        for (final double[] s : l) if (s[0] >= time) return s[2];
        return l.getLast()[2];
    }

    // ---------------------------------------------------------------- looking

    /** No other mod has put anything on the screen, and FancyMenu, where it is there, doesn't count it among its own. */
    private static void untouched(final String when) {
        final List<String> strange = new ArrayList<>();
        for (final GuiEventListener g : MC.screen.children()) if (!g.getClass().getName().startsWith("dev.acemagex.wicket.")) strange.add(g.getClass().getName());
        if (ModList.get().isLoaded("fancymenu")) {
            try {
                final Method m = Class.forName("de.keksuccino.fancymenu.customization.ScreenCustomization").getMethod("isCustomizationEnabledForScreen", Screen.class);
                if ((boolean) m.invoke(null, MC.screen)) strange.add("FancyMenu's layout");
            } catch (ReflectiveOperationException x) { strange.add("FancyMenu gave no answer: " + x); }
        }
        fact(when + ": no other mod is on it", strange.isEmpty(), strange + (ModList.get().isLoaded("fancymenu") ? ", FancyMenu was asked" : ""));
    }

    private static void fits(final String when) {
        final List<String> bad = new ArrayList<>();
        for (final GuiEventListener g : MC.screen.children()) {
            if (g instanceof AbstractWidget w && (w.getX() < 0 || w.getY() < 0 || w.getRight() > MC.screen.width || w.getBottom() > MC.screen.height - 14)) bad.add(w.getMessage().getString() + " " + w.getX() + "," + w.getY());
        }
        fact(when + ": everything fits", bad.isEmpty() && !MC.screen.children().isEmpty(), MC.screen.width + "x" + MC.screen.height + " " + String.join("; ", bad));
    }

    private static void key(final int k) {
        for (final int action : new int[] {1, 0}) MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), k, 0, action, 0);
    }

    private static void shot(final String name) {
        RenderSystem.assertOnRenderThread();
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            Files.createDirectories(OUT.resolve("shots"));
            i.writeToFile(OUT.resolve("shots").resolve(name + ".png"));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- playing

    private void begin(final String name) {
        section++;
        act("SECTION " + name, () -> { if (MC.level != null) { MC.level.disconnect(); MC.disconnect(new TitleScreen()); } else MC.setScreen(new TitleScreen()); });
        until("title", 120, () -> MC.level == null && MC.screen instanceof TitleScreen);
        ticks(20);
    }
    private void add(final String name, final BooleanSupplier s) { steps.add(new Step(section, name, s)); }
    private void act(final String name, final Runnable r) { add(name, () -> { r.run(); return true; }); }
    private void ticks(final int n) { add("wait " + n, () -> waited >= n); }
    private void until(final String name, final int seconds, final BooleanSupplier s) {
        add("until " + name, () -> {
            if (s.getAsBoolean()) return true;
            if (waited > seconds * 20) throw new IllegalStateException("not after " + seconds + " s: " + name + ", screen " + MC.screen);
            return false;
        });
    }

    private void tick(final ClientTickEvent.Post e) {
        if (MC.getOverlay() != null || at >= steps.size()) return;
        final Step s = steps.get(at);
        if (waited == 0) LOG.info("STEP {} {}", at, s.name);
        try {
            if (s.run.getAsBoolean()) { at++; waited = 0; } else waited++;
        } catch (Throwable t) {
            LOG.error("STEP FAILED {}", s.name, t);
            fact("step \"" + s.name + "\"", false, t);
            seen = null;
            while (at < steps.size() && steps.get(at).section == s.section) at++;
            waited = 0;
            if (at >= steps.size()) MC.stop();
        }
    }

    private static void fact(final String name, final boolean ok, final Object detail) { line("fact", "name", name, "ok", ok, "detail", String.valueOf(detail)); }
    private static void line(final String kind, final Object... pairs) {
        final Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], pairs[i + 1]);
        final String s = GSON.toJson(m);
        LOG.info("{}", s);
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve("results.jsonl"), s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
