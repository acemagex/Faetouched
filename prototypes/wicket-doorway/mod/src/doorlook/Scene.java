package doorlook;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.doorway.Doorstep;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Wall;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Progress;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** The trial, played by itself in sections: one that fails is left for the next. README.md says what each shows. */
public final class Scene {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Gson GSON = new Gson();
    private static final Path OUT = Path.of("doorlook");
    private static final String[] NAMES = {"Hill of Larks", "Rain on the Moor", "The Very Long Road Down to the Lighthouse by the Sea", "Oakhollow", "Nine Wells", "Second Page", "Brambles"};
    /** Which of the two plays: the door, or what lies behind an open screen while JourneyMap is there. */
    private static final boolean MENUS = "menus".equals(System.getenv("DOORLOOK_PART"));
    public static boolean uncovered;
    private record Step(int section, String name, BooleanSupplier run) {}

    private final List<Step> steps = new ArrayList<>();
    private final Path castleDir = Folder.of(MC.gameDirectory.toPath().toAbsolutePath().normalize());
    private int section, at, waited;
    private Castle castle;
    private StandIn other;
    private long lastFrame;
    private final List<Long> frames = new ArrayList<>();
    private int wanted;

    static void listen(IEventBus bus) {
        Scene s = new Scene();
        if (DoorLook.STAND_IN) {
            s.other = new StandIn();
            boolean door = Doorstep.listen(bus, s.other);
            fact("the doorway finds all it needs of the game and of Immersive Portals", door, door);
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, s::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, e -> s.frame());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> s.findCastle(e.getNewScreen()));
    }

    private Scene() {
        toTheTitle();
        if (!MENUS) saves();
        intoTheCastle();
        if (MENUS) menus();
        else {
            shut();
            words();
            loading();
            open();
            closing();
            pages();
            servers();
            frames();
            noWay();
        }
        section++;
        act("quit", () -> { line("end"); MC.stop(); });
    }

    // ---------------------------------------------------------------- before the castle

    private void toTheTitle() {
        until("the first screen", 180, () -> is("TermsScreen"));
        // Escape says neither yes nor no to Minecraft's terms, and no other key is pressed here
        act("leave the terms", () -> key(256));
        until("the title", 20, () -> MC.screen instanceof TitleScreen);
    }

    /** One world with land, a wall right behind the place where its player stands, and copies of it with names and pictures. */
    private void saves() {
        act("make the save", () -> {
            LevelSettings s = new LevelSettings("source", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("source", s, new WorldOptions(4242, true, false), WorldPresets::createNormalWorldDimensions, MC.screen);
        });
        until("in the save", 240, () -> MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && !MC.getSingleplayerServer().getPlayerList().getPlayers().isEmpty() && MC.screen == null);
        ticks(60);
        for (String c : new String[] {
                "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "weather clear", "time set 3000", "tp @s 0.5 150 0.5",
                "execute positioned over motion_blocking_no_leaves run tp @s ~ ~1 ~ 37 0"}) command(c);
        ticks(100);
        for (String c : new String[] {"fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 polished_andesite", "fill ~-7 ~ ~-3 ~3 ~5 ~9 air", "fill ~-3 ~ ~-3 ~4 ~4 ~-2 magenta_concrete", "fill ~-5 ~-6 ~6 ~-5 ~4 ~6 gold_block", "kill @e[type=!player]"}) command(c);
        ticks(60);
        act("leave", () -> { MC.level.disconnect(); MC.disconnect(new TitleScreen()); });
        ticks(20);
        act("copies and servers", () -> {
            try {
                for (int i = 0; i < NAMES.length; i++) {
                    copy(Path.of("saves/source"), Path.of("saves/w" + i));
                    try (var a = MC.getLevelSource().createAccess("w" + i)) { a.renameLevel(NAMES[i]); }
                    if (i != 3) paint(Path.of("saves/w" + i + "/icon.png"), i); else Files.deleteIfExists(Path.of("saves/w3/icon.png"));
                }
            } catch (IOException x) { throw new IllegalStateException(x); }
            ServerList l = new ServerList(MC);
            l.load();
            l.add(new ServerData("Nobody home", "127.0.0.1:1", ServerData.Type.OTHER), false);
            l.add(new ServerData("mist", "127.0.0.1:2", ServerData.Type.OTHER), false);
            l.save();
        });
    }

    private void intoTheCastle() {
        act("lend a server", () -> {
            try {
                Numbers.Game numbers = Numbers.ofTheGame();
                Files.createDirectories(castleDir);
                Numbers.give(castleDir, numbers);
                Room.notReady(castleDir);
            } catch (IOException x) { throw new IllegalStateException(x); }
            castle.begin(new Lent(castleDir));
            MC.setScreen(new TitleScreen());
        });
        until("in the castle", 300, this::inside);
        ticks(60);
        act("no yes", () -> fact("no yes was given to Minecraft's terms by anything in this run", !Files.exists(castleDir.resolve("eula.txt")), ""));
        if (DoorLook.STAND_IN) act("two sessions", () -> fact("the game can hold a second session", other.twoSessions(), ""));
    }

    // ---------------------------------------------------------------- the sections

    private void menus() {
        section++;
        // JourneyMap begins to draw a while after the player came in
        ticks(200);
        shot("0-room");
        act("the castle's menu", () -> key(256));
        until("it is open", 5, () -> is("CastleMenu"));
        // it comes up slowly
        ticks(60);
        both("0-menu");
        act("close it", () -> MC.screen.onClose());
        ticks(10);
        for (String mod : new String[] {"sodium", "immersive_portals_core", "journeymap"}) {
            act("settings of " + mod, () -> {
                var c = ModList.get().getModContainerById(mod).orElseThrow();
                IConfigScreenFactory.getForMod(c.getModInfo()).ifPresentOrElse(f -> MC.setScreen(f.createScreen(c, null)), () -> DoorLook.LOG.info("{} has no screen of settings", mod));
            });
            ticks(20);
            act("pictures of it", () -> { if (MC.screen != null) DoorLook.LOG.info("{} opens {}", mod, MC.screen.getClass().getName()); });
            both("0-" + mod);
            act("close it", () -> MC.setScreen(null));
            ticks(10);
        }
        shot("0-room-again");
    }

    private void both(String name) {
        shot(name);
        act("without the cover", () -> uncovered = true);
        ticks(3);
        shot(name + "-uncovered");
        act("with it again", () -> uncovered = false);
        ticks(3);
    }

    private void shut() {
        section++;
        shot("1-shut");
        spot(0.5, -0.6, 180, 0);
        ticks(20);
        act("stand in the dark door", () -> fact("shut: standing in it leads nowhere", inside() && other.crossings == 0, other.crossings));
        shot("1-in-the-dark");
        spot(0.5, 4.5, 180, 0);
    }

    private void words() {
        section++;
        look("a world", () -> Wall.WORLDS.picture(0));
        shot("2-words-first");
        look("the longest name", () -> Wall.WORLDS.picture(2));
        shot("2-words-longest");
        look("the empty frame", () -> Wall.WORLDS.picture(Wall.WORLDS.empty()));
        shot("2-words-empty");
        spot(-3, 1.6, 180, 0);
        look("a world from near by", () -> Wall.WORLDS.picture(1));
        shot("2-words-near");
        spot(0.5, 4.5, 180, 0);
    }

    private void loading() {
        section++;
        // within reach of the wall: only there does the game say "click" again and again while a button is down
        spot(-1.5, 2.6, 180, 0);
        look("the first world", () -> Wall.WORLDS.picture(0));
        takeTheMouse();
        act("press", () -> press(true));
        ticks(20);
        act("let go", () -> { press(false); fact("a click on the first picture chooses that world, and a held button chooses once", new Beyond.Save("w0").equals(chosen()), chosen()); });
        spot(0.5, 4.5, 180, 0);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        int[] n = {0};
        add("until ready", () -> {
            if (waited % 12 == 0 && n[0] < 14) picture(String.format(Locale.ROOT, "3-loading-%02d", n[0]++));
            if (stage() == Beyond.Stage.FAILED) throw new IllegalStateException("failed: " + other.state());
            if (waited > 90 * 20) throw new IllegalStateException("not ready after 90 s: " + other.state());
            return stage() == Beyond.Stage.READY;
        });
        for (int i = 0; i < 6; i++) { shot("4-opens-" + i); ticks(6); }
        ticks(30);
    }

    private void open() {
        section++;
        act("the wall is there", () -> {
            Beyond.View v = other.view();
            BlockPos p = v.player().blockPosition();
            int walls = 0;
            for (BlockPos b : BlockPos.betweenClosed(p.offset(-4, 0, -4), p.offset(5, 5, 0))) if (v.level().getBlockState(b).is(Blocks.MAGENTA_CONCRETE)) walls++;
            fact("a magenta wall stands between the eye and the door over there", walls > 50, walls + " blocks");
        });
        view("5-far", 0.5, 4.5, 180, 0);
        view("5-farther", 0.5, 8.5, 180, 0);
        view("5-from-the-right", 3.1, 3, 135, 0);
        view("5-from-the-left", -2.1, 3, 225, 0);
        view("5-near", 0.5, 1.2, 180, 0);
        view("5-slanting", 0.9, 0.7, 205, -20);
        view("5-along-the-wall", 3.6, 0.6, 100, 0);
        spot(0.5, 4.5, 180, 0);
        act("not crossed yet", () -> fact("open: looking at it leads nowhere", other.crossings == 0, other.crossings));
        spot(0.5, -0.6, 180, 0);
        ticks(10);
        act("step in", () -> fact("open: standing in it asks for the crossing, once", other.crossings == 1, other.crossings));
        shot("5-in-the-door");
        spot(0.5, 4.5, 180, 0);
    }

    private void closing() {
        section++;
        look("the chosen world", () -> Wall.WORLDS.picture(0));
        shot("6-chosen");
        click();
        act("given up", () -> fact("a click on the chosen picture gives it up", chosen() == null, chosen()));
        for (int i = 0; i < 3; i++) { shot("6-closes-" + i); ticks(6); }
        until("closed", 60, () -> other.closed());
        ticks(20);
        // the pictures are read anew behind the game's screens; the world that was just open must still hang there
        act("menu", () -> key(256));
        ticks(10);
        act("and back", () -> { if (MC.screen != null) MC.screen.onClose(); });
        ticks(40);
        act("look about", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(3);
        shot("6-shut-again");
    }

    private void pages() {
        section++;
        look("the arrow", () -> Wall.WORLDS.arrow(true));
        shot("7-arrow");
        click();
        ticks(5);
        shot("7-second-page");
        look("the first there", () -> Wall.WORLDS.picture(0));
        click();
        act("chosen", () -> fact("the arrow leads to the second page: its first picture is the sixth world", new Beyond.Save("w5").equals(chosen()), chosen()));
        ticks(10);
        click();
        act("given up at once", () -> fact("a world is given up while its server starts", chosen() == null, chosen()));
        until("closed", 90, () -> other.closed());
        act("wheel back", () -> wheel(1));
        ticks(3);
        click();
        act("chosen", () -> fact("the wheel leads back to the first page", new Beyond.Save("w0").equals(chosen()), chosen()));
        ticks(5);
        click();
        until("closed", 90, () -> other.closed());
        look("the empty frame", () -> Wall.WORLDS.picture(Wall.WORLDS.empty()));
        click();
        until("the game's screen for a new world", 60, () -> is("CreateWorldScreen"));
        ticks(10);
        shot("7-new-world");
        act("leave it", () -> MC.screen.onClose());
        ticks(10);
        act("back", () -> fact("the empty frame opens the game's screen for a new world, and leaving it leads back into the room", inside(), MC.screen));
    }

    private void servers() {
        section++;
        look("the empty frame", () -> Wall.SERVERS.picture(Wall.SERVERS.empty()));
        click();
        ticks(5);
        act("a new server", () -> {
            if (!is("EditServerScreen")) throw new IllegalStateException("not the game's screen for a new server: " + MC.screen);
            try {
                int port = Room.ready(castleDir).orElseThrow();
                ((EditBox) get("nameEdit")).setValue("The castle itself");
                ((EditBox) get("ipEdit")).setValue("127.0.0.1:" + port);
            } catch (IOException | ReflectiveOperationException x) { throw new IllegalStateException(x); }
        });
        ticks(3);
        shot("8-new-server");
        act("done", () -> button("addServer.add").onPress());
        ticks(10);
        act("written down", () -> {
            ServerList l = new ServerList(MC);
            l.load();
            fact("the empty frame for servers: the game's screen writes the new one down, and leads back into the room", inside() && l.size() == 3 && l.get(2).name.equals("The castle itself"), l.size() + ", " + MC.screen);
        });
        look("the new one", () -> Wall.SERVERS.picture(2));
        ticks(80);
        shot("8-words-answers");
        look("nobody home", () -> Wall.SERVERS.picture(0));
        ticks(20);
        shot("8-words-unreachable");
        click();
        act("chosen", () -> fact("a click chooses a server", chosen() instanceof Beyond.Server s && s.data().name.equals("Nobody home"), chosen()));
        until("it failed", 10, () -> stage() == Beyond.Stage.FAILED);
        ticks(10);
        shot("8-failed");
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(3);
        shot("8-failed-door");
        look("mist", () -> Wall.SERVERS.picture(1));
        click();
        until("ready", 10, () -> stage() == Beyond.Stage.READY);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(50);
        shot("8-mist");
        act("give it up", () -> other.cancel());
        ticks(20);
    }

    /** What the door costs: the time from one picture to the next, with nothing beside the castle, with a world in view and with one behind the back. */
    private void frames() {
        section++;
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(40);
        time("the castle alone", 400);
        act("choose", () -> other.choose(new Beyond.Save("w1")));
        until("ready", 90, () -> stage() == Beyond.Stage.READY);
        ticks(100);
        time("a world in view", 400);
        spot(0.5, 4.5, 0, 0);
        ticks(20);
        time("a world behind the back", 400);
        spot(0.5, 4.5, 180, 0);
        act("give it up", () -> other.cancel());
        until("closed", 60, () -> other.closed());
        ticks(60);
        time("the castle alone, afterwards", 400);
    }

    private void noWay() {
        section++;
        act("no way", () -> other.noWay = Component.literal("The door stays shut today: too little memory is free"));
        look("a world", () -> Wall.WORLDS.picture(0));
        shot("9-no-way");
    }

    // ---------------------------------------------------------------- hands and eyes

    private boolean inside() { return MC.level != null && MC.player != null && MC.screen == null && MC.getSingleplayerServer() == null; }
    private Beyond.Stage stage() { return other.state().stage(); }
    private Beyond.Choice chosen() { return other.state().choice(); }
    private static boolean is(String name) { return MC.screen != null && MC.screen.getClass().getSimpleName().equals(name); }

    /** Put there by the server: moved by the game alone it would be set back. */
    private void spot(double x, double z, float yaw, float pitch) {
        act("spot " + x + " " + z, () -> MC.player.connection.sendCommand(String.format(Locale.ROOT, "doorspot %.2f %.2f %.1f %.1f", x, z, yaw, pitch)));
        ticks(12);
        act("there", () -> { if (Math.hypot(MC.player.getX() - x, MC.player.getZ() - z) > 0.05) throw new IllegalStateException("stands at " + MC.player.position()); });
    }
    private static void aim(Vec3 p) {
        Vec3 d = p.subtract(MC.player.getEyePosition());
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        MC.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
        MC.player.yRotO = MC.player.getYRot();
        MC.player.xRotO = MC.player.getXRot();
    }
    private void look(String what, java.util.function.Supplier<Vec3> p) {
        act("look at " + what, () -> aim(p.get()));
        ticks(4);
    }
    /** The way a real button goes: what a mod hears of it doesn't depend on which event it listens for. */
    private static void press(boolean down) { mouse("onPress", new Class<?>[] {long.class, int.class, int.class, int.class}, MC.getWindow().getWindow(), 0, down ? 1 : 0, 0); }
    /** The game takes the mouse only in a window that is in front, and ignores a click until a tick after that. */
    private void takeTheMouse() {
        act("take the mouse", () -> { MC.setWindowActive(true); if (MC.screen == null) MC.mouseHandler.grabMouse(); });
        ticks(3);
    }
    private void click() {
        takeTheMouse();
        act("press", () -> press(true));
        ticks(2);
        act("let go", () -> press(false));
        ticks(2);
    }
    private static void wheel(double by) { mouse("onScroll", new Class<?>[] {long.class, double.class, double.class}, MC.getWindow().getWindow(), 0D, by); }
    private static void mouse(String name, Class<?>[] types, Object... with) {
        try {
            Method m = MouseHandler.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            m.invoke(MC.mouseHandler, with);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    /** The way a real key goes. */
    private static void key(int k) { for (int action : new int[] {1, 0}) MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), k, 0, action, 0); }
    private static Object get(String field) throws ReflectiveOperationException {
        Field f = MC.screen.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(MC.screen);
    }
    private static Button button(String key) {
        for (GuiEventListener g : MC.screen.children()) if (g instanceof Button b && ((AbstractWidget) b).getMessage().equals(Component.translatable(key))) return b;
        throw new IllegalStateException("no button " + key + " on " + MC.screen);
    }

    /** Wicket keeps its castle to itself: what its page with the terms calls leads to it. */
    private void findCastle(Object screen) {
        if (castle != null || screen == null || !screen.getClass().getSimpleName().equals("TermsScreen")) return;
        try {
            Field yes = screen.getClass().getDeclaredField("yes");
            yes.setAccessible(true);
            Object call = yes.get(screen);
            for (Field f : call.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object o = f.get(call);
                if (o == null || !o.getClass().getSimpleName().equals("WicketClient")) continue;
                Field c = o.getClass().getDeclaredField("castle");
                c.setAccessible(true);
                castle = (Castle) c.get(o);
                // Wicket's own server brings its progress along, and a lent one has none
                Progress p = new Progress(castleDir);
                p.begin(Util.getMillis());
                Field f2 = o.getClass().getDeclaredField("progress");
                f2.setAccessible(true);
                f2.set(o, p);
            }
            if (castle == null) throw new IllegalStateException("the page leads to no WicketClient");
        } catch (ReflectiveOperationException | IOException x) { throw new IllegalStateException(x); }
    }

    private void command(String c) {
        act("/" + c, () -> {
            var s = MC.getSingleplayerServer();
            s.execute(() -> { var p = s.getPlayerList().getPlayers().get(0); s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c); });
        });
        ticks(2);
    }
    private static void copy(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException { Files.createDirectories(to.resolve(from.relativize(d))); return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException { if (!f.endsWith("session.lock")) Files.copy(f, to.resolve(from.relativize(f))); return FileVisitResult.CONTINUE; }
        });
    }
    /** A hill under a sky, each in other colours; none of them is the wall's magenta. */
    private static void paint(Path to, int n) throws IOException {
        int[][] sky = {{120, 170, 220}, {110, 120, 130}, {240, 190, 120}, {0, 0, 0}, {40, 60, 110}, {200, 220, 230}, {90, 150, 140}}, ground = {{90, 140, 60}, {80, 90, 70}, {150, 110, 70}, {0, 0, 0}, {60, 80, 60}, {230, 235, 240}, {60, 110, 50}};
        try (NativeImage i = new NativeImage(64, 64, false)) {
            for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
                int[] c = y > 38 + 9 * Math.sin(x * 0.09 + n) ? ground[n] : sky[n];
                i.setPixelRGBA(x, y, 0xFF000000 | c[2] << 16 | c[1] << 8 | c[0]);
            }
            i.writeToFile(to);
        }
    }

    // ---------------------------------------------------------------- pictures and times

    private void shot(String name) { act("picture " + name, () -> picture(name)); }
    private static void picture(String name) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            Files.createDirectories(OUT.resolve("shots"));
            i.writeToFile(OUT.resolve("shots").resolve(name + ".png"));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** The door from another place, and that nothing of what lies before its plane over there is seen. */
    private void view(String name, double x, double z, float yaw, float pitch) {
        spot(x, z, yaw, pitch);
        act("look at " + name, () -> {
            picture(name);
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                int magenta = 0;
                Set<Integer> colours = new HashSet<>();
                for (int px = 0; px < i.getWidth(); px++) for (int py = 0; py < i.getHeight(); py++) {
                    int p = i.getPixelRGBA(px, py), r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
                    if (r > 70 && b > 60 && Math.abs(r - b) < 45 && g < 0.5 * Math.min(r, b)) magenta++;
                    if (Math.abs(px - i.getWidth() / 2) < 60 && Math.abs(py - i.getHeight() / 2) < 60) colours.add(p);
                }
                fact(name + ": nothing before the door's plane is seen", magenta < 20, magenta + " points of magenta, " + colours.size() + " colours in the middle");
            }
        });
    }

    private void frame() {
        long now = System.nanoTime();
        if (wanted > 0 && lastFrame != 0) { frames.add(now - lastFrame); wanted--; }
        lastFrame = now;
    }
    private void time(String what, int n) {
        act("time " + what, () -> { frames.clear(); wanted = n; });
        until("timed", 60, () -> wanted == 0);
        act("times", () -> {
            List<Long> l = new ArrayList<>(frames);
            l.sort(null);
            line("frames", "what", what, "medianMs", l.get(l.size() / 2) / 1e6, "p95Ms", l.get(l.size() * 95 / 100) / 1e6);
        });
    }

    // ---------------------------------------------------------------- playing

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
        if (waited == 0) DoorLook.LOG.info("STEP {} {}", at, s.name);
        try {
            if (s.run.getAsBoolean()) { at++; waited = 0; } else waited++;
        } catch (Throwable t) {
            DoorLook.LOG.error("STEP FAILED {}", s.name, t);
            fact("step \"" + s.name + "\"", false, t);
            try { picture("failed-" + at); } catch (RuntimeException x) { DoorLook.LOG.error("no picture", x); }
            // without the castle there is nothing to look at
            while (at < steps.size() && (steps.get(at).section == s.section || s.section == 0)) at++;
            waited = 0;
            press(false);
            if (at >= steps.size()) MC.stop();
        }
    }

    static void fact(String name, boolean ok, Object detail) { line("fact", "name", name, "ok", ok, "detail", String.valueOf(detail)); }
    private static void line(String kind, Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], pairs[i + 1]);
        String s = GSON.toJson(m);
        DoorLook.LOG.info("{}", s);
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve("results.jsonl"), s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
}
