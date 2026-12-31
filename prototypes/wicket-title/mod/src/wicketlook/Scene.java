package wicketlook;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Mods;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;

/** The trial, played by itself in sections: one that fails is left for the next. README.md says what each shows. */
final class Scene {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Gson GSON = new Gson();
    private static final Path OUT = Path.of("wicketlook");
    /** run.js --press-accept: this test game may say yes to Minecraft's terms, for its own folder. README.md says who allowed it. */
    private static final boolean ACCEPT = "yes".equals(System.getenv("WICKETLOOK_ACCEPT"));
    private record Step(int section, String name, BooleanSupplier run) {}

    private final List<Step> steps = new ArrayList<>();
    private final Path castleDir = Folder.of(MC.gameDirectory.toPath().toAbsolutePath().normalize());
    private int section, at, waited;
    private Castle castle;
    private Lent lent;
    private Process real;
    /** Drawings of the whole screen, of a named layer, and lines of chat that got through since the last look. */
    private int drawings, layers, lines;

    static void listen() {
        Scene s = new Scene();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, s::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderGuiEvent.Post e) -> s.drawings++);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderGuiLayerEvent.Post e) -> s.layers++);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientChatReceivedEvent.class, e -> { if (e.getMessage().getString().equals("a line of chat")) s.lines++; });
        // what the pack has on its title: another mod's button beside "Singleplayer". Wicket's must go round it
        if (!"yes".equals(System.getenv("WICKETLOOK_PACK"))) NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof TitleScreen t) e.addListener(Button.builder(Component.literal("?"), b -> { }).bounds(t.width / 2 + 104, t.height / 4 + 32, 20, 20).build());
        });
    }

    private Scene() {
        off();
        memory();
        terms();
        if (ACCEPT) accept();
        inAndBack();
        if (!"yes".equals(System.getenv("WICKETLOOK_PACK"))) world();
        killed();
        if (ACCEPT) { killedGame(); return; }
        section++;
        act("quit", () -> {
            fact("no yes was given to the terms by anything in this run", !Files.exists(castleDir.resolve("eula.txt")), "");
            line("end");
            MC.stop();
        });
    }

    // ---------------------------------------------------------------- the sections

    private void off() {
        begin("switch off");
        act("look", () -> {
            fact("switch off: nothing of Wicket on the title", button() == null && reason() == null, "");
            fact("switch off: no folder", !Files.exists(castleDir), castleDir);
            fact("switch off: no process", javas() == 0, javas());
            shot("1-switch-off");
        });
    }

    private void memory() {
        begin("too little memory");
        act("switch on", () -> { config("CASTLE", true); config("FREE_MB", 60000); title(); });
        ticks(10);
        act("look", () -> {
            fact("too little memory: the title, with a reason", MC.screen instanceof TitleScreen && button() != null && reason() != null, reason() == null ? "" : reason().getMessage().getString());
            fact("too little memory: no process and no folder", javas() == 0 && !Files.exists(castleDir), javas());
            free("too little memory");
            shot("2-too-little-memory");
            MC.getWindow().setWindowed(640, 480);
        });
        ticks(20);
        act("look at it small", () -> { free("too little memory, smallest"); shot("2-too-little-memory-smallest"); MC.getWindow().setWindowed(1280, 720); });
        ticks(20);
    }

    private void terms() {
        begin("the terms");
        act("try again with enough", () -> { config("CASTLE", true); config("FREE_MB", 500); Button b = button(); if (b == null) title(); else b.onPress(); });
        ticks(10);
        act("look", () -> {
            fact("the terms: the page comes before any start", onTerms() && javas() == 0, MC.screen);
            fits("the terms");
            shot("3-terms");
        });
        act("the smallest window", () -> MC.getWindow().setWindowed(640, 480));
        ticks(20);
        act("look at it small", () -> { fits("the terms, smallest"); fact("the smallest window is one", MC.screen.width == 320 && MC.screen.height == 240, MC.screen.width + "x" + MC.screen.height); shot("3-terms-smallest"); });
        // no key but Escape is ever pressed on this page: a key on a chosen button would be a yes
        act("nothing is chosen", () -> fact("the terms: no button is chosen beforehand, so Enter would press none", MC.screen.getFocused() == null, MC.screen.getFocused()));
        act("leave it", () -> { MC.getWindow().setWindowed(1280, 720); if (onTerms()) key(256); });
        ticks(10);
        act("look at the title", () -> {
            fact("the terms: Escape leads to the ordinary title, with nothing started", MC.screen instanceof TitleScreen && button() == null && javas() == 0, MC.screen);
            fact("the terms: Escape is no yes", !Files.exists(castleDir.resolve("eula.txt")), "");
        });
    }

    /** The page once more, and this time its own button for a yes is pressed, as a player would. No file is written here. */
    private void accept() {
        begin("a yes on the page");
        act("no castle for want of memory", () -> { config("CASTLE", true); config("FREE_MB", 60000); title(); });
        ticks(10);
        act("try again with enough", () -> { config("FREE_MB", 500); button().onPress(); });
        ticks(10);
        act("press accept", () -> {
            if (!onTerms()) throw new IllegalStateException("not the page: " + MC.screen);
            fact("a yes: nothing said it before the button", !Files.exists(castleDir.resolve("eula.txt")) && javas() == 0, "");
            ((Button) wicket("wicket.terms.accept")).onPress();
        });
        ticks(5);
        act("look at the title", () -> fact("a yes: the title comes, and Wicket starts its own castle", MC.screen instanceof TitleScreen && Files.exists(castleDir.resolve("eula.txt")) && button() != null && castle.state() == Castle.State.STARTING, castle.state()));
    }

    private void inAndBack() {
        begin("in and back");
        if (!ACCEPT) act("hand over numbers and the choice of mods", () -> {
            try {
                Set<String> registered = Numbers.give(castleDir);
                Room.notReady(castleDir);
                Constructor<?> c = Class.forName("dev.acemagex.wicket.client.Server").getDeclaredConstructor(Path.class);
                c.setAccessible(true);
                Object server = c.newInstance(MC.gameDirectory.toPath());
                Files.write(WicketLook.shared("chosen.txt"), Mods.chosen(jars(server, "jars"), Set.copyOf(Scene.<String>jars(server, "marked")), registered, List.of(), List.of()));
            } catch (Exception x) { throw new IllegalStateException(x); }
        });
        start();
        ticks(10);
        act("look at the title while it starts", () -> {
            fact("starting: the button is dark and says so", button() != null && !button().active, castle.state());
            free("starting");
            shot("4-starting");
        });
        stands();
        act("look at the lit button", () -> { fact("standing: the button is lit", button() != null && button().active, ""); shot("5-standing"); });
        enter();
        ticks(20);
        // on a hidden desktop the window never loses the focus by itself, so the game is told that it did
        act("look at the room", () -> { shot("6-room"); MC.options.pauseOnLostFocus = true; MC.setWindowActive(false); });
        ticks(40);
        act("the window has no focus", () -> {
            fact("in the castle: no pause menu without the focus", inside() && !MC.isWindowActive(), "focus " + MC.isWindowActive() + ", screen " + MC.screen);
            MC.options.pauseOnLostFocus = false;
            MC.setWindowActive(true);
            fact("in the castle: the player stands on the room's floor", MC.level.getBlockState(MC.player.blockPosition().below()).is(Blocks.DEEPSLATE_TILES), MC.player.position());
            // the pack's own land would cost the castle its memory, and nobody sees it
            final var here = MC.player.blockPosition();
            int solid = 0;
            for (int y = MC.level.getMinBuildHeight(); y < here.getY() - 2; y++) if (!MC.level.getBlockState(here.atY(y)).isAir()) solid++;
            fact("in the castle: nothing lies under the room", solid == 0 && MC.level.getBiome(here).is(net.minecraft.world.level.biome.Biomes.THE_VOID), solid + " blocks, " + MC.level.getBiome(here).getRegisteredName());
        });
        screen("in the castle", false);
        act("Escape", () -> { line("inside"); key(256); });
        until("the title again", 30, () -> MC.screen instanceof TitleScreen && MC.level == null);
        ticks(10);
        act("look at the title", () -> {
            fact("back by Escape: the castle stands and its button is lit", castle.state() == Castle.State.STANDS && !ended() && button() != null && button().active, castle.state());
            shot("7-back");
        });
    }

    private void world() {
        begin("a world");
        act("castle there", () -> { if (castle == null || castle.state() != Castle.State.STANDS) throw new IllegalStateException("no castle stands"); });
        act("make a world", () -> {
            LevelSettings s = new LevelSettings("look", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("look", s, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, MC.screen);
        });
        until("in the world", 180, () -> MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && MC.screen == null);
        act("look at the castle", () -> fact("a world is opened: the castle was ended", ended() && castle.state() == Castle.State.NONE, castle.state()));
        ticks(20);
        screen("a world", true);
        act("Escape in a world", () -> key(256));
        ticks(5);
        act("look at the menu", () -> fact("a world: Escape opens its own menu, as always", MC.level != null && MC.screen != null, MC.screen));
    }

    private void killed() {
        begin("a killed castle");
        start();
        stands();
        enter();
        ticks(20);
        act("kill it", () -> { if (ACCEPT) real.destroyForcibly(); else lent.process.real.destroyForcibly(); });
        until("the title again", 60, () -> MC.screen instanceof TitleScreen && MC.level == null);
        ticks(20);
        act("look at the title", () -> {
            fact("a killed castle: the title, with a reason", castle.state() == Castle.State.FAILED && reason() != null && reason().getMessage().getString().length() > 10, castle.why() + ", " + (reason() == null ? "no words" : reason().getMessage().getString()));
            free("a killed castle");
            shot("8-killed");
        });
        if (ACCEPT) {
            act("try again", () -> button().onPress());
            until("another starts", 120, () -> process() != null);
            act("look at the title", () -> fact("a killed castle: \"try again\" starts another", castle.state() == Castle.State.STARTING && process() != null, castle.state()));
            act("remember it", () -> real = process());
        }
        act("switch off", () -> { config("CASTLE", false); title(); });
        ticks(5);
        act("look once more", () -> fact("switched off again: nothing of Wicket on the title", button() == null && castle.state() == Castle.State.NONE, castle.state()));
        ticks(40);
        if (ACCEPT) act("and its castle", () -> fact("switched off while it starts: its process is gone", ended() && javas() == 0, javas()));
    }

    /** The last one: run.js ends this game by force while its castle stands, and looks for what is left. */
    private void killedGame() {
        begin("a killed game");
        start();
        stands();
        act("ask to be killed", () -> { line("end"); WicketLook.put("kill-game.txt", String.valueOf(real.pid())); });
        until("killed", 120, () -> false);
    }

    /** What a player does is enough once the page has had its yes: the title starts the castle. Without one a server is lent. */
    private void start() {
        if (ACCEPT) act("the title starts it", () -> { if (castle == null) throw new IllegalStateException("Wicket's button was never seen"); config("CASTLE", true); config("FREE_MB", 500); title(); });
        else act("lend it a server", () -> {
            if (castle == null) throw new IllegalStateException("Wicket's button was never seen, so nothing leads to its castle");
            config("CASTLE", true);
            castle.begin(lent = new Lent(castleDir));
            title();
        });
    }
    private void stands() {
        long[] t = {0};
        act("wait for it", () -> t[0] = System.nanoTime());
        until("it stands", 420, () -> {
            if (castle.state() == Castle.State.FAILED) throw new IllegalStateException("the castle failed: " + (ACCEPT ? castle.why() : lent.failure));
            if (ACCEPT && process() != null && process() != real) WicketLook.put("pid.txt", String.valueOf((real = process()).pid()));
            return castle.state() == Castle.State.STANDS;
        });
        ticks(20);
        act("time", () -> line("stands", "waitedMs", (System.nanoTime() - t[0]) / 1_000_000));
    }
    /** Hearts and the rest, a notice, a line of chat and the bag: none of them in the castle, all of them in a world. */
    private void screen(String where, boolean shows) {
        act("empty the counts, send a notice and a line", () -> {
            drawings = layers = lines = 0;
            MC.getToasts().addToast(SystemToast.multiline(MC, SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal("a notice"), Component.literal("?")));
            MC.getChatListener().handleSystemMessage(Component.literal("a line of chat"), false);
        });
        ticks(20);
        act("look at the screen", () -> {
            String s = shows ? ": shows " : ": shows no ";
            fact(where + s + "hearts, hotbar and what mods draw", shows == (drawings > 0 && layers > 0) && shows == (drawings + layers > 0), drawings + " drawings, " + layers + " layers");
            fact(where + s + "notice", shows == (MC.getToasts().getToast(SystemToast.class, SystemToast.SystemToastId.PERIODIC_NOTIFICATION) != null), "");
            fact(where + s + "line of chat", shows == (lines > 0), lines);
            MC.setScreen(new InventoryScreen(MC.player));
            fact(where + s + "bag", shows == (MC.screen != null), MC.screen);
            MC.setScreen(null);
        });
        ticks(5);
    }

    private void enter() {
        act("press the button", () -> button().onPress());
        until("in the room", 120, () -> {
            if (MC.screen instanceof TitleScreen) throw new IllegalStateException("back at the title: " + castle.why());
            return inside() && MC.player.getY() > 100;
        });
        // the player is there before the room is: how long do they see nothing but sky?
        final long[] since = {0};
        add("the room shows", () -> {
            if (since[0] == 0) since[0] = System.nanoTime();
            final long ms = (System.nanoTime() - since[0]) / 1_000_000;
            final boolean shows = inside() && MC.level.getBlockState(MC.player.blockPosition().below()).is(Blocks.DEEPSLATE_TILES);
            if (!shows && ms < 40_000) return false;
            fact("in the castle: the room shows", shows, "after " + ms + " ms");
            return true;
        });
    }

    // ---------------------------------------------------------------- looking

    private Process process() { try { return (Process) get(Castle.class, castle, "process"); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }
    private boolean ended() { return ACCEPT ? !real.isAlive() : lent.process.ended; }

    private static boolean inside() { return MC.level != null && MC.player != null && MC.screen == null; }
    private static void title() { MC.setScreen(new TitleScreen()); }
    private static boolean onTerms() { return MC.screen != null && MC.screen.getClass().getSimpleName().equals("TermsScreen"); }

    private static AbstractWidget wicket(String start) {
        if (MC.screen == null) return null;
        for (GuiEventListener g : MC.screen.children())
            if (g instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents c && c.getKey().startsWith(start)) return w;
        return null;
    }
    private static AbstractWidget reason() { return wicket("wicket.why."); }
    private Button button() {
        Button b = (Button) wicket("wicket.button.");
        if (b != null && castle == null) castle = behind(b);
        return b;
    }

    /** Wicket keeps its castle to itself: the button's own action leads to it. */
    private static Castle behind(Button b) {
        try {
            Object press = get(Button.class, b, "onPress");
            for (Field f : press.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object o = f.get(press);
                if (o != null && o.getClass().getSimpleName().equals("WicketClient")) return (Castle) get(o.getClass(), o, "castle");
            }
            throw new IllegalStateException("the button leads to no WicketClient");
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static Object get(Class<?> c, Object o, String name) throws ReflectiveOperationException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }
    @SuppressWarnings("unchecked")
    private static <T> Collection<T> jars(Object server, String name) throws ReflectiveOperationException {
        Method m = server.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        return (Collection<T>) m.invoke(server);
    }
    /** In memory alone: nothing is saved. */
    @SuppressWarnings("unchecked")
    private static <T> void config(String name, T value) {
        try { ((ModConfigSpec.ConfigValue<T>) get(Class.forName("dev.acemagex.wicket.client.WicketConfig"), null, name)).set(value); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static long javas() { return ProcessHandle.current().children().filter(p -> p.info().command().orElse("").toLowerCase().contains("java")).count(); }
    /** The way a real key goes. */
    private static void key(int k) {
        for (int action : new int[] {1, 0}) MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), k, 0, action, 0);
    }

    private static List<AbstractWidget> widgets() {
        List<AbstractWidget> l = new ArrayList<>();
        for (GuiEventListener g : MC.screen.children()) if (g instanceof AbstractWidget w && w.visible && w.getWidth() > 0) l.add(w);
        return l;
    }
    private static String place(AbstractWidget w) { return "\"" + w.getMessage().getString().replace('\n', ' ') + "\" " + w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight(); }
    /** Wicket's button and line lie on nothing else, and inside the picture. */
    private void free(String when) {
        List<String> bad = new ArrayList<>();
        for (AbstractWidget w : new AbstractWidget[] {button(), reason()}) {
            if (w == null || w.getMessage().getString().isEmpty()) continue;
            if (w.getX() < 0 || w.getY() < 0 || w.getRight() > MC.screen.width || w.getBottom() > MC.screen.height) bad.add(place(w) + " is outside");
            for (AbstractWidget o : widgets())
                if (o != w && o.getX() < w.getRight() && w.getX() < o.getRight() && o.getY() < w.getBottom() && w.getY() < o.getBottom()) bad.add(place(w) + " lies on " + place(o));
        }
        fact(when + ": Wicket's button and line cover nothing", bad.isEmpty(), bad.isEmpty() ? MC.screen.width + "x" + MC.screen.height : String.join("; ", bad));
    }
    private static void fits(String when) {
        List<String> bad = new ArrayList<>();
        for (AbstractWidget w : widgets()) if (w.getX() < 0 || w.getY() < 0 || w.getRight() > MC.screen.width || w.getBottom() > MC.screen.height) bad.add(place(w));
        fact(when + ": everything fits", bad.isEmpty(), MC.screen.width + "x" + MC.screen.height + " " + String.join("; ", bad));
    }

    private static void shot(String name) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            Files.createDirectories(OUT.resolve("shots"));
            i.writeToFile(OUT.resolve("shots").resolve(name + ".png"));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- playing

    private void begin(String name) {
        section++;
        act("SECTION " + name, () -> { if (MC.level != null) { MC.level.disconnect(); MC.disconnect(new TitleScreen()); } });
        until("title", 300, () -> { if (MC.level == null && MC.screen != null && !(MC.screen instanceof TitleScreen) && waited > 100) title(); return MC.level == null && MC.screen instanceof TitleScreen; });
        ticks(40);
    }
    private void add(String name, BooleanSupplier s) { steps.add(new Step(section, name, s)); }
    private void act(String name, Runnable r) { add(name, () -> { r.run(); return true; }); }
    private void ticks(int n) { add("wait " + n, () -> waited >= n); }
    private void until(String name, int seconds, BooleanSupplier s) {
        add("until " + name, () -> {
            if (s.getAsBoolean()) return true;
            if (waited > seconds * 20) throw new IllegalStateException("not after " + seconds + " s: " + name + ", screen " + MC.screen);
            return false;
        });
    }

    private void tick(ClientTickEvent.Post e) {
        if (MC.getOverlay() != null || at >= steps.size()) return;
        Step s = steps.get(at);
        if (waited == 0) WicketLook.LOG.info("STEP {} {}", at, s.name);
        try {
            if (s.run.getAsBoolean()) { at++; waited = 0; } else waited++;
        } catch (Throwable t) {
            WicketLook.LOG.error("STEP FAILED {}", s.name, t);
            fact("step \"" + s.name + "\"", false, t);
            try { shot("failed-" + at); } catch (RuntimeException x) { WicketLook.LOG.error("no picture", x); }
            while (at < steps.size() && steps.get(at).section == s.section) at++;
            waited = 0;
            if (at >= steps.size()) MC.stop();
        }
    }

    private static void fact(String name, boolean ok, Object detail) { line("fact", "name", name, "ok", ok, "detail", String.valueOf(detail)); }
    private static void line(String kind, Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        m.put("at", System.currentTimeMillis());
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], pairs[i + 1]);
        String s = GSON.toJson(m);
        WicketLook.LOG.info("{}", s);
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve("results.jsonl"), s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
