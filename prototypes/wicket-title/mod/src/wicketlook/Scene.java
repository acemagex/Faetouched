package wicketlook;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Mods;
import dev.acemagex.wicket.start.Progress;
import java.io.IOException;
import java.lang.management.ManagementFactory;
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
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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
    static final boolean ACCEPT = "yes".equals(System.getenv("WICKETLOOK_ACCEPT"));
    static final boolean PACK = "yes".equals(System.getenv("WICKETLOOK_PACK"));
    /** Which start of the game this is: "first" (nobody has answered the terms yet), "own" (the launcher's heap, Wicket as shipped), "off" or "early". */
    static final String PART = System.getenv().getOrDefault("WICKETLOOK_PART", "first");
    private record Step(int section, String name, BooleanSupplier run) {}

    private final List<Step> steps = new ArrayList<>();
    final Path castleDir = Folder.of(MC.gameDirectory.toPath().toAbsolutePath().normalize());
    int section;
    private int at, waited;
    Castle castle;
    Lent lent;
    private Object client;
    private Process real;
    /** Drawings of the whole screen, of a named layer, and lines of chat that got through since the last look. */
    private int drawings, layers, lines;
    /** Pictures of the title since the last look, of the screens on the way in, and every screen that was opened. */
    private int titles, drawnOver;
    private final List<String> seen = new ArrayList<>();
    private WorldSelectionList.WorldListEntry chosen;

    static void listen() {
        Scene s = new Scene();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, s::tick);
        // a command of the game's own, as many mods have one: the chat must know it beside the world's
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RegisterClientCommandsEvent e) -> e.getDispatcher().register(net.minecraft.commands.Commands.literal("wicketlook").executes(c -> 0)));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderGuiEvent.Post e) -> s.drawings++);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderGuiLayerEvent.Post e) -> s.layers++);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientChatReceivedEvent.class, e -> { if (e.getMessage().getString().equals("a line of chat")) s.lines++; });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ScreenEvent.Render.Post e) -> { if (e.getScreen() instanceof TitleScreen) s.titles++; });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> { if (s.seen.size() < 40) s.seen.add(e.getNewScreen().getClass().getSimpleName()); s.findCastle(e.getNewScreen()); });
        // what the pack has on its title: another mod's button beside "Singleplayer". Wicket's must go round it
        if (!PACK) NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof TitleScreen t) e.addListener(Button.builder(Component.literal("?"), b -> { }).bounds(t.width / 2 + 104, t.height / 4 + 32, 20, 20).build());
        });
    }

    private Scene() {
        switch (PART) {
            case "off" -> { switchedOff(); quit(); }
            case "door", "door-own", "door-without", "door-once" -> { new DoorPart(this, PART.equals("door-own")).play(!PART.equals("door-without") && !PART.equals("door-once")); quit(); }
            case "door-next" -> { new ServersPart(this, new DoorPart(this, false)).next(); quit(); }
            case "door-straight" -> { new DoorPart(this, false).straight(); quit(); }
            case "menu" -> { new DoorPart(this, false).menu(); quit(); }
            case "maps" -> { new DoorPart(this, false).maps(); quit(); }
            // its last step closes the game itself, and what it finds then is the end
            case "read", "read-cut" -> { new ReadPart(this, new DoorPart(this, false)).play(!PART.equals("read-cut"), !PACK || PART.equals("read-cut")); if (PACK && PART.equals("read")) quit(); }
            case "hall" -> { new HallPart(this, new DoorPart(this, false)).play(); quit(); }
            case "start-own" -> { final DoorPart door = new DoorPart(this, false); if (NamedPart.isAsked()) new NamedPart(this).start(door); else door.start(); quit(); }
            case "asleep-own" -> { new DoorPart(this, false).asleep(); killedGame(); }
            case "flight", "flight-shaders" -> { new FlightPart(this, PART.equals("flight") && !PACK).play(); quit(); }
            case "named" -> { new NamedPart(this).play(); quit(); }
            case "passage", "passage-shaders" -> { new PassagePart(this).play(); quit(); }
            case "works" -> { new WorksPart(this).play(); quit(); }
            case "works-next" -> { new WorksPart(this).next(); quit(); }
            case "wait" -> { new WaitPart(this, new DoorPart(this, false)).play(); quit(); }
            case "cut" -> { new CutPart(this, new DoorPart(this, false)).play(); quit(); }
            case "back" -> { new BackPart(this, new DoorPart(this, false)).play(); quit(); }
            // its last step closes the game itself, and its world's server writes down the end
            case "stand" -> new StandPart(this, new DoorPart(this, false)).play();
            case "page", "page-left", "page-waits", "page-unmended" -> { new PagePart(this, new DoorPart(this, false)).play(PART); quit(); }
            case "own" -> { early(); stay(); aWorldFromTheList(); quit(); }
            case "early" -> { early(); aWorldFromTheList(); killedGame(); }
            default -> {
                terms();
                if (ACCEPT) accept(); else lend();
                waking();
                inTheCastle();
                menu();
                world();
                killed();
                memory();
                if (ACCEPT) off();
                if (!ACCEPT) act("no yes", () -> fact("no yes was given to the terms by anything in this run", !Files.exists(castleDir.resolve("eula.txt")), ""));
                quit();
            }
        }
    }

    /** Nothing after this can hold: the run ends here, in place of a wait in every section. */
    void over(String why, Object detail) {
        fact(why, false, detail);
        at = steps.size();
        MC.stop();
    }

    private void quit() {
        section++;
        act("quit", () -> { line("end"); MC.stop(); });
    }

    // ---------------------------------------------------------------- the sections

    /** The control for the times: the same game with the switch off. */
    private void switchedOff() {
        first();
        act("look", () -> {
            fact("switch off: the ordinary title, and nothing of Wicket on it", MC.screen instanceof TitleScreen && button() == null && reason() == null, MC.screen);
            fact("switch off: no process", javas() == 0, javas());
            shot("off");
        });
    }

    /** The first launch with the switch on: nobody has said yes yet. */
    private void terms() {
        first();
        act("look", () -> {
            fact("the terms: on the first launch the page comes where the title would be, before any start", onTerms() && titles == 0 && javas() == 0, seen);
            fits("the terms");
            shot("1-terms");
            small(true);
        });
        ticks(20);
        act("look at it small", () -> { fits("the terms, smallest"); fact("the smallest window is one", MC.screen.width == 320 && MC.screen.height == 240, MC.screen.width + "x" + MC.screen.height); shot("1-terms-smallest"); });
        // no key but Escape is ever pressed on this page: a key on a chosen button would be a yes
        act("nothing is chosen", () -> fact("the terms: no button is chosen beforehand, so Enter would press none", MC.screen.getFocused() == null, MC.screen.getFocused()));
        act("leave it", () -> { small(false); if (onTerms()) key(256); });
        ticks(20);
        act("look at the title", () -> {
            fact("the terms: Escape leads to the ordinary title, which says why, with nothing started", MC.screen instanceof TitleScreen && button() != null && castle.why() == Castle.Why.TERMS && javas() == 0, words());
            fact("the terms: Escape is no yes", !Files.exists(castleDir.resolve("eula.txt")), "");
            free("no answer to the terms");
            shot("2-title-without-an-answer");
        });
        act("try again", () -> { clear(); button().onPress(); });
        ticks(10);
        act("look at the page", () -> fact("the terms: \"try again\" brings the page once more", onTerms(), MC.screen));
    }

    /** The page's own button for a yes is pressed, as a player would. No file is written here. */
    void accept() {
        act("press accept", () -> {
            if (!onTerms()) throw new IllegalStateException("not the page: " + MC.screen);
            fact("a yes: nothing said it before the button", !Files.exists(castleDir.resolve("eula.txt")) && javas() == 0, "");
            clear();
            ((Button) wicket("wicket.terms.accept")).onPress();
        });
        ticks(5);
        act("look", () -> fact("a yes: the waking screen follows at once, and Wicket starts its own castle", onWaking() && titles == 0 && Files.exists(castleDir.resolve("eula.txt")) && castle.state() == Castle.State.STARTING, seen));
    }

    /** Without a yes a server is lent, and the page is left alone. */
    void lend() {
        act("hand over numbers and the choice of mods", () -> {
            try {
                Numbers.Game numbers = Numbers.ofTheGame();
                Files.createDirectories(castleDir);
                Numbers.give(castleDir, numbers);
                Room.notReady(castleDir);
                Constructor<?> c = Class.forName("dev.acemagex.wicket.client.Server").getDeclaredConstructor(Path.class, CompletableFuture.class);
                c.setAccessible(true);
                Object server = c.newInstance(MC.gameDirectory.toPath(), CompletableFuture.completedFuture(numbers));
                Files.write(WicketLook.shared("chosen.txt"), Mods.chosen(jars(server, "jars"), Set.copyOf(Scene.<String>jars(server, "marked")), numbers.mods(), List.of("justenoughstructures"), List.of()));
            } catch (Exception x) { throw new IllegalStateException(x); }
            clear();
            castle.begin(lent = new Lent(castleDir));
            title();
        });
        ticks(5);
    }

    private void waking() {
        ticks(60);
        act("look at the waking screen", () -> {
            fact("waking: nothing to press on it", onWaking() && widgets().isEmpty(), MC.screen + ", " + castle.state());
            shot("3-waking");
            small(true);
        });
        ticks(100);
        act("look at it small, a few seconds later", () -> { shot("3-waking-smallest"); small(false); fact("waking: no title came by itself", titles == 0, seen); key(256); });
        ticks(20);
        act("look at the title", () -> {
            fact("waking: Escape leads to the ordinary title, with the way to the castle on it, and the castle goes on", MC.screen instanceof TitleScreen && button() != null && reason() == null && goesOn(), MC.screen + ", " + castle.state());
            free("the title by Escape");
            shot("4-title-by-escape");
        });
        act("open the worlds", () -> press("menu.singleplayer"));
        ticks(20);
        act("and back", () -> MC.screen.onClose());
        ticks(5);
        act("look", () -> fact("the title by Escape: it stays, and comes again after the list of worlds", MC.screen instanceof TitleScreen && button() != null, MC.screen));
        act("to the castle", () -> { clear(); button().onPress(); });
        ticks(5);
        act("look", () -> fact("the title by Escape: its button leads to the waking screen", onWaking() || onTheWay() || inside(), MC.screen));
    }

    private void inTheCastle() {
        in("the first time");
        ticks(20);
        // on a hidden desktop the window never loses the focus by itself, so the game is told that it did
        act("look at the room", () -> {
            shot("5-room");
            fact("in the castle: the player stands on the hall's floor", !MC.level.getBlockState(MC.player.blockPosition().below()).isAir(), MC.player.position());
            // the pack's own land would cost the castle its memory, and nobody sees it
            final var here = MC.player.blockPosition().east(14 * 16);
            int solid = 0;
            for (int y = MC.level.getMinBuildHeight(); y < MC.level.getMaxBuildHeight(); y++) if (!MC.level.getBlockState(here.atY(y)).isAir()) solid++;
            fact("in the castle: nothing lies beyond its own land", solid == 0 && MC.level.getBiome(here).is(net.minecraft.world.level.biome.Biomes.THE_VOID), solid + " blocks, " + MC.level.getBiome(here).getRegisteredName());
        });
        screen("in the castle", false);
        act("the window loses the focus", () -> { line("inside"); MC.options.pauseOnLostFocus = true; MC.setWindowActive(false); });
        ticks(40);
        act("look", () -> {
            fact("in the castle: without the focus the plain menu opens, as the pause menu would", onMenu() && MC.level != null, MC.screen);
            MC.options.pauseOnLostFocus = false;
            MC.setWindowActive(true);
            key(256);
        });
        ticks(5);
        act("look", () -> fact("in the castle: Escape closes it again", inside(), MC.screen));
    }

    private void menu() {
        section++;
        act("Escape", () -> key(256));
        ticks(5);
        act("look at the menu", () -> { fact("in the castle: Escape opens the plain menu", onMenu() && MC.level != null, MC.screen); fits("the menu in the castle"); shot("6-menu"); });
        for (final String[] way : new String[][] {{"menu.options", "OptionsScreen"}, {"fml.menu.mods", "ModListScreen"}, {"menu.multiplayer", "JoinMultiplayerScreen"}}) {
            act("press " + way[0], () -> press(way[0]));
            ticks(20);
            act("look", () -> { fact("the plain menu: " + way[1], is(way[1]) && MC.level != null, MC.screen); MC.screen.onClose(); });
            ticks(5);
            act("back", () -> fact("the plain menu: back from " + way[1], onMenu(), MC.screen));
        }
        // the player only stands there: run.js reads how much of the processor the castle takes
        act("alone", () -> line("alone from"));
        ticks(400);
        act("alone", () -> { line("alone to"); key(256); });
        ticks(5);
        act("back in the castle", () -> fact("the plain menu: Escape closes it", inside(), MC.screen));
    }

    private void world() {
        section++;
        act("Escape", () -> { if (castle.state() != Castle.State.STANDS || !inside()) throw new IllegalStateException("no castle stands"); key(256); });
        ticks(5);
        act("press worlds", () -> press("wicket.menu.worlds"));
        // with no world saved the game goes on to this page by itself. A later start chooses from the list
        until("the page for a new world", 60, () -> is("CreateWorldScreen"));
        ticks(10);
        act("make a world", () -> {
            fact("the plain menu: Worlds leads to the game's page for a new one while there is none", MC.level != null, MC.screen);
            shot("6-worlds-while-there-are-none");
            clear();
            LevelSettings s = new LevelSettings("look", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("look", s, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, MC.screen);
        });
        inTheWorld();
        act("look at the castle", () -> fact("a world is opened: the castle was ended", ended() && castle.state() == Castle.State.NONE, castle.state()));
        ticks(20);
        // mods may keep a notice or a line to themselves in the whole pack
        if (!PACK) screen("a world", true);
        act("Escape in a world", () -> key(256));
        ticks(5);
        act("look at the menu", () -> fact("a world: Escape opens its own menu, as always", MC.level != null && MC.screen != null && !onMenu(), MC.screen));
        leaveIt("a world", () -> {
            if (!ACCEPT) castle.begin(lent = new Lent(castleDir));
            MC.level.disconnect();
            MC.disconnect();
            title();
        });
    }

    /** The castle's menu, the game's list, a world that is there already, and out of it by the pause menu's button. */
    private void aWorldFromTheList() {
        section++;
        act("Escape", () -> { if (!inside()) throw new IllegalStateException("not in the castle"); key(256); });
        ticks(5);
        act("press worlds", () -> press("wicket.menu.worlds"));
        ticks(60);
        act("choose the world", () -> {
            clear();
            for (GuiEventListener g : MC.screen.children()) if (g instanceof WorldSelectionList l)
                for (WorldSelectionList.Entry e : l.children()) if (e instanceof WorldSelectionList.WorldListEntry w && w.getLevelName().equals("look")) {
                    l.setSelected(e);
                    chosen = w;
                }
            fact("a world from the list: it stands in the game's own list over the castle", chosen != null && MC.level != null, MC.screen);
        });
        ticks(5);
        act("open it", () -> { shot("10-worlds"); chosen.joinWorld(); });
        inTheWorld();
        act("look at the castle", () -> fact("a world from the list: the castle was ended", ended() && castle.state() == Castle.State.NONE, castle.state()));
        ticks(100);
        act("look at the world", () -> { fact("a world from the list: no title was seen on the way", titles == 0, seen); shot("11-world"); key(256); });
        ticks(10);
        leaveIt("a world from the list", () -> press("menu.returnToMenu"));
    }

    void inTheWorld() {
        until("in the world", 300, () -> {
            repairs();
            return MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && MC.screen == null;
        });
    }

    /** A world that no "create world" screen made: BCLib asks whether it should repair it. */
    void repairs() {
        if (is("ConfirmFixScreen")) try {
            Method m = MC.screen.getClass().getDeclaredMethod("resolve", boolean.class, boolean.class);
            m.setAccessible(true);
            line("repair");
            m.invoke(MC.screen, false, true);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** Then the waking screen, Escape on it, the title's button, and in again. */
    private void leaveIt(String which, Runnable leaves) {
        act("leave it", () -> { clear(); leaves.run(); });
        until("the waking screen", 60, () -> onWaking() || MC.screen instanceof TitleScreen);
        ticks(30);
        act("look at the waking screen", () -> { fact("after " + which + ": the castle wakes again, and no title was seen", onWaking() && titles == 0, seen); shot("12-waking-after-a-world"); key(256); });
        ticks(20);
        act("look at the title", () -> {
            fact("after " + which + ": Escape leads to the ordinary title, with the way to the castle on it", MC.screen instanceof TitleScreen && button() != null && reason() == null && goesOn(), MC.screen + ", " + castle.state());
            shot("13-title-after-a-world");
            clear();
            button().onPress();
        });
        in("after " + which);
    }

    private void killed() {
        section++;
        act("kill it", () -> { if (!inside()) throw new IllegalStateException("not in the castle"); if (ACCEPT) real.destroyForcibly(); else lent.process.real.destroyForcibly(); });
        until("the title", 60, () -> MC.screen instanceof TitleScreen && MC.level == null && castle.state() == Castle.State.FAILED);
        ticks(20);
        act("look at the title", () -> {
            fact("a killed castle: the title, with a reason", castle.state() == Castle.State.FAILED && reason() != null && words().length() > 10, castle.why() + ", " + words());
            free("a killed castle");
            shot("7-killed");
        });
        if (!ACCEPT) return;
        act("try again", () -> { clear(); button().onPress(); });
        ticks(5);
        act("look", () -> fact("a killed castle: \"try again\" leads to the waking screen", onWaking() && titles == 0, MC.screen));
        until("another starts", 120, () -> process() != null);
        act("remember it", () -> real = process());
    }

    private void memory() {
        section++;
        act("too much is wanted", () -> { castle.end(); config("FREE_MB", 60000); title(); });
        ticks(40);
        act("look", () -> {
            fact("too little memory: the title, with a reason", MC.screen instanceof TitleScreen && button() != null && castle.why() == Castle.Why.MEMORY, words());
            fact("too little memory: no process", javas() == 0, javas());
            free("too little memory");
            shot("8-too-little-memory");
            small(true);
        });
        ticks(20);
        act("look at it small", () -> { free("too little memory, smallest"); shot("8-too-little-memory-smallest"); small(false); });
        ticks(20);
    }

    /** Wicket's own page for its settings changes the same value. */
    private void off() {
        section++;
        act("one starts", () -> { config("FREE_MB", 500); title(); });
        until("its process", 120, () -> process() != null);
        act("switch off", () -> { real = process(); config("CASTLE", false); title(); });
        ticks(60);
        act("look", () -> fact("switched off while it starts: the ordinary title, and its process is gone", MC.screen instanceof TitleScreen && button() == null && reason() == null && ended() && javas() == 0, MC.screen + ", " + javas()));
    }

    /** Every start after the first: the terms are settled, and the castle starts while the game is loading. */
    private void early() {
        first();
        act("look", () -> {
            fact("an early start: the waking screen comes where the title would be, and the castle has long begun", (onWaking() || onTheWay()) && titles == 0 && process() != null, seen);
            fact("an early start: the first title was opened and set up all the same", seen.stream().filter("TitleScreen"::equals).count() == 1, seen);
            line("castle", "aheadMs", System.currentTimeMillis() - process().info().startInstant().map(java.time.Instant::toEpochMilli).orElse(0L));
            shot("9-first-picture");
        });
        in("at an early start");
        act("and no title", () -> { fact("an early start: from the first picture to the castle no title was seen, not for one picture", titles == 0, seen); shot("9-inside"); });
    }

    /** A player who looks around: a large heap has time to fill beside the castle. run.js notes the least memory that was free. */
    private void stay() {
        ticks(1200);
        act("look", () -> { fact("a minute in the castle: it still stands, and the player in it", castle.state() == Castle.State.STANDS && inside(), castle.state()); line("inside"); });
    }

    /** The last one: run.js ends this game by force while its castle stands, and looks for what is left. */
    private void killedGame() {
        section++;
        ticks(100);
        act("ask to be killed", () -> { line("end"); WicketLook.put("kill-game.txt", String.valueOf(real.pid())); });
        until("killed", 120, () -> false);
    }

    /** The first picture after the game's own loading screen. */
    void first() {
        section++;
        until("the first screen", 300, () -> MC.level == null && MC.screen != null);
        act("time", () -> line("first", "screen", MC.screen.getClass().getSimpleName(), "ms", System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime()));
        act("no complaint of a mod", () -> {
            if (!is("LoadingErrorScreen")) return;
            shot("loading-errors");
            // it waits for a click for ever, and may be no more than a warning
            fact("no mod complains while the game loads", false, "the page is on the picture loading-errors");
            at = steps.size();
            MC.stop();
        });
        act("the switch", () -> {
            final boolean on = config("CASTLE"), wanted = !PART.equals("off") && !PART.startsWith("page");
            fact("the switch is as this start wants it", on == wanted, on ? "on" : "off");
            // whatever came after would say nothing about Wicket
            if (on != wanted) { at = steps.size(); MC.stop(); }
            // the parts that want one asleep say so themselves
            keep("NEVER");
        });
        ticks(2);
    }

    /** Nothing is pressed: the player has to come in by themselves, and is in the hall with their own hands once the flight is over. */
    void in(String when) {
        standsIn(when);
        flown(when);
    }

    /** The eye's way in lies over the castle as a screen. Before it ends nobody can move or look. */
    void flown(String when) {
        until("the flight is over, " + when, 60, () -> inside());
        ticks(5);
    }

    /** They stand in the hall, whether the eye is still on its way or not. */
    void standsIn(String when) {
        final boolean[] stood = {false};
        until("in the room, " + when, 420, () -> {
            if (ACCEPT && process() != null && process() != real) WicketLook.put("pid.txt", String.valueOf((real = process()).pid()));
            if (castle.state() == Castle.State.FAILED) throw new IllegalStateException("the castle failed: " + castle.why());
            if (!stood[0] && castle.state() == Castle.State.STANDS) { stood[0] = true; line("stands", "when", when, "beganMs", ACCEPT ? System.currentTimeMillis() - real.info().startInstant().map(java.time.Instant::toEpochMilli).orElse(0L) : 0L); }
            if (onTheWay() && drawnOver == 0) shot("way-" + when.replace(' ', '-'));
            if (onTheWay()) drawnOver++;
            return here() && MC.player.getY() > 100;
        });
        // the player is there before the room is: how long do they see nothing but sky?
        final long[] since = {0};
        add("the room shows", () -> {
            if (since[0] == 0) { since[0] = System.nanoTime(); line("in", "when", when, "ms", System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime()); }
            final long ms = (System.nanoTime() - since[0]) / 1_000_000;
            final boolean shows = here() && !MC.level.getBlockState(MC.player.blockPosition().below()).isAir();
            if (!shows && ms < 40_000) return false;
            fact("in by themselves, " + when + ": the room shows, and no title was seen", shows && titles == 0, "after " + ms + " ms; " + seen);
            return true;
        });
        ticks(20);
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

    // ---------------------------------------------------------------- looking

    private Process process() { try { return (Process) get(Castle.class, castle, "process"); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }
    boolean ended() { return ACCEPT ? !real.isAlive() : lent.process.ended; }
    /** It starts or stands, whichever process it is by now. Its folder is made ready before there is one. */
    private boolean goesOn() { return (castle.state() == Castle.State.STARTING || castle.state() == Castle.State.STANDS) && (ACCEPT ? process() == null || process().isAlive() : !lent.process.ended); }

    private static boolean here() { return MC.level != null && MC.player != null && (MC.screen == null || is("Arrival")); }
    private static boolean inside() { return MC.level != null && MC.player != null && MC.screen == null; }
    static void title() { MC.setScreen(new TitleScreen()); }
    static boolean is(String name) { return MC.screen != null && MC.screen.getClass().getSimpleName().equals(name); }
    static boolean onTerms() { return is("TermsScreen"); }
    private static boolean onWaking() { return is("WakingScreen"); }
    static boolean onMenu() { return is("CastleMenu"); }
    private static boolean onTheWay() { return is("ConnectScreen") || is("ReceivingLevelScreen"); }
    private static void small(boolean small) { if (small) MC.getWindow().setWindowed(640, 480); else MC.getWindow().setWindowed(1280, 720); }
    private Progress mine;
    void clear() { titles = 0; drawnOver = 0; seen.clear(); }
    private String words() { return reason() == null ? "no words" : reason().getMessage().getString(); }
    static void press(String key) {
        AbstractWidget w = wicket(key);
        if (!(w instanceof AbstractButton b)) throw new IllegalStateException("no button " + key + " on " + MC.screen);
        b.onPress();
    }

    private static AbstractWidget wicket(String start) {
        if (MC.screen == null) return null;
        for (GuiEventListener g : MC.screen.children())
            if (g instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents c && c.getKey().startsWith(start)) return w;
        return null;
    }
    private static AbstractWidget reason() { return wicket("wicket.why."); }
    static Button button() { return (Button) wicket("wicket.button"); }

    /** Wicket keeps its castle to itself: what its screens call leads to it. */
    private void findCastle(Object screen) {
        String name = screen == null ? "" : screen.getClass().getSimpleName();
        if (castle != null || !(name.equals("TermsScreen") || name.equals("WakingScreen"))) return;
        try {
            Object call = get(screen.getClass(), screen, name.equals("TermsScreen") ? "yes" : "skip");
            for (Field f : call.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object o = f.get(call);
                if (o == null || !o.getClass().getSimpleName().equals("WicketClient")) continue;
                client = o;
                castle = (Castle) get(o.getClass(), o, "castle");
                // Wicket's own server brings its progress along, and a lent one has none
                Field own = o.getClass().getDeclaredField("progress");
                own.setAccessible(true);
                if (own.get(o) != null) continue;
                Progress p = new Progress(castleDir);
                p.begin(net.minecraft.Util.getMillis());
                own.set(o, p);
                mine = p;
            }
            if (castle == null) throw new IllegalStateException("the screen leads to no WicketClient");
        } catch (ReflectiveOperationException | java.io.IOException x) { throw new IllegalStateException(x); }
    }
    /** What Wicket's own server says once it stands, for a lent one: the last window waits for it. */
    void stands() {
        if (mine == null || castle.state() != Castle.State.STANDS) return;
        try { mine.stands(net.minecraft.Util.getMillis()); } catch (java.io.IOException x) { throw new IllegalStateException(x); }
        mine = null;
    }
    /** The picture that the player saw until they were in. */
    Object picture() { try { return get(client.getClass(), client, "waking"); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } }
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
    static boolean config(String name) {
        try { return (Boolean) ((ModConfigSpec.ConfigValue<?>) get(Class.forName("dev.acemagex.wicket.client.WicketConfig"), null, name)).get(); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    /** What becomes of the castle while the player is in a world: AUTOMATIC, ALWAYS or NEVER. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void keep(String how) {
        try { config("KEEP", Enum.valueOf((Class) Class.forName("dev.acemagex.wicket.client.WicketConfig$Keep"), how)); } catch (ClassNotFoundException x) { throw new IllegalStateException(x); }
    }
    /** Whether this screen was opened since the last look. */
    boolean saw(String screen) { return seen.contains(screen); }
    /** In memory alone: nothing is saved. */
    @SuppressWarnings("unchecked")
    static <T> void config(String name, T value) {
        try { ((ModConfigSpec.ConfigValue<T>) get(Class.forName("dev.acemagex.wicket.client.WicketConfig"), null, name)).set(value); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static long javas() { return ProcessHandle.current().children().filter(p -> p.info().command().orElse("").toLowerCase().contains("java")).count(); }
    /** The way a real key goes. */
    static void key(int k) {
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

    /** Nanoseconds that the trial itself has taken from the game's pictures so far. No player waits for them, so no figure may hold them. */
    static long ownTime;

    static void own(Runnable r) {
        long from = System.nanoTime();
        try { r.run(); } finally { ownTime += System.nanoTime() - from; }
    }

    static void shot(String name) { own(() -> write(name)); }

    private static void write(String name) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            Files.createDirectories(OUT.resolve("shots"));
            i.writeToFile(OUT.resolve("shots").resolve(name + ".png"));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** How bright the middle of the picture is, of 255: from where the player comes in, the great door fills it. */
    static double light() {
        double[] l = {0};
        own(() -> l[0] = brightness());
        return l[0];
    }

    private static double brightness() {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            long sum = 0, n = 0;
            for (int x = i.getWidth() * 42 / 100; x < i.getWidth() * 58 / 100; x += 3) for (int y = i.getHeight() * 32 / 100; y < i.getHeight() * 65 / 100; y += 3) {
                int c = i.getPixelRGBA(x, y);
                sum += (c & 255) + (c >> 8 & 255) + (c >> 16 & 255);
                n += 3;
            }
            return (double) sum / n;
        }
    }

    // ---------------------------------------------------------------- playing

    private void add(String name, BooleanSupplier s) { steps.add(new Step(section, name, s)); }
    void act(String name, Runnable r) { add(name, () -> { r.run(); return true; }); }
    void ticks(int n) { add("wait " + n, () -> waited >= n); }
    void until(String name, int seconds, BooleanSupplier s) {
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

    static void fact(String name, boolean ok, Object detail) { line("fact", "name", name, "ok", ok, "detail", String.valueOf(detail)); }
    static void line(String kind, Object... pairs) {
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
