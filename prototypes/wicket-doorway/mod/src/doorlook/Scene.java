package doorlook;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.newworld.Land;
import dev.acemagex.wicket.client.newworld.Making;
import dev.acemagex.wicket.client.newworld.Typing;
import dev.acemagex.wicket.door.Word;
import dev.acemagex.wicket.doorway.Bloom;
import dev.acemagex.wicket.doorway.Board;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Opening;
import dev.acemagex.wicket.doorway.Stand;
import dev.acemagex.wicket.doorway.Wheel;
import dev.acemagex.wicket.doorway.Wish;
import dev.acemagex.wicket.room.Numbers;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Folder;
import dev.acemagex.wicket.start.Progress;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/** The trial, played by itself in sections: one that fails is left for the next. README.md says what each shows. */
public final class Scene {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Gson GSON = new Gson();
    private static final Path OUT = Path.of("doorlook");
    private static final String DOOR = "dev.acemagex.wicket.client.door.";
    private static final String[] NAMES = {"Hill of Larks", "Rain on the Moor", "The Very Long Road Down to the Lighthouse by the Sea", "Oakhollow", "Nine Wells", "Second Page", "Brambles"};
    /** The one that was played last. */
    private static final int LAST = 5;
    /** On the wheel: those, the one they are copies of, and a damaged one. */
    private static final int WORLDS = NAMES.length + 2;
    /** Which one plays: the door, what lies behind an open screen while JourneyMap is there, or how the door looks with a shader pack. */
    private static final boolean MENUS = "menus".equals(System.getenv("DOORLOOK_PART")), STEP = "step".equals(System.getenv("DOORLOOK_PART")), SHADERS = "shaders".equals(System.getenv("DOORLOOK_PART")), NEW = "new".equals(System.getenv("DOORLOOK_PART")), LAND = "land".equals(System.getenv("DOORLOOK_PART")), GOLD = "gold".equals(System.getenv("DOORLOOK_PART")), LEFT_ONE = "left".equals(System.getenv("DOORLOOK_PART")), STARS = String.valueOf(System.getenv("DOORLOOK_PART")).startsWith("stars"), FREE = String.valueOf(System.getenv("DOORLOOK_PART")).startsWith("free"), OTHERS = String.valueOf(System.getenv("DOORLOOK_PART")).startsWith("others"), ALONE = String.valueOf(System.getenv("DOORLOOK_PART")).startsWith("others-alone");
    /** One picture of a film to the next, in the game's own time. */
    private static final long FRAME = 20_000_000;
    private static final int LEFT = 0, RIGHT = 1;

    /** Told by the mixins: Wicket's two orbs, and how often the menu's click was heard. */
    public static Object orbs;
    public static int clicks;
    public static boolean uncovered;
    /** The planted fault: nothing of the door, the orbs and the wheels is drawn. */
    public static boolean undrawn, unlaid;
    /** What the door was last told by hand. */
    public static Beyond.State said;
    /** More of them: the orbs have an edge, a wheel doesn't turn to its reader, no picture has gold about it, that gold stands still, and the way to the world played last does nothing. */
    public static boolean hard, unturned, ungilded, still, numb;
    /** And of the hand: what it holds slides, the view is locked while the right button is down, and the arm hangs still. */
    public static boolean loose, stiff, limp;
    /** And of the drawing: all of one kind is drawn at once, and with the menus goes whatever the castle still has to draw. */
    public static boolean gathered, theirs;
    /** And of the land beyond: where the plane of the door runs through rock one looks into it. */
    public static boolean hollow;
    /** Said in the place of Wicket's other half: whether the player has come out of the world behind the door. And told by the mixins: how often that land had faded, and the way in for each picture of it. */
    public static Beyond.Left leaving = Beyond.Left.NO;
    public static boolean stepsBack, near;
    public static int nears;
    public static int faded;
    /** And the doors that stand in the world the player is in. With null it is as Wicket says. */
    public static List<Beyond.Standing> doors = List.of();
    public static Doorway.Arrival wayIn;
    /** So far the one who waits is carried with each tick, in the game's own copy of them: the server's is not asked meanwhile. */
    public static Vec3 carried;
    /** Told by a mixin: how often the arm was told to swing. */
    public static int swings;

    /** A press of a button on a part of the menus, and how often the arm swung until it was let go. */
    private record Punch(Stand.Kind on, int button, int swings) {}
    private static final List<Punch> punches = new ArrayList<>();
    private static Stand.Kind pressed;

    private record Step(int section, String name, BooleanSupplier run) {}

    private final List<Step> steps = new ArrayList<>();
    private final Path castleDir = Folder.of(MC.gameDirectory.toPath().toAbsolutePath().normalize());
    private final Beyond door = (Beyond) of("Choosing", "IT");
    private int section, at, waited, outlines;
    private Castle castle;
    private long lastFrame;
    private final List<Long> frames = new ArrayList<>();
    /** Pages that were on the screen in a picture since a new world was asked for, once somebody watches for them. */
    private boolean watched;
    /** Nothing of the game's own lies over the picture. */
    private static boolean bare;
    private final Set<String> pages = new HashSet<>();
    private int wanted;
    private Film film;
    /** Where the player stood in the castle for the picture of the door, and where they were last in the world that is seen in it. */
    private Vec3 stood, came;
    private float cameYaw;

    /** When the game last went through a tick, in ns; 0 before the first one. */
    private static volatile long beat;

    /** A game that hangs says where, and ends: otherwise it would hold the whole computer until its time is up, and leave nothing to read. */
    private static void watch() {
        Thread t = new Thread(() -> {
            while (true) {
                try { Thread.sleep(5000); } catch (InterruptedException x) { return; }
                long b = beat;
                if (b == 0 || System.nanoTime() - b < 180_000_000_000L) continue;
                fact("the game goes on", false, "no tick for 180 s");
                Thread.getAllStackTraces().forEach((who, stack) -> {
                    if (!who.getName().matches("Render thread|main|Server thread.*")) return;
                    DoorLook.LOG.error("HANGS {} ({})", who.getName(), who.getState());
                    for (StackTraceElement at : stack) DoorLook.LOG.error("    {}", at);
                });
                Runtime.getRuntime().halt(3);
            }
        }, "doorlook watch");
        t.setDaemon(true);
        t.start();
    }

    static void listen(IEventBus bus) {
        Scene s = new Scene();
        Util.timeSource = Scene::now;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, s::tick);
        watch();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, e -> s.frame());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> s.framed());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, e -> s.findCastle(e.getNewScreen()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CalculatePlayerTurnEvent.class, e -> { if (stiff && MC.options.keyUse.isDown()) e.setMouseSensitivity(-(double) 0.2F / 0.6F); });
        // one that somebody called off doesn't come here
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderHighlightEvent.Block.class, e -> s.outlines++);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderGuiEvent.Pre.class, e -> { if (bare) e.setCanceled(true); });
    }

    private Scene() {
        toTheTitle();
        if (!MENUS) saves();
        if (!ALONE) intoTheCastle();
        if (MENUS) menus();
        else if (STEP) step();
        else if (NEW) newWorlds();
        else if (LAND) lands();
        else if (LEFT_ONE) {
            carried();
            leaves();
            falls();
        }
        else if (FREE) {
            // with the pack's shaders they are made while the first pictures are drawn
            ticks(100);
            inATunnel();
            through();
            free();
        }
        else if (ALONE) {
            withoutACastle();
            others();
        }
        else if (OTHERS) {
            ticks(100);
            through();
            others();
            onAServer();
        }
        else if (STARS) {
            ticks(100);
            stars();
        }
        else if (SHADERS) shaders();
        else if (GOLD) {
            // the pack's shaders are made while the first pictures are drawn
            ticks(100);
            gold();
            act("without shaders", () -> shaders(false));
            ticks(80);
            stays();
        }
        else {
            shut();
            hovered();
            rim("02");
            opened();
            turned();
            held();
            arm("04");
            flicked();
            arrows();
            clicked();
            playedLast();
            gold();
            loaded();
            seen();
            changed();
            minus();
            closed();
            theServers();
            plus();
            punched();
            words();
            frames();
            step();
            toAServer();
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
                "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "gamerule doDaylightCycle false", "weather clear", "time set 3000", "tp @s 0.5 150 0.5",
                "execute positioned over motion_blocking_no_leaves run tp @s ~ ~1 ~ 37 0"}) command(c);
        ticks(100);
        for (String c : new String[] {"fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 polished_andesite", "fill ~-9 ~ ~-9 ~9 ~5 ~9 air", "fill ~-3 ~ ~-3 ~4 ~4 ~-2 magenta_concrete", "fill ~-5 ~-6 ~6 ~-5 ~4 ~6 gold_block", "kill @e[type=!player]",
                // before the door as well, but not part of the land
                "setblock ~ ~2 ~-1 magenta_shulker_box", "summon sheep ~ ~ ~-1.4 {Color:2b,NoAI:1b,Silent:1b,Invulnerable:1b}"}) command(c);
        ticks(60);
        act("leave", () -> { MC.level.disconnect(); MC.disconnect(new TitleScreen()); });
        ticks(20);
        act("copies and servers", () -> {
            try {
                for (int i = 0; i < NAMES.length; i++) {
                    copy(Path.of("saves/source"), Path.of("saves/w" + i));
                    try (var a = MC.getLevelSource().createAccess("w" + i)) { a.renameLevel(NAMES[i]); }
                    if (i == LAST) playedJustNow(Path.of("saves/w" + i + "/level.dat"));
                    if (i != 3) paint(Path.of("saves/w" + i + "/icon.png"), i); else Files.deleteIfExists(Path.of("saves/w3/icon.png"));
                }
                Files.createDirectories(Path.of("saves/broken"));
                Files.writeString(Path.of("saves/broken/level.dat"), "no world");
            } catch (IOException x) { throw new IllegalStateException(x); }
            ServerList l = new ServerList(MC);
            l.load();
            l.add(new ServerData("Nobody home", "127.0.0.1:1", ServerData.Type.OTHER), false);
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
        act("no yes", () -> {
            fact("no yes was given to Minecraft's terms by anything in this run", !Files.exists(castleDir.resolve("eula.txt")), "");
            fact("there is a way through the door", door.noWay() == null, door.noWay());
            // how much is free is the other trial's matter
            put("Choosing", "freeMb", (LongSupplier) () -> 20000);
        });
    }

    // ---------------------------------------------------------------- behind an open screen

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

    // ---------------------------------------------------------------- the orbs and the wheel

    private void shut() {
        section++;
        shot("01-room");
        spot(0.5, -0.6, 180, 0);
        ticks(20);
        act("stand in the dark door", () -> fact("shut: standing in it leads nowhere", inside() && chosen() == null, door.state()));
        shot("01-in-the-dark");
        spot(0.5, 4.5, 180, 0);
    }

    private void hovered() {
        section++;
        look("the left orb", () -> stand(worlds()).middle());
        ticks(10);
        act("hovered", () -> fact("the orb that is looked at turns green and grows, the other doesn't", hover(worlds()) > 0.95 && hover(servers()) < 0.05, hover(worlds()) + ", " + hover(servers())));
        shot("02-left-orb");
        look("the right orb", () -> stand(servers()).middle());
        ticks(10);
        act("hovered", () -> fact("and the other way round", hover(servers()) > 0.95 && hover(worlds()) < 0.05, hover(worlds()) + ", " + hover(servers())));
        shot("02-right-orb");
        click(LEFT);
        ticks(5);
        act("struck", () -> fact("a left click on an orb opens nothing", !open(worlds()) && !open(servers()), orbs));
        spot(-1.2, 2.4, 150, 0);
        look("the left orb", () -> stand(worlds()).middle());
        ticks(10);
        shot("02-near");
        outline("behind an orb the block of the wall has no frame", false);
        look("the bare wall", () -> stand(worlds()).point(-0.8, 0, 0));
        outline("control: beside it, it has one", true);
        spot(0.5, 4.5, 180, 0);
        orbSeen("02");
        spot(0.5, 4.5, 180, 0);
    }

    private void opened() {
        section++;
        look("the left orb", () -> stand(worlds()).middle());
        takeTheMouse();
        film("03-opens", 36, 3, n -> { if (n == 1) press(RIGHT, true); if (n == 8) press(RIGHT, false); });
        act("opened", () -> fact("a right click on the orb opens its wheel, with every world on it", open(worlds()) && bloom(worlds()).wheel() == 1 && wheel(worlds()).things() == WORLDS && wheel(worlds()).settled(), orbs));
        shot("03-wheel");
        act("the words", () -> fact("from where one comes in, the name stands over the wheel", low() == 0, low()));
        look("the wheel", () -> stand(worlds()).middle());
        takeTheMouse();
        film("03-comes-near", 60, 5, n -> { if (n == 1) MC.options.keyUp.setDown(true); if (n == 28) MC.options.keyUp.setDown(false); });
        spot(-1.2, 2.6, 150, 0);
        look("the centre", () -> tile(worlds(), 0));
        ticks(10);
        act("the words", () -> fact("close up it has come down to the world in the centre", low() == 1, low()));
        shot("03-wheel-near");
        outline("nor has it behind a wheel", false);
        act("close", () -> call(worlds(), "close"));
        outline("nor while the wheel becomes an orb", false);
        act("open", () -> call(worlds(), "open"));
        outline("nor while the orb becomes a wheel", false);
        spot(-1.5, 2.3, 150, 0);
        look("the centre", () -> tile(worlds(), 0));
        shot("03-wheel-nearer");
        spot(0.5, 4.5, 180, 0);
    }

    /** Opened from the left and from far to the right, then the player walks about. */
    private void turned() {
        section++;
        float[] was = new float[1];
        for (boolean left : new boolean[] {true, false}) {
            openFrom(left ? -3.2 : 2.6, left ? 2.6 : 2.2);
            act("turned", () -> {
                double off = aside(), out = fromTheWall();
                if (left) fact("a wheel faces the player who opens it", Math.abs(off) < 1, off + " degrees off");
                else fact("from far to the side it turns towards them as far as the wall allows", Math.abs(out - Feel.FACES) < 0.5 && Math.abs(off) > 5, out + " degrees, " + off + " off");
                was[0] = stand(worlds()).yaw();
            });
            shot(left ? "03-from-the-left" : "03-from-the-right");
        }
        spot(0.5, 4.5, 180, 0);
        ticks(5);
        act("walked", () -> fact("it stays as it opened while they walk about", stand(worlds()).yaw() == was[0] && Math.abs(aside()) > 5, stand(worlds()).yaw() + ", " + aside() + " degrees off"));
        act("plant the fault", () -> unturned = true);
        openFrom(-3.2, 2.6);
        act("control", () -> { unturned = false; fact("control: one that doesn't turn does not face them", Math.abs(aside()) > 5, aside() + " degrees off"); });
        act("shut", () -> call(worlds(), "close"));
        ticks(20);
        spot(0.5, 4.5, 180, 0);
    }

    private void openFrom(double x, double z) {
        act("shut", () -> { if (open(worlds())) call(worlds(), "close"); });
        ticks(20);
        spot(x, z, 180, 0);
        look("the left orb", () -> stand(worlds()).middle());
        click(RIGHT);
        ticks(20);
        act("open", () -> { if (!open(worlds())) throw new IllegalStateException("not open: " + orbs); });
        look("the centre", () -> tile(worlds(), 0));
    }
    /** So many degrees the worlds' wheel is turned away from whoever stands there, and so many from the wall's own way. */
    private double aside() {
        Vec3 to = MC.player.getEyePosition().subtract(stand(worlds()).middle());
        return net.minecraft.util.Mth.wrapDegrees(fromTheWall() - Math.toDegrees(Math.atan2(to.x, to.z)));
    }
    private double fromTheWall() {
        Stand s = stand(worlds());
        Vec3 out = s.point(0, 0, 1).subtract(s.middle());
        return Math.toDegrees(Math.atan2(out.x, out.z));
    }

    /** How far the words over the worlds' wheel have come down. */
    private double low() { return ((Bloom.Way) get(worlds(), "down")).now(); }

    /** Counts for as long as an orb takes to become a wheel, and longer. */
    private void outline(String what, boolean wanted) {
        act("count the frames round blocks", () -> outlines = 0);
        ticks(16);
        act("counted", () -> fact(what, outlines > 0 == wanted, outlines));
    }

    private void held() {
        section++;
        double[] was = new double[2];
        long[] taken = new long[1];
        Runnable remember = () -> { was[0] = wheel(worlds()).at(); taken[0] = wheel(worlds()).place(); was[1] = MC.player.getXRot(); };
        Supplier<Seen> turns = () -> { double view = MC.player.getXRot() - was[1], by = wheel(worlds()).at() - was[0]; return new Seen(wheel(worlds()).held() && view < -7 && by > 0.8, view + " degrees, " + by + " worlds"); };
        Supplier<Seen> stays = () -> new Seen(Math.abs(beside(taken[0])) < 0.3, beside(taken[0]) + " degrees off");
        ready(this::worlds, null);
        hold(remember);
        film("04-held", 30, 5, n -> nod(-0.27));
        act("held", () -> {
            fact("held with the right button, the view turns as always and the wheel with it: up brings the ones from below", turns.get().ok, turns.get().detail);
            fact("what was taken hold of stays under the crosshair", stays.get().ok, stays.get().detail);
        });
        ticks(5);
        act("let go", () -> { press(RIGHT, false); was[0] = wheel(worlds()).at(); });
        stands(this::worlds);
        act("settled", () -> fact("let go at rest it settles on the nearest world, dead in the centre", wheel(worlds()).at() == Math.rint(was[0]), was[0] + " to " + wheel(worlds()).at()));
        act("control", () -> { remember.run(); nod(-6); });
        ticks(3);
        act("control", () -> fact("control: without the button the same hand turns the view and not the wheel", MC.player.getXRot() < was[1] - 5 && wheel(worlds()).at() == was[0], MC.player.getXRot() - was[1]));
        for (boolean lock : new boolean[] {true, false}) {
            act("plant the fault", () -> { stiff = lock; loose = !lock; });
            hold(remember);
            act("look up", () -> nod(-8.1));
            ticks(3);
            act("control", () -> {
                Seen s = lock ? turns.get() : stays.get();
                stiff = loose = false;
                press(RIGHT, false);
                fact(lock ? "control: not so with a view that is locked" : "control: not so with a grip that slides", !s.ok, s.detail);
            });
            stands(this::worlds);
        }
        hold(remember);
        act("look over it", () -> nod(-25));
        ticks(3);
        act("over it", () -> {
            fact("it goes on when the look has left the wheel", get(orbs, "target") == null && wheel(worlds()).held() && wheel(worlds()).at() - was[0] > 2, wheel(worlds()).at() - was[0] + ", " + get(orbs, "target"));
            nod(-20);
        });
        ticks(3);
        act("far away", () -> { fact("far beside the wheel it slips out of the hand", !wheel(worlds()).held(), MC.player.getXRot() - was[1]); press(RIGHT, false); });
        stands(this::worlds);
    }

    private void hold(Runnable remember) {
        look("the centre", () -> tile(worlds(), 0));
        takeTheMouse();
        act("take hold", () -> { remember.run(); press(RIGHT, true); });
        ticks(3);
    }
    /** So many degrees the look goes by the middle of a place's picture on the worlds' wheel, seen from the wheel's side. */
    private double beside(long place) {
        Stand s = stand(worlds());
        double a = Stand.angle(wheel(worlds()), place);
        Vec3 ahead = s.middle().subtract(s.point(0, 0, 1)), look = MC.player.getViewVector(1), to = s.point(0, Stand.up(a), Stand.out(a)).subtract(MC.player.getEyePosition());
        return Math.toDegrees(Math.atan2(look.y, look.dot(ahead)) - Math.atan2(to.y, to.dot(ahead)));
    }

    /** The arm on the screen. A right click on the world in the centre changes nothing else, and the wheel doesn't reach to where the arm is. */
    private void arm(String name) {
        section++;
        ready(this::worlds, null);
        look("the centre", () -> tile(worlds(), 0));
        for (boolean fault : new boolean[] {false, true}) {
            String rests = name + "-arm" + (fault ? "-limp" : ""), strikes = rests + "-strikes";
            takeTheMouse();
            ticks(10);
            shot(rests);
            act("press", () -> { limp = fault; press(RIGHT, true); });
            ticks(3);
            shot(strikes);
            act("let go", () -> {
                press(RIGHT, false);
                limp = false;
                double by = moved(rests, strikes);
                if (fault) fact("control: not so with an arm that hangs still", by < 1, by + " % of that corner");
                else fact("a click on the wheel is a punch that is seen", by > 5, by + " % of that corner");
            });
        }
    }
    /** So many of a hundred points in the lower right corner, where the arm is, have another colour in the other picture. Only below the foot of the door, whose stars twinkle. */
    private static double moved(String a, String b) {
        try (NativeImage i = read(a); NativeImage j = read(b)) {
            int other = 0, all = 0;
            for (int x = i.getWidth() * 3 / 5; x < i.getWidth(); x += 2) for (int y = (int) (i.getHeight() * 0.87); y < i.getHeight(); y += 2, all++) {
                int p = i.getPixelRGBA(x, y), q = j.getPixelRGBA(x, y), off = 0;
                for (int c = 0; c < 24; c += 8) off += Math.abs((p >> c & 255) - (q >> c & 255));
                if (off > 60) other++;
            }
            return 100.0 * other / all;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** All that was pressed on the menus until now, short and long. */
    private void punched() {
        section++;
        act("count", () -> {
            Set<Stand.Kind> on = new HashSet<>();
            Set<Integer> with = new HashSet<>();
            for (Punch p : punches) { on.add(p.on); with.add(p.button); }
            fact("each press on an orb, a world, an arrow, plus, minus and the way to the world played last swung the arm once", with.size() == 2
                    && on.containsAll(List.of(Stand.Kind.ORB, Stand.Kind.THUMBNAIL, Stand.Kind.UP, Stand.Kind.DOWN, Stand.Kind.PLUS, Stand.Kind.MINUS, Stand.Kind.LAST))
                    && punches.stream().allMatch(p -> p.swings == 1), punches.size() + " presses on " + on + ", others than once: " + punches.stream().filter(p -> p.swings != 1).toList());
        });
    }

    private void flicked() {
        section++;
        double[] was = new double[3];
        ready(this::worlds, null);
        for (int way : new int[] {-1, 1}) {
            look("the centre", () -> tile(worlds(), 0));
            takeTheMouse();
            act("take hold", () -> { clicks = 0; was[0] = wheel(worlds()).at(); press(RIGHT, true); });
            ticks(3);
            film("05-flick-" + (way < 0 ? "up" : "down"), 60, 5, n -> {
                if (n < 6) nod(way * 2.25);
                if (n == 6) press(RIGHT, false);
                if (n == 9) was[1] = wheel(worlds()).speed();
            });
            stands(this::worlds);
            act("flown", () -> {
                double to = wheel(worlds()).at(), went = to - was[0];
                fact("flicked " + (way < 0 ? "up" : "down") + ", it flies on and settles dead in the centre", -way * was[1] > 10 && -way * went > 8 && to == Math.rint(to), "with " + was[1] + " worlds a second over " + went);
                fact("each world that came into the centre was heard once", clicks == Math.abs(went), clicks + " clicks");
            });
        }
        shot("05-after");
    }

    private void arrows() {
        section++;
        double[] was = new double[1];
        ready(this::worlds, null);
        for (int up : new int[] {1, -1}) for (int button : new int[] {LEFT, RIGHT}) {
            String what = (button == LEFT ? "a left" : "a right") + " click on the " + (up > 0 ? "upper" : "lower") + " arrow";
            look("the arrow", () -> stand(worlds()).point(0, up * Feel.ARROW_UP, Feel.ARROW_OUT));
            ticks(6);
            if (button == LEFT) {
                green(this::worlds, up > 0 ? Stand.Kind.UP : Stand.Kind.DOWN);
                shot("06-arrow-" + (up > 0 ? "up" : "down"));
            }
            act("remember", () -> was[0] = wheel(worlds()).at());
            click(button);
            stands(this::worlds);
            act("turned", () -> fact(what + " turns it by one", wheel(worlds()).at() == was[0] - up, wheel(worlds()).at() - was[0]));
        }
        // within reach of the wall: only there does the game say "click" again and again while the left button is down
        spot(-1.2, 2.4, 150, 0);
        look("the arrow", () -> stand(worlds()).point(0, -Feel.ARROW_UP, Feel.ARROW_OUT));
        takeTheMouse();
        act("press", () -> { was[0] = wheel(worlds()).at(); press(LEFT, true); });
        ticks(25);
        act("let go", () -> press(LEFT, false));
        stands(this::worlds);
        act("once", () -> fact("a button that is held down counts once", wheel(worlds()).at() == was[0] + 1, wheel(worlds()).at() - was[0]));
        spot(0.5, 4.5, 180, 0);
    }

    private void clicked() {
        section++;
        double[] was = new double[1];
        ready(this::worlds, "broken");
        ticks(10);
        shot("06-damaged");
        ready(this::worlds, null);
        for (int by : new int[] {1, -2}) {
            look("a world beside the centre", () -> tile(worlds(), by));
            act("remember", () -> was[0] = wheel(worlds()).at());
            click(LEFT);
            stands(this::worlds);
            act("turned", () -> fact("a left click on the world " + by + " from the centre brings it there and opens nothing", wheel(worlds()).at() == was[0] + by && chosen() == null, wheel(worlds()).at() - was[0] + ", " + chosen()));
        }
        look("the centre", () -> tile(worlds(), 0));
        click(RIGHT);
        act("not chosen", () -> fact("a right click on the centre opens nothing", chosen() == null, chosen()));
    }

    /** The button on the wheel's right. */
    private void playedLast() {
        section++;
        Supplier<Vec3> button = () -> { Stand s = stand(worlds()); return s.point(-s.away() * Feel.BUTTON_ASIDE, 0, Feel.BUTTON_OUT); };
        // the middle of the lower edge of its sign, which has grown
        Supplier<Vec3> edge = () -> { Stand s = stand(worlds()); return s.point(-s.away() * Feel.BUTTON_ASIDE, -Feel.BUTTON * 0.6 * (1 + Feel.GROWS), Feel.BUTTON_OUT); };
        double[] was = new double[1];
        near();
        for (int b : new int[] {LEFT, RIGHT}) {
            ready(this::worlds, "Hill of Larks");
            look("the button", button);
            ticks(8);
            if (b == LEFT) {
                green(this::worlds, Stand.Kind.LAST);
                shot("06-last");
                judged("the button to the world played last is green on the screen", () -> { int[] c = colour(worlds(), edge.get()); return new Seen(c[1] > c[0] + 30, java.util.Arrays.toString(c)); });
                act("plant the fault", () -> { numb = true; was[0] = wheel(worlds()).at(); });
                click(b);
                stands(this::worlds);
                act("control", () -> { numb = false; fact("control: with a click that does nothing the wheel stays", wheel(worlds()).at() == was[0], wheel(worlds()).at() - was[0]); });
            }
            click(b);
            stands(this::worlds);
            act("turned", () -> fact((b == LEFT ? "a left" : "a right") + " click on it brings the world played last to the centre and opens nothing", centred().equals(NAMES[LAST]) && chosen() == null && open(worlds()), centred() + ", " + chosen()));
        }
        ticks(10);
        shot("06-last-is-there");
        act("gone", () -> { int[] c = colour(worlds(), edge.get()); fact("while that world is in the centre the button isn't there", hover(worlds(), Stand.Kind.LAST) < 0.05 && c[1] < c[0] + 10, hover(worlds(), Stand.Kind.LAST) + ", " + java.util.Arrays.toString(c)); });
        click(LEFT);
        ticks(12);
        act("once more", () -> fact("and one more click there closes nothing", open(worlds()), orbs));
        ready(this::servers, null);
        look("where it would be", () -> { Stand s = stand(servers()); return s.point(-s.away() * Feel.BUTTON_ASIDE, 0, Feel.BUTTON_OUT); });
        ticks(8);
        act("none", () -> fact("the wheel of servers has none", open(servers()) && hover(servers(), Stand.Kind.LAST) < 0.05, hover(servers(), Stand.Kind.LAST)));
        spot(0.5, 4.5, 180, 0);
    }

    private String centred() { return ((Component) call(call(worlds(), "centred"), "name")).getString(); }

    /** From here an outline is some points wide, and the words are still over the wheel. */
    private void near() { spot(-0.9, 3.3, 150, 0); }

    /**
     * The gold about the worlds. How far a world is, the scene says itself, so that each state stands still for as long as it is
     * measured. The door makes no difference: nothing is open behind it.
     */
    private void gold() {
        section++;
        near();
        ready(this::worlds, NAMES[1]);
        look("the centre", () -> tile(worlds(), 0));
        ticks(10);
        shot("06-gold");
        judged("the world in the centre has an even gold outline", () -> { Ring r = ring(null, 0); return new Seen(r.even(), r.toString()); }, on -> ungilded = on);
        judged("and nothing dark lies over it", () -> { Ring r = ring(null, 0); return new Seen(r.mean() > GOLDEN, r.toString()); }, on -> gathered = on);
        act("alone", () -> { Ring r = ring(null, 1).half(false); fact("the one beside it has none", r.gold() < 30, r); });

        state("it loads", Beyond.Stage.LOADING, 0.4);
        ticks(70);
        film("07-gold", 92, 15, n -> { });
        act("a gleam", () -> {
            double[] by = steps("07-gold");
            fact("while it loads a gleam runs round its outline", runs(by), java.util.Arrays.toString(by));
            double below = 255, above = 255;
            for (int i = 0; i < 7; i++) {
                Ring r = ring("07-gold-0" + i, 0);
                below = Math.min(below, Math.min(r.light[3], r.light[ROUND - 3]));
                above = Math.min(above, r.light[ROUND / 2]);
            }
            fact("and the outline has filled from below, not yet up to its top", below > above + 40, below + " below, " + above + " above");
        });
        act("plant the fault", () -> still = true);
        film("07-gold-still", 92, 15, n -> { });
        act("control", () -> { still = false; double[] by = steps("07-gold-still"); fact("control: not so when it stands still", !runs(by), java.util.Arrays.toString(by)); });

        act("turn away", () -> wheel(worlds()).turnTo(wheel(worlds()).place() + 1));
        stands(this::worlds);
        ticks(5);
        film("07-gold-away", 92, 15, n -> { });
        act("away", () -> {
            double here = moves("07-gold-away", 0, 0, ROUND), there = moves("07-gold-away", -1, ROUND / 4 + 1, 3 * ROUND / 4);
            fact("turned away, the moving outline goes along and the one in the centre has the plain one", ring("07-gold-away-00", 0).even() && here < 15 && there > 40, "centre " + here + ", beside it " + there);
        });
        act("turn back", () -> wheel(worlds()).turnTo(wheel(worlds()).place() - 1));
        stands(this::worlds);

        state("it is there", Beyond.Stage.READY, 1);
        ticks(100);
        film("08-gold", 182, 30, n -> { });
        act("whole", () -> {
            double least = 255, most = 0, plain = ring("06-gold", 0).mean();
            boolean even = true;
            for (int i = 0; i < 7; i++) {
                Ring r = ring("08-gold-0" + i, 0);
                even &= r.even();
                least = Math.min(least, r.mean());
                most = Math.max(most, r.mean());
            }
            fact("once it is there the whole outline is bright and swells and sinks calmly", even && least > plain + 5 && most > least + 20, least + " to " + most + ", plain " + plain);
            Ring r = ring("07-gold-00", 0);
            fact("control: a loading one is not even", !r.even(), r);
        });

        state("it was lost", Beyond.Stage.FAILED, 0.4);
        ticks(60);
        shot("08-gold-lost");
        act("lost", () -> { Ring r = ring("08-gold-lost", 0), p = ring("06-gold", 0); fact("of a world that was lost only the plain outline is left", r.even() && Math.abs(r.mean() - p.mean()) < 10, r + ", before " + p); });
        act("give it up", door::cancel);
        ticks(20);
        spot(0.5, 4.5, 180, 0);
    }

    private void state(String what, Beyond.Stage stage, double progress) {
        act(what, () -> says(stage, "w1", progress));
    }
    private void says(Beyond.Stage stage, String save, double progress) {
        said = new Beyond.State(stage, new Beyond.Save(save), progress, Component.translatable((stage == Beyond.Stage.FAILED ? Word.LOST : stage == Beyond.Stage.READY ? Word.READY : Word.STARTING).key()));
        put(door, "state", said);
    }

    private static final int ROUND = 48;
    /** So light the plain outline is at least, on the mean: about 150 as it should be, and below 100 with the plate behind the pictures over it. */
    private static final double GOLDEN = 125;

    /** An outline once round, from the middle of its lower edge to the right, up and on: how light it is, and how much more red than blue. */
    private record Ring(double[] light, double[] warm) {
        double mean() { return java.util.Arrays.stream(light).average().orElse(0); }
        double gold() { return java.util.Arrays.stream(warm).average().orElse(0); }
        boolean even() {
            var l = java.util.Arrays.stream(light).summaryStatistics();
            return l.getMax() - l.getMin() < 30 && java.util.Arrays.stream(warm).min().orElse(0) > 45;
        }
        /** Its upper or its lower half: what is not hidden behind the one in the centre. */
        Ring half(boolean upper) {
            int[] k = java.util.stream.IntStream.range(0, ROUND).filter(i -> (i > ROUND / 4 && i < 3 * ROUND / 4) == upper).toArray();
            return new Ring(java.util.Arrays.stream(k).mapToDouble(i -> light[i]).toArray(), java.util.Arrays.stream(k).mapToDouble(i -> warm[i]).toArray());
        }
        @Override public String toString() {
            var l = java.util.Arrays.stream(light).summaryStatistics();
            return String.format(Locale.ROOT, "light %.0f to %.0f, %.0f on the mean, red over blue %.0f at least", l.getMin(), l.getMax(), l.getAverage(), java.util.Arrays.stream(warm).min().orElse(0));
        }
    }

    /** The outline of the world so many places from the centre, in a picture that was saved while everything stood as it stands now, or on the screen. */
    private Ring ring(String picture, int from) {
        try (NativeImage i = picture == null ? Screenshot.takeScreenshot(MC.getMainRenderTarget()) : read(picture)) {
            Wheel w = wheel(worlds());
            double a = Stand.angle(w, w.place() + from), lean = Math.toRadians(a), half = (Feel.SIDE / 2 + Feel.GOLD / 2) * Stand.size(a);
            Ring r = new Ring(new double[ROUND], new double[ROUND]);
            for (int k = 0; k < ROUND; k++) {
                double s = 8.0 * k / ROUND, x = s < 1 ? s : s < 3 ? 1 : s < 5 ? 4 - s : s < 7 ? -1 : s - 8, y = s < 1 ? -1 : s < 3 ? s - 2 : s < 5 ? 1 : s < 7 ? 6 - s : -1;
                int[] c = colour(i, worlds(), stand(worlds()).point(x * half, Stand.up(a) + y * half * Math.cos(lean), Stand.out(a) + y * half * Math.sin(lean)));
                r.light[k] = (c[0] + c[1] + c[2]) / 3.0;
                r.warm[k] = c[0] - c[2];
            }
            return r;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** From each of a film's seven pictures to the next: how far round its lightest place went. */
    private double[] steps(String film) {
        double[] at = new double[7], by = new double[6];
        for (int i = 0; i < 7; i++) {
            double[] l = ring(film + "-0" + i, 0).light;
            for (int k = 1; k < ROUND; k++) if (l[k] > l[(int) at[i]]) at[i] = k;
        }
        for (int i = 0; i < 6; i++) by[i] = ((at[i + 1] - at[i]) / ROUND + 1) % 1;
        return by;
    }
    /** A film's pictures lie 15 frames apart. */
    private static boolean runs(double[] by) {
        double want = 15 * FRAME / 1e9 / Feel.GLEAM;
        return java.util.Arrays.stream(by).allMatch(b -> Math.abs(b - want) < 0.05);
    }
    /** How much lighter and darker some place of that outline gets in a film, at the most. */
    private double moves(String film, int from, int first, int end) {
        double[] low = new double[ROUND], high = new double[ROUND];
        java.util.Arrays.fill(low, 255);
        for (int i = 0; i < 7; i++) {
            double[] l = ring(film + "-0" + i, from).light;
            for (int k = first; k < end; k++) { low[k] = Math.min(low[k], l[k]); high[k] = Math.max(high[k], l[k]); }
        }
        double most = 0;
        for (int k = first; k < end; k++) most = Math.max(most, high[k] - low[k]);
        return most;
    }

    private void loaded() {
        section++;
        near();
        ready(this::worlds, "Hill of Larks");
        look("the centre", () -> tile(worlds(), 0));
        click(LEFT);
        act("chosen", () -> fact("a left click on the world in the centre loads it, and the wheel stays", new Beyond.Save("w0").equals(chosen()) && open(worlds()), chosen()));
        // long enough for its gold to be seen, and short enough to see the light in the door rise after it
        ticks(10);
        shot("07-loading-wheel");
        // the gold that climbs and the words over the door
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        int[] n = {0};
        add("until ready", () -> {
            if (waited % 12 == 0 && n[0] < 12) picture(String.format(Locale.ROOT, "07-loading-%02d", n[0]++));
            return isReady();
        });
        film("08-opens", 220, 20, i -> { });
        act("gold first", () -> {
            double most = 0;
            for (int i = 0; i < 11; i++) most = Math.max(most, golden(String.format(Locale.ROOT, "08-opens-%02d", i), -60, -60, 60, 60));
            fact("gold fills the door before the world is seen", most > 0.8, most);
        });
        add("until open", this::isOpen);
        ticks(5);
        bright("and then the world is seen in it by day, not darkness");
        spot(0.5, 4.5, 180, 0);
        look("the centre", () -> tile(worlds(), 0));
        shot("08-ready-wheel");
        // the crosshair lies between the two
        near("the sky of the thumbnail in the centre has its own colour", new int[] {120, 170, 220}, 14, -15, -30, 15, -15);
        near("and so has its hill", new int[] {90, 140, 60}, 14, -15, 20, 15, 32);
        near();
        look("the centre", () -> tile(worlds(), 0));
        ticks(10);
        shot("08-ready-wheel-near");
        spot(0.5, 4.5, 180, 0);
    }

    private void seen() {
        section++;
        act("the wall is there", () -> {
            Beyond.View v = door.view();
            BlockPos p = v.player().blockPosition();
            int walls = 0;
            for (BlockPos b : BlockPos.betweenClosed(p.offset(-4, 0, -4), p.offset(5, 5, 0))) if (v.level().getBlockState(b).is(Blocks.MAGENTA_CONCRETE)) walls++;
            fact("a magenta wall stands between the eye and the door over there", walls > 50, walls + " blocks");
            int sheep = v.level().getEntitiesOfClass(Sheep.class, new AABB(p).inflate(4)).size(), boxes = 0;
            for (BlockPos b : BlockPos.betweenClosed(p.offset(-2, 0, -2), p.offset(2, 4, 2))) if (v.level().getBlockEntity(b) != null) boxes++;
            fact("and a magenta sheep and a magenta box", sheep == 1 && boxes == 1, sheep + ", " + boxes);
        });
        view("09-far", 0.5, 4.5, 180, 0);
        view("09-farther", 0.5, 8.5, 180, 0);
        view("09-from-the-right", 3.1, 3, 135, 0);
        view("09-from-the-left", -2.1, 3, 225, 0);
        view("09-near", 0.5, 1.2, 180, 0);
        view("09-slanting", 0.9, 0.7, 205, -20);
        view("09-along-the-wall", 3.6, 0.6, 100, 0);
        spot(0.5, 4.5, 180, 0);
        act("not crossed", () -> fact("open: looking at it leads nowhere", inside() && isReady(), door.state()));
    }

    /** Another world is chosen while one is open behind the door. */
    private void changed() {
        section++;
        ready(this::worlds, "Rain on the Moor");
        look("the centre", () -> tile(worlds(), 0));
        click(LEFT);
        act("chosen", () -> fact("another one that is chosen takes the first one's place at once", new Beyond.Save("w1").equals(chosen()) && door.state().stage() == Beyond.Stage.LOADING, door.state()));
        for (int i = 0; i < 4; i++) { shot("10-changes-" + i); ticks(6); }
        add("until open", this::isOpen);
        ticks(60);
        shot("10-the-other");
    }

    private void minus() {
        section++;
        ready(this::worlds, "Rain on the Moor");
        look("minus", () -> sign(worlds(), -1));
        ticks(6);
        green(this::worlds, Stand.Kind.MINUS);
        shot("11-minus");
        click(LEFT);
        ticks(2);
        act("refused", () -> fact("minus says no to the world that is open behind the door", MC.screen == null && Files.exists(Path.of("saves/w1/level.dat")), MC.screen));
        shot("11-in-use");
        ready(this::worlds, "Nine Wells");
        for (boolean yes : new boolean[] {false, true}) {
            look("minus", () -> sign(worlds(), -1));
            click(LEFT);
            until("the question", 5, () -> is("ConfirmScreen"));
            ticks(3);
            if (!yes) act("asked", () -> fact("minus asks first, with the name of the world in the centre", ((Component) get(MC.screen, "message")).getString().contains("Nine Wells"), ((Component) get(MC.screen, "message")).getString()));
            shot("11-question");
            act(yes ? "yes" : "no", () -> button(yes ? "selectWorld.deleteButton" : "gui.cancel").onPress());
            until("back in the room", 20, this::inside);
            ticks(30);
            act("answered", () -> {
                boolean there = Files.exists(Path.of("saves/w4"));
                fact(yes ? "with yes that world is gone and every other one is there" : "with no it stays", there != yes && wheel(worlds()).things() == WORLDS - (yes ? 1 : 0) && Files.exists(Path.of("saves/w3/level.dat")) && Files.exists(Path.of("saves/w5/level.dat")), wheel(worlds()).things() + " on the wheel");
                fact("the wheel is still open after that", open(worlds()), orbs);
            });
        }
        shot("11-after");
    }

    private void closed() {
        section++;
        ready(this::worlds, null);
        look("words above the wheel", () -> stand(worlds()).point(0.2, Feel.WORDS_UP + 0.1, Feel.ARROW_OUT));
        click(LEFT);
        ticks(12);
        act("open", () -> fact("a punch within the menu, beside its parts, closes nothing", open(worlds()), orbs));
        act("look beside it", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(3);
        takeTheMouse();
        film("12-closes", 36, 3, n -> { if (n == 1) press(LEFT, true); if (n == 8) press(LEFT, false); });
        act("shut", () -> fact("a punch outside the menu closes it, and the door stays open", !open(worlds()) && bloom(worlds()).orb() == 1 && isReady(), orbs));
        ready(this::worlds, null);
        look("the other orb", () -> stand(servers()).middle());
        takeTheMouse();
        film("12-other", 36, 3, n -> { if (n == 1) press(RIGHT, true); if (n == 8) press(RIGHT, false); });
        act("changed", () -> fact("opening the other orb closes the first wheel", open(servers()) && !open(worlds()) && bloom(worlds()).orb() == 1, orbs));
        act("give the world up", door::cancel);
        until("closed", 60, () -> of("Sessions", "back") == null);
        ticks(20);
        shot("12-shut-again");
    }

    private void theServers() {
        section++;
        ready(this::servers, null);
        look("plus", () -> sign(servers(), 1));
        ticks(6);
        shot("13-plus");
        click(LEFT);
        until("the game's screen for a new server", 5, () -> is("EditServerScreen"));
        act("a new server", () -> {
            try {
                ((EditBox) get(MC.screen, "nameEdit")).setValue("The castle itself");
                ((EditBox) get(MC.screen, "ipEdit")).setValue("127.0.0.1:" + Room.ready(castleDir).orElseThrow());
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        ticks(3);
        shot("13-new-server");
        act("done", () -> button("addServer.add").onPress());
        ticks(10);
        act("written down", () -> {
            ServerList l = new ServerList(MC);
            l.load();
            fact("plus for servers: the game's screen writes the new one down, and it is on the wheel", inside() && l.size() == 2 && l.get(1).name.equals("The castle itself") && wheel(servers()).things() == 2, l.size() + ", " + MC.screen);
        });
        ready(this::servers, "The castle itself");
        look("the centre", () -> tile(servers(), 0));
        ticks(80);
        shot("13-answers");
        ready(this::servers, "Nobody home");
        ticks(20);
        shot("13-unreachable");
        look("the centre", () -> tile(servers(), 0));
        click(LEFT);
        ticks(20);
        act("chosen", () -> fact("a click on a server opens the door to it at once", isReady() && chosen() instanceof Beyond.Server s && s.data().name.equals("Nobody home") && door.view() == null, door.state()));
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        add("until open", this::isOpen);
        ticks(5);
        shot("13-door-to-a-server");
        near("the door to a server is filled with bright mist", new int[] {201, 214, 231}, 14, -60, -60, 60, 60);
        act("give it up", door::cancel);
        ticks(20);
        look("minus", () -> sign(servers(), -1));
        click(LEFT);
        until("the question", 5, () -> is("ConfirmScreen"));
        ticks(3);
        shot("13-question");
        act("yes", () -> button("selectServer.deleteButton").onPress());
        ticks(10);
        act("gone", () -> {
            ServerList l = new ServerList(MC);
            l.load();
            fact("minus takes the server in the centre off the game's list", inside() && l.size() == 1 && l.get(0).name.equals("The castle itself") && wheel(servers()).things() == 1, l.size() + ", " + MC.screen);
        });
        shot("13-one-server");
    }

    private void plus() {
        section++;
        ready(this::worlds, null);
        look("plus", () -> sign(worlds(), 1));
        ticks(6);
        green(this::worlds, Stand.Kind.PLUS);
        shot("14-plus");
        click(LEFT);
        until("a new world can be made", 90, () -> making().stage() == Making.Stage.READY);
        ticks(15);
        shot("14-new-world");
        act("the menu", () -> fact("plus has the menu for a new world grow in the wheel's place, and opens no page", inside() && grown() == 1, fresh()));
        pick(Board.Part.BACK, 1);
        ticks(15);
        act("back", () -> fact("and its arrow leads back to the wheel", inside() && grown() == 0 && open(worlds()), fresh()));
    }

    // ---------------------------------------------------------------- a new world, made in the wheel's place

    private Object fresh() { return get(orbs, "fresh"); }
    private Making making() { return (Making) get(fresh(), "making"); }
    private Wish wish() { return (Wish) get(fresh(), "wish"); }
    private Object board() { return get(fresh(), "board"); }
    private String says(String which) { return ((EditBox) get(fresh(), which)).getValue(); }
    /** How much of the menu is there, 0 to 1. */
    private double grown() { return ((Bloom) get(fresh(), "turn")).wheel(); }
    private Vec3 on(Board.Part p) { return ((Board) board()).middle(p, 1); }

    /** Looks at a part and clicks it so many times. */
    private void pick(Board.Part p, int times) {
        look(p.toString(), () -> on(p));
        for (int i = 0; i < times; i++) {
            click(LEFT);
            act("one swing", () -> { if (swings != 1) throw new IllegalStateException("the arm swung " + swings + " times for one click on " + p); });
        }
    }
    /** Types it in the place of what stands in that line, and ends with Enter. */
    private void type(Board.Part p, String text) {
        pick(p, 1);
        act("type " + text, () -> { for (char c : text.toCharArray()) letter(c); });
        ticks(2);
        act("enter", () -> { press(257, 1); press(257, 0); });
        ticks(2);
    }

    /** All of it with the mouse and the keys, the way a player does it. */
    private void newWorlds() {
        section++;
        act("choose a world that waits", () -> door.choose(new Beyond.Save("w0")));
        add("until open", this::isOpen);
        ticks(20);
        wanted("while another world waits");
        act("what stands there", () -> {
            WorldCreationUiState u = making().picked();
            fact("a new world begins with the game's usual values", u.getGameMode() == WorldCreationUiState.SelectedGameMode.SURVIVAL && u.getDifficulty() == Difficulty.NORMAL && !u.isAllowCommands() && u.getSeed().isEmpty()
                && wish().mode() == Wish.Mode.SURVIVAL && wish().difficulty() == Wish.Difficulty.NORMAL && !wish().commands() && says("seed").isEmpty() && says("name").equals(u.getName()),
                u.getName() + ", " + u.getGameMode() + ", " + u.getDifficulty() + ", commands " + u.isAllowCommands() + ", seed \"" + u.getSeed() + "\"; " + fresh());
            fact("without World Preview there is no map, and no gap for one", !((Board) board()).map() && get(fresh(), "land") == null, board());
            int wide = (int) (2 * Board.Part.MODE.wide / (double) get(fresh(), "LABEL"));
            List<Component> all = new ArrayList<>();
            for (Wish.Mode m : Wish.Mode.values()) all.add(WorldCreationUiState.SelectedGameMode.valueOf(m.name()).displayName);
            for (Difficulty d : Difficulty.values()) all.add(d.getDisplayName());
            for (String s : List.of("wicket.new.commands", "wicket.new.no_commands")) all.add(Component.translatable(s));
            List<String> cut = new ArrayList<>();
            for (Component c : all) for (String word : c.getString().split(" ")) if (MC.font.width(word) > wide || MC.font.split(c, wide).size() > 2) cut.add(c.getString());
            fact("no word of a choice is cut off", cut.isEmpty(), cut + ", room for " + wide);
        });
        look("beside its parts", () -> { Board b = (Board) board(); return stand(worlds()).point(0.1 * b.size(), -0.12 * b.size(), b.out()); });
        shot("20-menu");
        look("the kind of game", () -> on(Board.Part.MODE));
        ticks(6);
        act("green", () -> {
            StringBuilder all = new StringBuilder();
            boolean ok = true;
            for (Board.Part p : Board.Part.values()) {
                double h = ((Bloom.Hover) ((Map<?, ?>) get(fresh(), "hovers")).get(p)).now();
                ok &= p == Board.Part.MODE ? h > 0.95 : h < 0.05;
                all.append(p).append(' ').append(h).append("  ");
            }
            fact("looked at, a part turns green, and it alone", ok, all);
        });
        shot("20-looked-at");
        typed();
        type(Board.Part.NAME, "Wax & Wane");
        pick(Board.Part.ROLL, 1);
        ticks(5);
        act("rolled", () -> fact("the die gives a seed of its own", says("seed").matches("-?\\d{5,}") && making().picked().getSeed().equals(says("seed")), says("seed")));
        type(Board.Part.SEED, "tulips");
        ticks(5);
        act("a seed", () -> fact("a seed that was typed counts", making().picked().getSeed().equals("tulips"), making().picked().getSeed()));
        pick(Board.Part.DIFFICULTY, 1);
        pick(Board.Part.COMMANDS, 1);
        act("picked", () -> fact("each click goes on to the next, and the game's page isn't told yet", wish().difficulty() == Wish.Difficulty.HARD && wish().commands() && making().picked().getDifficulty() == Difficulty.NORMAL, fresh()));
        made("Wax & Wane", "tulips", GameType.SURVIVAL, Difficulty.HARD, true, false);

        section++;
        wanted("while the world just made waits");
        type(Board.Part.NAME, "One Life");
        pick(Board.Part.MODE, 2);
        pick(Board.Part.DIFFICULTY, 1);
        act("hardcore", () -> fact("hardcore is always hard, and without commands", wish().mode() == Wish.Mode.HARDCORE && wish().difficulty() == Wish.Difficulty.HARD && !wish().commands(), fresh()));
        shot("21-hardcore");
        pick(Board.Part.BACK, 1);
        ticks(15);
        act("back", () -> fact("the arrow leads back to the wheel", grown() == 0 && open(worlds()) && inside(), fresh()));
        act("the one given up", () -> {
            List<String> held = new ArrayList<>();
            for (Object h : (List<?>) get(get(orbs, "lists"), "worlds")) if (((LevelSummary) get(h, "of")).isLocked()) held.add(((LevelSummary) get(h, "of")).getLevelName());
            fact("no world on the wheel is said to be in another game's hands, the one just given up neither", held.isEmpty(), held);
        });
        shot("21-back");
        look("plus", () -> sign(worlds(), 1));
        takeTheMouse();
        film("21-grows", 40, 2, n -> { if (n == 1) press(LEFT, true); if (n == 8) press(LEFT, false); });
        act("again", () -> fact("who turns back to the wheel and presses plus again waits for nothing, and finds what they picked", making().stage() == Making.Stage.READY && grown() == 1 && says("name").equals("One Life") && wish().mode() == Wish.Mode.HARDCORE, fresh()));
        made("One Life", "", GameType.SURVIVAL, Difficulty.HARD, false, true);

        section++;
        wanted("for the game's own page");
        type(Board.Part.NAME, "Three Dots");
        type(Board.Part.SEED, "crocus");
        pick(Board.Part.MODE, 1);
        pick(Board.Part.DIFFICULTY, 1);
        pick(Board.Part.COMMANDS, 1);
        pick(Board.Part.MORE, 1);
        until("the game's own page", 10, () -> is("CreateWorldScreen"));
        ticks(10);
        act("it is there", () -> {
            WorldCreationUiState u = ((CreateWorldScreen) MC.screen).getUiState();
            fact("the three dots lead to the game's own page, with what was picked", u.getName().equals("Three Dots") && u.getSeed().equals("crocus") && u.getGameMode() == WorldCreationUiState.SelectedGameMode.CREATIVE
                && u.getDifficulty() == Difficulty.HARD && !u.isAllowCommands(), u.getName() + ", " + u.getSeed() + ", " + u.getGameMode() + ", " + u.getDifficulty() + ", commands " + u.isAllowCommands());
            fact("and its line for the name says so too", lines().equals(List.of("Three Dots")), lines());
        });
        shot("22-three-dots");
        act("its second page", () -> MC.screen.children().stream().filter(c -> c instanceof TabNavigationBar).map(c -> (TabNavigationBar) c).findFirst().orElseThrow().selectTab(1, false));
        ticks(5);
        act("the seed", () -> fact("and the one for the seed", lines().equals(List.of("crocus")), lines()));
        shot("22-three-dots-seed");
        act("leave it", () -> MC.screen.onClose());
        ticks(15);
        act("left", () -> fact("leaving that page leads back to the wheel, and nothing is left of it", inside() && making().stage() == Making.Stage.NOTHING && making().page() == null && grown() == 0 && open(worlds()), fresh() + " " + MC.screen));

        section++;
        wanted("and then a punch beside it");
        pick(Board.Part.NAME, 1);
        act("look beside it", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(3);
        click(LEFT);
        act("first", () -> fact("a punch beside the menu ends the typing first", Typing.line() == null && (boolean) call(fresh(), "isOpen"), fresh()));
        pick(Board.Part.NAME, 1);
        act("look beside it", () -> { if (Typing.line() == null) throw new IllegalStateException("nobody types"); aim(Doorway.CASTLE.point(0, 2, 0)); });
        ticks(3);
        click(RIGHT);
        act("the other button", () -> fact("and so does a right click", Typing.line() == null && (boolean) call(fresh(), "isOpen"), fresh()));
        click(LEFT);
        ticks(15);
        act("then", () -> fact("and the next one closes it and the wheel", !(boolean) call(fresh(), "isOpen") && !open(worlds()), fresh()));

        section++;
        wanted("and then another world");
        pick(Board.Part.BACK, 1);
        ticks(15);
        ready(this::worlds, "Rain on the Moor");
        look("the centre", () -> tile(worlds(), 0));
        click(LEFT);
        until("it is chosen", 30, () -> chosen() != null);
        act("chosen", () -> fact("another world can be chosen instead, and what was read is given up", new Beyond.Save("w1").equals(chosen()) && making().page() == null, door.state() + " " + fresh()));
        add("until open", this::isOpen);
        act("give it up", door::cancel);
        until("closed", 60, () -> of("Sessions", "back") == null);

        section++;
        act("wanted, and at once another world", () -> making().begin());
        until("it is being read", 20, () -> making().stage() == Making.Stage.READING);
        act("another world", () -> {
            making().letGo(() -> door.choose(new Beyond.Save("w2")));
            fact("a world chosen while the data is read waits until that is over", chosen() == null, door.state());
        });
        until("it is chosen", 60, () -> chosen() != null);
        add("until open", this::isOpen);
        act("there", () -> fact("and then it opens", new Beyond.Save("w2").equals(chosen()) && making().stage() == Making.Stage.NOTHING, door.state()));
        act("give it up", door::cancel);
        until("closed", 60, () -> of("Sessions", "back") == null);

        section++;
        act("wanted, and at once the game's own list of worlds", () -> making().begin());
        until("it is being read", 20, () -> making().stage() == Making.Stage.READING);
        act("the list", () -> {
            MC.setScreen(new SelectWorldScreen(null));
            fact("the game's own list of worlds, where one can be opened without the door, waits for the data as well", MC.screen == null && making().holdsUp(), MC.screen);
        });
        until("the list comes", 60, () -> is("SelectWorldScreen"));
        act("nothing is left", () -> {
            fact("and then it comes, and nothing of what was read is left", making().stage() == Making.Stage.NOTHING && making().page() == null && !making().holdsUp(), fresh());
            MC.screen.onClose();
        });
        ticks(5);
        act("the control: how long the game itself stands still for it", () -> {
            watched = false;
            long from = System.nanoTime();
            CreateWorldScreen.openFresh(MC, null);
            line("reading", "what", "the game's own way, in which no picture is drawn", "ms", (System.nanoTime() - from) / 1_000_000);
            MC.screen.onClose();
        });
    }

    /** What stands in the lines of the page that is open. */
    private static List<String> lines() { return MC.screen.children().stream().filter(c -> c instanceof EditBox).map(c -> ((EditBox) c).getValue()).toList(); }

    /** From the click on plus until a world can be made. */
    private void wanted(String when) {
        boolean[] was = {false, false};
        ready(this::worlds, null);
        look("plus", () -> sign(worlds(), 1));
        act("a new world is wanted, " + when, () -> {
            was[0] = of("Sessions", "back") != null;
            watched = true;
            pages.clear();
            frames.clear();
            wanted = Integer.MAX_VALUE;
        });
        click(LEFT);
        until("it is read", 90, () -> {
            if (making().stage() == Making.Stage.FAILED) throw new IllegalStateException("it was not read");
            was[1] |= making().stage() == Making.Stage.READING && of("Sessions", "back") != null;
            return making().stage() == Making.Stage.READY;
        });
        act("read", () -> {
            wanted = 0;
            long longest = longest();
            line("reading", "what", when, "ms", (System.nanoTime() - (long) get(making(), "since")) / 1_000_000, "pictures", frames.size(), "longestMs", longest);
            fact("the castle goes on while the data is read, " + when, frames.size() > 20 && longest < 400 && pages.isEmpty(), frames.size() + " pictures, the longest wait " + longest + " ms, pages " + pages);
            if (when.endsWith("waits")) fact("the world that waited is given up, and nothing is read while it closes, " + when, was[0] && !was[1] && chosen() == null, (was[0] ? "it waited, " : "none waited, ") + door.state());
        });
        ticks(12);
        act("grown", () -> fact("the menu stands in the wheel's place, " + when, grown() == 1 && (double) get(worlds(), "left") == 0, fresh()));
    }
    private long longest() { return frames.stream().mapToLong(l -> l).max().orElse(0) / 1_000_000; }

    private void typed() {
        pick(Board.Part.NAME, 1);
        act("type", () -> {
            for (char c : "Wade".toCharArray()) letter(c);
            press(87, 1);
            press(69, 1);
            press(69, 0);
        });
        ticks(3);
        shot("20-typing");
        act("typed", () -> {
            fact("letters go into the name in the place of what stood there, and none of them walks or opens anything", says("name").equals("Wade") && !MC.options.keyUp.isDown() && MC.screen == null, says("name") + " " + MC.screen);
            press(87, 0);
            press(259, 1);
            press(259, 2);
            press(259, 0);
            fact("the line knows its own keys", says("name").equals("Wa"), says("name"));
            press(256, 1);
            press(256, 2);
        });
        ticks(3);
        act("ended", () -> {
            fact("Escape ends the typing and opens no menu, however long it is held", Typing.line() == null && MC.screen == null, MC.screen);
            press(256, 0);
            letter('x');
            press(87, 1);
            fact("after that the keys are the game's again", says("name").equals("Wa") && MC.options.keyUp.isDown(), says("name"));
            press(87, 0);
        });
        ticks(5);
    }

    private static Set<String> savesThere() {
        try (var all = Files.list(Path.of("saves"))) {
            Set<String> names = new HashSet<>();
            all.forEach(p -> names.add(p.getFileName().toString()));
            return names;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** Clicks "make it", and reads what was made from the save. */
    private String[] made(String name, String seed, GameType mode, Difficulty difficulty, boolean commands, boolean hardcore) {
        String[] folder = {null};
        Set<String> before = new HashSet<>();
        look("make it", () -> on(Board.Part.MAKE));
        ticks(6);
        shot("23-" + name.replaceAll("[^A-Za-z]+", "-"));
        act("what is there", () -> {
            before.addAll(savesThere());
            pages.clear();
            frames.clear();
            wanted = Integer.MAX_VALUE;
        });
        click(LEFT);
        until("it is made", 60, () -> chosen() != null);
        act("make it", () -> {
            wanted = 0;
            line("reading", "what", "the game makes the folder and starts the world", "longestMs", longest());
            folder[0] = ((Beyond.Save) chosen()).folder();
            fact(name + ": it opens behind the door like any other", !before.contains(folder[0]), door.state());
        });
        add("until open", this::isOpen);
        ticks(20);
        stands(this::worlds);
        act("made", () -> {
            fact(name + ": none of the game's pages was seen", pages.isEmpty() && inside(), pages);
            fact(name + ": what was read is forgotten", making().stage() == Making.Stage.NOTHING && making().page() == null, fresh());
            fact(name + ": the wheel is back, and the new world stands in its centre", grown() == 0 && open(worlds()) && centred().equals(name), centred() + "; " + fresh());
            try {
                CompoundTag d = NbtIo.readCompressed(Path.of("saves", folder[0], "level.dat"), NbtAccounter.unlimitedHeap()).getCompound("Data");
                long got = d.getCompound("WorldGenSettings").getLong("seed");
                boolean seeded = seed.isEmpty() ? got != 0 : got == WorldOptions.parseSeed(seed).orElseThrow();
                fact(name + ": the save holds what was picked", d.getString("LevelName").equals(name) && seeded && d.getInt("GameType") == mode.getId() && d.getByte("Difficulty") == difficulty.getId()
                    && d.getBoolean("allowCommands") == commands && d.getBoolean("hardcore") == hardcore,
                    d.getString("LevelName") + ", seed " + got + ", mode " + d.getInt("GameType") + ", difficulty " + d.getByte("Difficulty") + ", commands " + d.getBoolean("allowCommands") + ", hardcore " + d.getBoolean("hardcore"));
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        shot("24-" + name.replaceAll("[^A-Za-z]+", "-"));
        return folder;
    }

    // ---------------------------------------------------------------- the land in the menu's middle

    private int landsDrawn;
    /** What the map said of a place. */
    private record Place(int x, int y, int z, String name) {}
    /** World Preview parts the three with spaces that do not break, which are no ordinary spaces. */
    private static final Pattern WHERE = Pattern.compile("X=(-?\\d+).Y=(-?\\d+).Z=(-?\\d+)");
    /** Places on the map, from its middle: 1 is its edge. */
    private static final double[][] LOOKS = {{0, 0}, {-0.8, 0.8}, {0.8, 0.8}, {-0.8, -0.8}, {0.8, -0.8}, {-0.4, 0.1}, {0.4, -0.1}, {0.1, 0.6}, {-0.1, -0.6}, {-0.9, 0}, {0.9, 0.3}, {0.5, 0.5}};

    /** World Preview's map in the menu, and the worlds of the same seeds held against it. */
    private void lands() {
        section++;
        if (Boolean.parseBoolean(System.getenv("DOORLOOK_SHADED"))) {
            ticks(100);
            act("with shaders", () -> fact("control: a shader pack draws the castle", packInUse(), ""));
        }
        List<Place> first = new ArrayList<>(), second = new ArrayList<>(), dragged = new ArrayList<>();
        String[] any = {""};
        wanted("with a map");
        act("a map", () -> fact("World Preview's map stands in the menu's middle", Land.mayBeShown() && ((Board) board()).map() && get(fresh(), "land") != null, fresh()));
        drawn("the first land", null);
        places(first);
        shot("30-first-land");
        judged("the land is seen on the screen", () -> {
            // the map's colours are strong ones; the stones of the wall behind it all differ a little, but are grey
            Set<String> strong = new HashSet<>(), grey = new HashSet<>();
            for (double[] l : LOOKS) {
                int[] c = colour(worlds(), onTheMap(l));
                int most = Math.max(c[0], Math.max(c[1], c[2])), least = Math.min(c[0], Math.min(c[1], c[2]));
                (most - least > 60 ? strong : grey).add(Arrays.toString(c));
            }
            return new Seen(strong.size() >= 3, strong.size() + " strong colours at " + LOOKS.length + " places: " + strong + ", grey: " + grey);
        });
        look("the map", () -> onTheMap(new double[] {0.4, 0.4}));
        takeTheMouse();
        act("take hold", () -> { dragged.clear(); dragged.add(place()); press(RIGHT, true); });
        ticks(3);
        act("pull", () -> aim(onTheMap(new double[] {-0.4, -0.2})));
        ticks(4);
        act("let go", () -> press(RIGHT, false));
        ticks(4);
        act("dragged", () -> {
            Place was = dragged.getFirst(), is = place();
            // one point of the map is four blocks, and the game's own scale makes two of them one step of the pointer
            fact("held and pulled, the map goes along with the look", Math.abs(was.x - is.x) <= 24 && Math.abs(was.z - is.z) <= 24, was + " then " + is);
        });
        shot("30-dragged");
        act("the seed that isn't shown", () -> {
            any[0] = making().picked().getSeed();
            fact("the line still says that any seed will do, while the map has one", says("seed").isEmpty() && any[0].matches("-?\\d+"), any[0]);
        });
        String[] one = made("New World", "", GameType.SURVIVAL, Difficulty.NORMAL, false, false);
        held("the first land", first, one, any);

        section++;
        wanted("with a map of another seed");
        Object[] old = {null};
        drawn("the second land", null);
        act("before the seed", () -> old[0] = works("previewStorage"));
        type(Board.Part.SEED, "tulips");
        act("one letter after the other", () -> { frames.clear(); wanted = Integer.MAX_VALUE; });
        drawn("the land of the typed seed", old);
        places(second);
        shot("31-typed-seed");
        act("another land", () -> fact("control: another seed is another land", !first.stream().map(Place::name).toList().equals(second.stream().map(Place::name).toList()), names(first) + " / " + names(second)));
        String[] two = made("New World", "tulips", GameType.SURVIVAL, Difficulty.NORMAL, false, false);
        held("the land of the typed seed", second, two, new String[] {"tulips"});

        section++;
        wanted("and then a punch beside the map");
        drawn("the third land", null);
        act("look beside it", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(3);
        click(LEFT);
        ticks(15);
        act("shut", () -> fact("a punch beside it closes all of it", !(boolean) call(fresh(), "isOpen") && !open(worlds()), fresh()));
        ready(this::worlds, "Rain on the Moor");
        look("the centre", () -> tile(worlds(), 0));
        click(LEFT);
        add("until open", this::isOpen);
        ticks(40);
        act("no map", () -> fact("with another world chosen no stand-in is kept for the map", standIn() == null, standIn()));
    }

    private Vec3 onTheMap(double[] l) {
        Board b = (Board) board();
        return stand(worlds()).point(b.right(Board.Part.MAP) + l[0] * Board.Part.MAP.wide * b.size(), b.up(Board.Part.MAP) + l[1] * Board.Part.MAP.high * b.size(), b.out());
    }

    /** Until the map has a name for its middle, and is no longer the one it was. */
    private void drawn(String what, Object[] old) {
        look("the map", () -> onTheMap(LOOKS[0]));
        act("wait for " + what, () -> { frames.clear(); wanted = Integer.MAX_VALUE; });
        until(what + " is drawn", 180, () -> works("previewStorage") != null && (old == null || works("previewStorage") != old[0]) && !((String) call(get(fresh(), "land"), "name")).isEmpty());
        // its edges come after its middle
        ticks(60);
        act("drawn", () -> {
            wanted = 0;
            landsDrawn++;
            picture("30-land-" + landsDrawn);
            fact("the map says where the place in its middle is, and a stand-in draws it: " + what, place() != null && works("sampleUtils") != null, asked());
            line("reading", "what", what + ", until it is on the map", "pictures", frames.size(), "longestMs", longest());
        });
    }

    /** What the map says of the place that is looked at. Null while it says nothing. */
    private Place place() {
        Object land = get(fresh(), "land");
        String words = mapWords();
        if (words == null) return null;
        Matcher m = WHERE.matcher(words);
        String name = (String) call(land, "name");
        return !m.find() || name.isEmpty() ? null : new Place(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), name);
    }

    /** All that the map says, without its colours. */
    private String mapWords() {
        Object land = get(fresh(), "land"), said = land == null ? null : get(get(land, "ear"), "said");
        return said == null ? null : ((Component) get(said, "message")).getString().replaceAll("\u00A7.", "");
    }
    private String asked() { return "it says \"" + mapWords() + "\", the menu \"" + call(get(fresh(), "land"), "name") + "\", drawn by " + works("sampleUtils") + " from " + works("previewStorage"); }

    private void places(List<Place> into) {
        for (double[] l : LOOKS) {
            look("the map at " + l[0] + " " + l[1], () -> onTheMap(l));
            until("a name", 20, () -> place() != null);
            act("note", () -> into.add(place()));
        }
    }
    private static String names(List<Place> of) { return of.stream().map(Place::name).toList().toString(); }

    /** The server that World Preview made for its map, or null. */
    private static Object standIn() { return works("sampleUtils"); }
    private static Object works(String what) {
        try {
            Object preview = Class.forName("com.caeruleusTait.world.preview.WorldPreview").getMethod("get").invoke(null);
            Object works = preview.getClass().getMethod("workManager").invoke(preview);
            return works.getClass().getMethod(what).invoke(works);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** The places of the map against those of the world that waits behind the door. */
    private void held(String what, List<Place> noted, String[] folder, String[] seed) {
        List<String> wrong = Collections.synchronizedList(new ArrayList<>());
        boolean[] done = {false};
        act("ask the world", () -> {
            IntegratedServer s = (IntegratedServer) get(of("Sessions", "back"), "server");
            s.execute(() -> {
                var level = s.overworld();
                long own = WorldOptions.parseSeed(seed[0]).orElseThrow();
                if (level.getSeed() != own) wrong.add("the world's seed is " + level.getSeed() + ", the map's " + own);
                for (Place p : noted) {
                    var id = level.getUncachedNoiseBiome(p.x >> 2, p.y >> 2, p.z >> 2).unwrapKey().orElseThrow().location();
                    String name = Component.translatable(Util.makeDescriptionId("biome", id)).getString();
                    if (!p.name.equals(name) && !p.name.equals(id.toString())) wrong.add(p + " is " + id + " (" + name + ")");
                }
                done[0] = true;
            });
        });
        until("it answers", 60, () -> done[0]);
        act("held against it", () -> {
            fact("the world made has " + what + ", place by place", wrong.isEmpty() && noted.size() == LOOKS.length, noted.size() + " places, wrong: " + wrong + "; " + names(noted));
            fact("no stand-in is kept for the map of " + what, standIn() == null, standIn());
        });
    }

    // ---------------------------------------------------------------- keys

    private static void press(int key, int action) { MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), key, 0, action, 0); }
    private static void letter(char c) {
        try {
            Method m = KeyboardHandler.class.getDeclaredMethod("charTyped", long.class, int.class, int.class);
            m.setAccessible(true);
            m.invoke(MC.keyboardHandler, MC.getWindow().getWindow(), (int) c, 0);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- a world that the player came out of, and one who is carried along

    /** The one who waits is moved by hand, as a current or a cart would move them. The door goes along evenly between two ticks. */
    private void carried() {
        section++;
        spot(0.5, 4.5, 180, 0);
        ticks(20);
        shot("30-shut");
        act("choose", () -> door.choose(new Beyond.Save("w0")));
        add("until open", this::isOpen);
        ticks(20);
        List<Double> way = new ArrayList<>();
        act("carry", () -> carried = new Vec3(0.2, 0, 0));
        ticks(3);
        film("30-carried", 80, 8, n -> way.add(wayIn.at().x));
        act("put down", () -> carried = null);
        ticks(3);
        act("evenly", () -> {
            // a picture of the film is two fifths of a tick
            double least = 9, most = -9;
            for (int i = 2; i < way.size(); i++) { double d = way.get(i) - way.get(i - 1); least = Math.min(least, d); most = Math.max(most, d); }
            fact("the door goes along with one who is carried, and evenly from picture to picture", least > 0.07 && most < 0.09, "0.2 in a tick: from " + least + " to " + most + " in a picture");
        });
    }

    /** The land that was left stands behind the open door and fades when it is told to. */
    private void leaves() {
        section++;
        act("before", () -> { faded = 0; nears = 0; picture("31-open"); leaving = Beyond.Left.OPEN; });
        ticks(4);
        shot("31-left");
        act("words", () -> fact("over its door stands nothing of stepping through", (boolean) get(orbs, "out"), door.state().line().getString()));
        act("open", () -> same("the land that was left is seen in the door as before", "31-open", "31-left", true));
        act("far", () -> fact("five blocks away nobody is said to be at the door", nears > 0 && !near, near));
        spot(0.5, 1, 180, 0);
        ticks(5);
        act("near", () -> fact("and at a block and a half they are", near, near));
        spot(0.5, -0.6, 180, 0);
        ticks(20);
        act("not through", () -> fact("nobody steps back through that door", door.inCastle() && isReady(), door.state()));
        spot(0.5, 4.5, 180, 0);
        ready(this::worlds, "Hill of Larks");
        ticks(20);
        film("32-fades", 100, 10, n -> { if (n == 5) leaving = Beyond.Left.FADES; });
        act("faded", () -> {
            List<Integer> light = new ArrayList<>();
            boolean warm = false;
            int[][] last = new int[1][];
            double[] most = {0};
            for (int i = 0; i < 10; i++) try (NativeImage p = read(String.format(Locale.ROOT, "32-fades-%02d", i))) {
                int[] c = mean(p, -60, -60, 60, 60);
                light.add((c[0] + c[1] + c[2]) / 3);
                if (i > 0) warm |= light.get(i) > light.get(i - 1) + 3;
                if (i == 9) last[0] = mean(p, -140, -120, 140, 160);
                most[0] = Math.max(most[0], golden(String.format(Locale.ROOT, "32-fades-%02d", i), -130, 75, 130, 150)); // the floor: over it stands a tower of gold
            } catch (IOException x) { throw new IllegalStateException(x); }
            fact("the land grows darker from picture to picture, and no gold comes up in the door", !warm && most[0] < 0.05 && light.get(0) > 60 && light.get(3) < light.get(0) && light.get(3) > light.get(9), light);
            try (NativeImage p = read("30-shut")) {
                // all of the door: the clouds of the night drift, so a part of it is never the same twice
                int[] shut = mean(p, -140, -120, 140, 160);
                boolean alike = true;
                for (int k = 0; k < 3; k++) alike &= Math.abs(shut[k] - last[0][k]) < 14;
                fact("until the doorway is the night that it is with nothing chosen", alike, java.util.Arrays.toString(last[0]) + ", with nothing chosen " + java.util.Arrays.toString(shut));
            } catch (IOException x) { throw new IllegalStateException(x); }
            fact("and whoever keeps the land is told of it once", faded == 1, faded);
        });
        shot("32-dark-wheel");
        act("let it go", () -> { leaving = Beyond.Left.NO; door.cancel(); });
        until("closed", 60, () -> of("Sessions", "back") == null);
        ticks(5);
        act("nothing", () -> fact("then nothing is chosen, and the wheel is as before", door.state().stage() == Beyond.Stage.NOTHING && open(worlds()), door.state()));
        act("once more", () -> door.choose(new Beyond.Save("w0")));
        add("until open", this::isOpen);
        ticks(60);
        act("open again", () -> fact("the same world opens again as any other", isReady(), door.state()));
        shot("33-again");
        // whoever comes out of it into the niche itself
        act("no step", () -> leaving = Beyond.Left.OPEN);
        spot(0.5, -0.6, 180, 0);
        act("as if it began only now", () -> leaving = Beyond.Left.FADES);
        act("and it opens", () -> { stepsBack = true; leaving = Beyond.Left.OPEN; });
        ticks(20);
        act("not at once", () -> fact("whoever arrives in the niche isn't taken back at once", door.inCastle(), door.state()));
        spot(0.5, 1, 180, 0);
        ticks(5);
        act("the words", () -> fact("over the door stands that one may step through", !(boolean) get(orbs, "out"), ""));
        act("fading", () -> leaving = Beyond.Left.FADES);
        spot(0.5, -0.6, 180, 0);
        ticks(5);
        act("too late", () -> fact("once the land fades no step counts", door.inCastle(), door.state()));
        spot(0.5, 1, 180, 0);
        act("open once more", () -> leaving = Beyond.Left.OPEN);
        ticks(5);
        act("into the door", () -> MC.player.connection.sendCommand("doorspot 0.5 -0.6 180.0 0.0"));
        until("back in the world", 10, () -> !door.inCastle());
        act("stepped back", () -> { fact("a step leads back into the world that was left", !door.inCastle() && MC.level != null, door.state()); leaving = Beyond.Left.NO; stepsBack = false; });
        ticks(20);
        again();
    }

    // ---------------------------------------------------------------- the night, the stars and the gold of the castle's own door

    /** The same as on the wheel: how far a world is, the scene says itself. Only at the end a real one is opened. */
    private void stars() {
        section++;
        spot(0.5, 4.5, 180, 0);
        ticks(20);
        shot("50-night");
        judged("a closed door is a deep blue night, and never black", () -> {
            int[] c = mean(-130, -60, 130, 150);
            return new Seen(c[2] > 24 && c[2] < 120 && c[2] > c[0] + 12, java.util.Arrays.toString(c));
        });
        film("50-twinkle", 120, 20, n -> { });
        act("twinkles", () -> { int n = changed("50-twinkle-01", "50-twinkle-05"); fact("its stars twinkle and drift", n > 150, n + " points changed"); });
        act("plant the fault", () -> still = true);
        film("50-still", 120, 20, n -> { });
        act("control", () -> { still = false; int n = changed("50-still-01", "50-still-05"); fact("control: not so when they stand still", n < 20, n + " points changed"); });
        act("the frame", () -> { double h = gilded("50-night"); fact("and there is no gold on its frame", h < 0.3, h); });

        double[] in = new double[3];
        double[] far = {0.3, 0.5, 0.9};
        for (int k = 0; k < 3; k++) {
            int i = k;
            String name = "51-at-" + Math.round(far[i] * 100);
            state("it loads", Beyond.Stage.LOADING, far[i]);
            ticks(80);
            shot(name);
            act("how high", () -> {
                double level = opening().level(), want = Math.min(level * 7.6 - 0.2, 4.6), h = gilded(name);
                in[i] = golden(name, -150, -60, 150, 160);
                if (i == 1) named(name);
                fact("the gold on the frame stands as high as the world has come: " + far[i], Math.abs(h - want) < 0.8 && Math.abs(level - far[i]) < 0.06, h + " blocks, wanted " + want + " at " + level);
            });
        }
        act("more and more", () -> fact("and the more of it there is, the more gold whirls in the door", in[0] < in[1] && in[1] < in[2] && in[2] > 0.1, java.util.Arrays.toString(in)));
        act("plant the fault", () -> unlaid = true);
        ticks(3);
        shot("51-no-frame");
        act("control", () -> { unlaid = false; double h = gilded("51-no-frame"); fact("control: not so when nothing is laid on the stones", h < 0.3, h); });
        film("52-whirls", 60, 5, n -> { });

        // from elsewhere in the hall
        spot(-3.5, 2.5, -130, 0);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(5);
        shot("53-from-the-side");
        spot(0.5, 0.8, 180, 0);
        ticks(5);
        shot("53-from-close");
        spot(0.5, 8, 180, 0);
        ticks(5);
        shot("53-from-afar");
        spot(0.5, 4.5, 180, 0);
        ticks(5);

        film("54-another", 36, 3, n -> { if (n == 6) says(Beyond.Stage.LOADING, "w2", 0); });
        act("runs down", () -> {
            List<Double> h = new ArrayList<>();
            for (int i = 0; i < 12; i++) h.add(gilded(String.format(Locale.ROOT, "54-another-%02d", i)));
            long between = h.stream().filter(x -> x > 0.5 && x < 3.5).count();
            fact("for another world the gold runs back down the frame, and doesn't vanish at once", h.get(0) > 3.5 && h.get(11) < 0.5 && between >= 2, h);
        });

        state("nearly there", Beyond.Stage.LOADING, 0.95);
        ticks(80);
        film("55-opens", 240, 12, n -> { if (n == 2) says(Beyond.Stage.READY, "w1", 1); });
        act("opens", () -> {
            List<Double> g = new ArrayList<>();
            for (int i = 0; i < 20; i++) g.add(golden(String.format(Locale.ROOT, "55-opens-%02d", i), -130, 0, 130, 160));
            double most = g.stream().mapToDouble(x -> x).max().orElse(0);
            int full = g.indexOf(most);
            fact("once it is there gold fills the whole door, and nothing of it is left at the end", most > 0.8 && full > 2 && full < 15 && g.get(19) < 0.03, g);
            // how much gold there is in the middle and at the sides, while it opens
            List<String> said = new ArrayList<>();
            int holes = 0;
            for (int i = full + 1; i < 20; i++) {
                String p = String.format(Locale.ROOT, "55-opens-%02d", i);
                double middle = golden(p, -25, -65, 25, -15), sides = (golden(p, -130, 60, -90, 150) + golden(p, 90, 60, 130, 150)) / 2;
                if (middle < 0.1 && sides > 0.6) holes++;
                said.add(String.format(Locale.ROOT, "%.2f and %.2f", middle, sides));
            }
            fact("it opens from its middle while its sides are still gold", holes >= 1, said);
        });
        act("give it up", door::cancel);
        ticks(40);

        act("choose", () -> door.choose(new Beyond.Save("w0")));
        int[] n = {0};
        add("until ready", () -> {
            if (waited % 20 == 0 && n[0] < 20) picture(String.format(Locale.ROOT, "56-loading-%02d", n[0]++));
            return isReady();
        });
        film("57-opens", 240, 12, i -> { });
        add("until open", this::isOpen);
        ticks(40);
        shot("58-open");
        act("a world", () -> {
            int[] c = mean(-60, -60, 60, 60), mist = {201, 214, 231};
            int off = 0;
            for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(c[k] - mist[k]));
            fact("and a real world is seen in it, no night and no mist", c[0] + c[1] + c[2] > 180 && off > 30, java.util.Arrays.toString(c));
        });
        act("nothing over it", () -> {
            named("58-open");
            // that world has a tower of gold in its middle and brown earth beside it. Its floor is grey
            double g = golden("58-open", -130, 75, 130, 160);
            fact("no gold is left over the world", g < 0.02, g);
        });
        spot(0.5, 8, 180, 0);
        ticks(5);
        shot("58-from-afar");
        spot(0.5, 4.5, 180, 0);
        act("put away", door::cancel);
        film("59-put-away", 40, 4, i -> { });
    }

    /** What share of the points there are gold, darkest and palest left out. From the middle of the picture. */
    private static double golden(String name, int x0, int y0, int x1, int y1) {
        try (NativeImage i = read(name)) { return golden(i, x0, y0, x1, y1); } catch (IOException x) { throw new IllegalStateException(x); }
    }
    private static double golden(NativeImage i, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int px = x0; px < x1; px++) for (int py = y0; py < y1; py++) {
            int p = i.getPixelRGBA(i.getWidth() / 2 + px, i.getHeight() / 2 + py), r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
            if (r > 130 && r >= g && r > b + 60) n++;
        }
        return n / (double) ((x1 - x0) * (y1 - y0));
    }

    /** How high the gold stands on the left side of the frame, in blocks over the sill, seen from where one arrives. Sparks are too few to count. */
    private static double gilded(String name) {
        try (NativeImage i = read(name)) {
            // a block there is so many points large, in the game's own field of view
            double block = i.getHeight() / 2.0 / Math.tan(Math.toRadians(35)) / 4.5, high = 0;
            for (double u = 0; u < 4.55; u += 0.1) {
                if (golden(i, (int) (-2.45 * block), (int) ((1.62 - u - 0.1) * block), (int) (-1.55 * block), (int) ((1.62 - u) * block)) > 0.13) high = u + 0.1;
            }
            return high;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** The white name over the door, seen from where one arrives: it, and so all that hangs under it, stands whole in the picture. */
    private static void named(String name) {
        try (NativeImage i = read(name)) {
            int top = -1, foot = -1;
            for (int y = 0; y < 48; y++) {
                int white = 0;
                for (int x = i.getWidth() / 2 - 150; x < i.getWidth() / 2 + 150; x++) {
                    int p = i.getPixelRGBA(x, y), r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
                    if (Math.min(r, Math.min(g, b)) > 160 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 22) white++;
                }
                // a star or a spark is only a few points wide
                if (white < 12) continue;
                if (top < 0) top = y;
                foot = y;
            }
            fact("the name over the door stands whole in the picture from where one arrives: " + name, top >= 9 && foot - top >= 12, "from " + top + " to " + foot + " points under its upper edge");
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** How many points in the door are clearly others in the second picture. */
    private static int changed(String one, String two) {
        try (NativeImage a = read(one); NativeImage b = read(two)) {
            int n = 0;
            for (int px = -130; px < 130; px++) for (int py = -60; py < 150; py++) {
                int p = a.getPixelRGBA(a.getWidth() / 2 + px, a.getHeight() / 2 + py), q = b.getPixelRGBA(b.getWidth() / 2 + px, b.getHeight() / 2 + py);
                if (Math.abs((p & 255) - (q & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p >> 16 & 255) - (q >> 16 & 255)) > 60) n++;
            }
            return n;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- a door that stands free in the world

    /** The one that somebody else came by, as seen from where one comes out. */
    private Doorway theirs() { return new Doorway(came, cameYaw, Doorway.CASTLE.wide(), Doorway.CASTLE.high(), Doorway.CASTLE.deep()); }
    private void theirs(int id, boolean goes) { doors = List.of(new Beyond.Standing(id, came, cameYaw, false, goes, Util.getNanos())); }

    /** So far beside and before it, turned by so much from the way one comes out. */
    private void beside(double right, double ahead, float turn) {
        command("tp", () -> {
            Vec3 p = theirs().point(right, 0, ahead);
            return String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f 0", p.x, p.y, p.z, cameYaw + turn);
        });
        ticks(20);
    }

    private static int black(String name) {
        try (NativeImage i = read(name)) {
            int n = 0;
            for (int x = 0; x < i.getWidth(); x++) for (int y = 0; y < i.getHeight(); y++) if ((i.getPixelRGBA(x, y) & 0xF8F8F8) == 0) n++;
            return n;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** How many points have the colour of the mist. At night nothing else has it. */
    private static int mist(String name) {
        try (NativeImage i = read(name)) {
            int n = 0;
            for (int x = 0; x < i.getWidth(); x++) for (int y = 0; y < i.getHeight(); y++) {
                int p = i.getPixelRGBA(x, y);
                if (Math.abs((p & 255) - 199) < 18 && Math.abs((p >> 8 & 255) - 212) < 18 && Math.abs((p >> 16 & 255) - 230) < 18) n++;
            }
            return n;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
    /** So many points may have the mist's colour by chance. The whole door has 130,000. */
    private static final int STRAY = 50;

    private static List<Integer> mist(String film, int pictures) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < pictures; i++) l.add(mist(String.format(Locale.ROOT, "%s-%02d", film, i)));
        return l;
    }

    /** The colours of its stones to the left and right of the opening and above it, in a picture taken from where the player stands. */
    private List<int[]> stones(String name) {
        try (NativeImage i = read(name)) {
            List<int[]> l = new ArrayList<>();
            for (double[] at : new double[][] {{-2, 1.5}, {2, 1.5}, {0, 4.1}, {-2, 4.1}}) l.add(colour(i, worlds(), theirs().point(at[0], at[1], 0.5)));
            return l;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
    /** How far apart two lists of colours are, in the middle of their places. */
    private static int away(List<int[]> a, List<int[]> b) {
        int n = 0;
        for (int i = 0; i < a.size(); i++) for (int k = 0; k < 3; k++) n += Math.abs(a.get(i)[k] - b.get(i)[k]);
        return n / a.size();
    }

    /** Where the player came into the world. */
    private void at(String c) { command(c, () -> String.format(Locale.ROOT, "execute positioned %.3f %.3f %.3f run %s", came.x, came.y, came.z, c)); }

    private void mistIs(String what, boolean lit) {
        int[] want = lit ? new int[] {199, 212, 230} : new int[] {43, 61, 92};
        act(what, () -> {
            int[] c = mean(-60, -60, 60, 60);
            fact(what, Math.abs(c[0] - want[0]) < 12 && Math.abs(c[1] - want[1]) < 12 && Math.abs(c[2] - want[2]) < 12, Arrays.toString(c) + ", wanted " + Arrays.toString(want));
        });
    }

    /** Somebody else's door: it fades in, holds mist from both sides, is in nobody's way, and shrinks to a point. */
    private void free() {
        section++;
        for (String c : new String[] {"fill ~-9 ~ ~-9 ~9 ~5 ~9 air", "kill @e[type=!player]"})
            command(c, () -> String.format(Locale.ROOT, "execute positioned %.3f %.3f %.3f run %s", came.x, came.y, came.z, c));
        command("time set 6000");
        beside(0, 4.5, 180);
        ticks(60);
        shot("40-before");
        time("before the place where a door will stand", 120);
        film("41-comes", 80, 4, n -> { if (n == 2) theirs(1, false); });
        act("came", () -> {
            List<Integer> off = new ArrayList<>();
            for (int i = 0; i < 10; i++) try (NativeImage p = read(String.format(Locale.ROOT, "41-comes-%02d", 2 * i))) {
                int[] c = mean(p, -60, -60, 60, 60);
                off.add(Math.abs(c[0] - 199) + Math.abs(c[1] - 212) + Math.abs(c[2] - 230));
            } catch (IOException x) { throw new IllegalStateException(x); }
            boolean on = true;
            for (int i = 1; i < 10; i++) on &= off.get(i) <= off.get(i - 1) + 12;
            fact("a door in the world fades in evenly until there is mist in it", on && off.get(3) > off.get(9) && off.get(3) < off.get(0) && off.get(9) < 30, "away from the mist's colour: " + off);
        });
        ticks(20);
        shot("41-stands");
        act("its stones", () -> {
            StringBuilder s = new StringBuilder();
            boolean all = true;
            List<int[]> before = stones("40-before"), now = stones("41-stands");
            for (int i = 0; i < now.size(); i++) {
                int[] was = before.get(i), is = now.get(i);
                int most = Math.max(is[0], Math.max(is[1], is[2])), least = Math.min(is[0], Math.min(is[1], is[2]));
                all &= away(List.of(was), List.of(is)) > 30 && most - least < 40;
                s.append(Arrays.toString(was)).append(" to ").append(Arrays.toString(is)).append("; ");
            }
            fact("and its stones stand round it, grey as in the castle", all, s);
        });
        act("its stones come", () -> {
            List<int[]> last = stones("41-stands");
            List<Integer> off = new ArrayList<>();
            for (int i = 0; i < 20; i++) off.add(away(stones(String.format(Locale.ROOT, "41-comes-%02d", i)), last));
            int leap = 0;
            boolean on = true;
            for (int i = 1; i < 20; i++) {
                on &= off.get(i) <= off.get(i - 1) + 12;
                leap = Math.max(leap, off.get(i - 1) - off.get(i));
            }
            fact("its stones fade in with the mist, and never all at once", on && off.get(0) > 30 && leap < 0.3 * off.get(0) && off.get(8) < 0.6 * off.get(0), "away from how they stand: " + off);
        });
        time("with somebody's door before the eye", 120);
        beside(3.2, 3.2, 225);
        shot("42-aslant");
        beside(0.9, 1.1, 190);
        shot("42-near");
        beside(0, -4.5, 0);
        shot("43-behind");
        near("there is mist in it from behind too", new int[] {199, 212, 230}, 18, -60, -60, 60, 60);
        command("time set 18000");
        beside(0, 4.5, 180);
        ticks(60);
        shot("44-night");
        mistIs("at night the mist in it dims to a faint glow", false);
        command("time set 6000");
        at("fill ~-10 ~-1 ~-10 ~10 ~7 ~10 stone hollow");
        ticks(60);
        shot("44-cave");
        mistIs("and in a dark cave by day too", false);
        // what follows is played in there: with a light as bright as day nothing round the door has the mist's colour
        at("setblock ~ ~1 ~ light[level=15]");
        ticks(40);
        shot("44-lamp");
        mistIs("and with a lamp beside it the mist is bright again", true);
        // through it from behind, and back from before it
        for (float turn : new float[] {0, 180}) {
            double way = turn == 0 ? 1 : -1;
            beside(0.4, -3 * way, turn);
            takeTheMouse();
            double[] to = {0};
            act("walk", () -> MC.options.keyUp.setDown(true));
            until("past it", 8, () -> (to[0] = theirs().place(MC.player.position()).ahead()) * way > 1);
            act("stop", () -> { MC.options.keyUp.setDown(false); fact("anybody walks through somebody else's door as through air, " + (turn == 0 ? "from behind" : "from before it"), to[0] * way > 1 && !door.inCastle() && MC.getSingleplayerServer() != null, to[0]); });
            ticks(10);
        }
        act("none", () -> doors = List.of());
        beside(0, 4.5, 180);
        shot("45-none");
        act("put it there", () -> theirs(2, false));
        ticks(60);
        film("46-goes", 40, 4, n -> { if (n == 3) theirs(2, true); });
        act("went", () -> {
            List<Integer> n = mist("46-goes", 10);
            boolean less = true;
            for (int i = 1; i < 10; i++) less &= n.get(i) <= n.get(i - 1) + 50;
            fact("at its end it shrinks from picture to picture, and nothing is left of it", less && n.get(0) > 5000 && n.get(4) < n.get(0) && n.get(4) > 0 && n.get(9) < STRAY, n);
        });
        ticks(10);
        shot("47-gone");
        act("gone", () -> same("and the land behind it is as it was", "45-none", "47-gone", true));
        act("none again", () -> doors = List.of());
        ticks(5);
        film("48-runs", 120, 6, n -> { if (n == 2) theirs(3, false); if (n == 20) theirs(3, true); });
        act("ran", () -> {
            List<Integer> n = mist("48-runs", 20);
            fact("a door whose owner has run on comes whole before it goes", n.stream().mapToInt(i -> i).max().orElse(0) > 5000 && n.get(19) < STRAY, n);
        });
        act("no more", () -> doors = List.of());
    }

    /** Where no server may be started: the world is opened from the game's own title, and its player never was in a castle. */
    private void withoutACastle() {
        act("open as always", () -> MC.createWorldOpenFlows().openWorld("w5", () -> { }));
        until("in the world", 240, () -> MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && !MC.getSingleplayerServer().getPlayerList().getPlayers().isEmpty() && MC.screen == null);
        act("where they came in", () -> { came = MC.player.position(); cameYaw = MC.player.getYRot(); });
        // with the pack's shaders they are made while the first pictures are drawn
        ticks(200);
    }

    /** Somebody joins the player's world and comes by their own door. Nothing is put there by hand: it goes the whole way, over the server and back. */
    private void others() {
        section++;
        Guest[] guest = {null};
        int[] went = {-1};
        double[] away = {0};
        act("open to others", () -> {
            try {
                // only the server's own mark for it: no port is opened on the computer for this
                Field port = IntegratedServer.class.getDeclaredField("publishedPort");
                port.setAccessible(true);
                port.setInt(MC.getSingleplayerServer(), 1);
            } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        });
        // what is killed would leave its meat and wool there, and whoever joins would be seen on their way from where a world begins
        for (String c : new String[] {"fill ~-9 ~ ~-9 ~9 ~5 ~9 air", "gamerule doMobLoot false", "gamerule doMobSpawning false", "gamerule spawnRadius 0", "setworldspawn ~ ~ ~", "kill @e[type=!player]"}) at(c);
        command("time set 3000");
        // no hand, no bar and no chat in the picture, and names are still drawn
        command("gamemode spectator");
        act("nothing before the picture", () -> bare = true);
        beside(3.4, 7.5, 208);
        ticks(100);
        act("as Wicket says", () -> doors = null);
        act("before", () -> fact("before anybody comes no door stands there", door.standing(1).isEmpty(), door.standing(1)));
        film("61-comes", 80, 4, n -> {
            if (n != 2) return;
            var s = MC.getSingleplayerServer();
            s.execute(() -> {
                guest[0] = Guest.join(s, "Guest", true);
                guest[0].stands(came, cameYaw);
                guest[0].comesByDoor();
            });
        });
        ticks(20);
        act("it stands", () -> {
            List<Beyond.Standing> l = door.standing(1);
            Beyond.Standing d = l.size() == 1 ? l.get(0) : null;
            fact("somebody comes by their door: it stands where they are, and it isn't the player's", d != null && !d.own() && !d.goes() && d.sill().distanceTo(came) < 0.01 && Math.abs(net.minecraft.util.Mth.wrapDegrees(d.yaw() - cameYaw)) < 0.1, l);
        });
        shot("62-stands");
        // the plate behind their name, made black for two pictures: with it, and with one that can't be seen
        double[] wasDark = {0};
        boolean[] wasChat = {false};
        act("a black plate", () -> {
            wasDark[0] = MC.options.textBackgroundOpacity().get();
            wasChat[0] = MC.options.backgroundForChatOnly().get();
            MC.options.backgroundForChatOnly().set(false);
            MC.options.textBackgroundOpacity().set(1.0);
        });
        ticks(4);
        shot("62-plate-black");
        act("no plate", () -> MC.options.textBackgroundOpacity().set(0.0));
        ticks(4);
        shot("62-plate-none");
        act("plates as they were", () -> {
            MC.options.textBackgroundOpacity().set(wasDark[0]);
            MC.options.backgroundForChatOnly().set(wasChat[0]);
            int with = black("62-plate-black"), without = black("62-plate-none");
            fact("the plate behind their name lies before the mist", with - without > 250, with + " black points with it, " + without + " without");
        });
        // a name without light, before the mist as it is at night
        command("time set 18000");
        ticks(60);
        shot("62-at-night");
        command("time set 3000");
        ticks(60);
        film("63-steps-out", 120, 4, n -> {
            double on = Math.min(4, n * 0.05);
            guest[0].player.server.execute(() -> guest[0].stands(theirs().point(0, 0, on), cameYaw));
            if (went[0] < 0 && door.standing(1).stream().allMatch(Beyond.Standing::goes)) { went[0] = n; away[0] = on; }
        });
        act("it goes", () -> fact("it goes once they are two blocks away", went[0] > 0 && away[0] >= 2 && away[0] < 4, "gone at picture " + went[0] + ", " + away[0] + " blocks"));
        ticks(80);
        act("gone", () -> fact("and nothing is left of it", door.standing(1).isEmpty(), door.standing(1)));
        shot("64-gone");
        act("they leave", () -> guest[0].player.server.execute(guest[0]::leave));
        command("gamemode creative");
        act("as it was", () -> bare = false);
        ticks(10);
    }

    private static List<String> heard() {
        try { return Files.exists(DoorLook.shared("heard.txt")) ? Files.readAllLines(DoorLook.shared("heard.txt")) : List.of(); } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** And the other way round, over a real line: the player walks to a server, the castle's own under its address, where somebody else is. */
    private void onAServer() {
        section++;
        again();
        act("somebody is there", () -> MC.player.connection.sendCommand("doorwatch 3.5 2.5 90"));
        act("choose", () -> {
            try {
                door.choose(new Beyond.Server(new ServerData("The castle itself", "127.0.0.1:" + Room.ready(castleDir).orElseThrow(), ServerData.Type.OTHER)));
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        add("until open", this::isOpen);
        act("nothing yet", () -> fact("in the castle nobody is told of a door", heard().isEmpty(), heard()));
        spot(0.5, 2.5, 180, 0);
        act("walk", () -> MC.options.keyUp.setDown(true));
        until("through the door", 20, () -> !door.inCastle());
        act("stand", () -> MC.options.keyUp.setDown(false));
        until("on the server", 60, () -> MC.level != null && MC.player != null && MC.getCurrentServer() != null && MC.screen == null);
        ticks(40);
        Vec3[] sill = {null};
        float[] yaw = {0};
        act("there", () -> {
            List<Beyond.Standing> l = door.standing(1);
            fact("on a server the player's own door stands where they came, and leads nowhere", l.size() == 1 && l.get(0).own() && !l.get(0).goes() && l.get(0).sill().distanceTo(MC.player.position()) < 0.5 && !door.mayGoBack(), l + ", " + MC.player.position());
            fact("the other one was told that it comes", heard().size() == 1 && heard().get(0).startsWith("COMES"), heard());
            sill[0] = l.get(0).sill();
            yaw[0] = l.get(0).yaw();
        });
        by("beside it", sill, yaw, 1.5, 180);
        shot("65-own");
        act("still", () -> fact("a block and a half away it stands", door.standing(1).stream().noneMatch(Beyond.Standing::goes) && door.standing(1).size() == 1 && heard().size() == 1, heard()));
        by("away from it", sill, yaw, 4, 180);
        act("went", () -> fact("farther away it goes, for both of them", door.standing(1).stream().allMatch(Beyond.Standing::goes) && heard().size() == 2 && heard().get(1).startsWith("GOES"), heard() + ", " + door.standing(1)));
        ticks(80);
        // the other one stands where the player came, and comes by a door of theirs
        act("the other", () -> MC.player.connection.sendCommand(String.format(Locale.ROOT, "doorwatch %.2f %.2f %.1f", sill[0].x, sill[0].z, yaw[0])));
        ticks(10);
        act("the other's door", () -> MC.player.connection.sendCommand("doorcomes"));
        ticks(40);
        act("seen", () -> {
            List<Beyond.Standing> l = door.standing(1);
            fact("somebody else's door is seen over a real line", l.size() == 1 && !l.get(0).own() && !l.get(0).goes() && l.get(0).sill().distanceTo(sill[0]) < 1.1, l);
        });
        shot("66-theirs");
        act("the other goes on", () -> MC.player.connection.sendCommand(String.format(Locale.ROOT, "doorwatch %.2f %.2f %.1f", sill[0].x + 3, sill[0].z + 3, yaw[0])));
        ticks(10);
        act("goes", () -> fact("and goes with them", door.standing(1).stream().allMatch(Beyond.Standing::goes), door.standing(1)));
    }

    /** So far before the player's own door, turned by so much from the way one comes out of it. */
    private void by(String name, Vec3[] sill, float[] yaw, double ahead, float turn) {
        act(name, () -> {
            Vec3 p = new Doorway(sill[0], yaw[0], Doorway.CASTLE.wide(), Doorway.CASTLE.high(), Doorway.CASTLE.deep()).point(0, 0, ahead);
            MC.player.connection.sendCommand(String.format(Locale.ROOT, "doorspot %.3f %.3f %.1f 0", p.x, p.z, yaw[0] + turn));
        });
        ticks(20);
    }

    /** Whoever steps through while the one over there falls goes on falling as fast, without a stop or a jump of the picture. */
    private void falls() {
        section++;
        double[] fast = {0}, high = {0, 0};
        int[] when = {0};
        act("choose", () -> door.choose(new Beyond.Save("w0")));
        add("until open", this::isOpen);
        spot(0.5, 1.2, 180, 0);
        act("lift them", () -> {
            IntegratedServer s = (IntegratedServer) get(of("Sessions", "back"), "server");
            s.execute(() -> {
                ServerPlayer p = s.getPlayerList().getPlayers().get(0);
                p.setPos(p.position().add(0, 40, 0));
            });
        });
        // long enough to fall fast, and far from the ground
        ticks(12);
        takeTheMouse();
        film("34-falls", 60, 6, n -> {
            if (n == 1) MC.options.keyUp.setDown(true);
            if (door.inCastle()) { high[0] = wayIn.at().y; return; }
            if (when[0] != 0) return;
            when[0] = n;
            fast[0] = MC.player.getDeltaMovement().y;
            high[1] = MC.player.yo;
        });
        act("let go", () -> MC.options.keyUp.setDown(false));
        act("fell on", () -> fact("one who falls over there goes on falling as fast when the player steps through", when[0] > 0 && fast[0] < -0.45 && Math.abs(high[0] - high[1]) < 3, "picture " + when[0] + ", " + fast[0] + " blocks a tick, from " + high[0] + " to " + high[1]));
        ticks(40);
    }

    /** What the door says when it doesn't open. Both are put there by hand: how they come about is the other trial's matter. */
    private void words() {
        section++;
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2.6, 0)));
        act("it was lost", () -> put(door, "state", new Beyond.State(Beyond.Stage.FAILED, new Beyond.Save("w2"), 0.4, Component.translatable(Word.LOST.key()))));
        ticks(20);
        shot("15-lost");
        act("give it up", door::cancel);
        act("no way", () -> put("Beside", "open", false));
        ticks(10);
        shot("15-no-way");
        ready(this::worlds, null);
        look("plus", () -> sign(worlds(), 1));
        click(LEFT);
        until("the game's page for a new world", 60, () -> is("CreateWorldScreen"));
        act("leave it", () -> MC.screen.onClose());
        ticks(10);
        act("no menu", () -> fact("with no way through the door plus opens the game's own page", inside() && grown() == 0, fresh()));
        act("a way", () -> put("Beside", "open", true));
    }

    /** What the door costs: the time from one picture to the next, with nothing beside the castle, with a world in view and with one behind the back. */
    private void frames() {
        section++;
        ready(this::worlds, null);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        ticks(40);
        time("the castle with a wheel open", 400);
        act("shut the wheel", () -> call(worlds(), "close"));
        ticks(20);
        time("the castle alone", 400);
        act("choose", () -> door.choose(new Beyond.Save("w5")));
        add("until open", this::isOpen);
        ticks(100);
        time("a world in view", 400);
        spot(0.5, 4.5, 0, 0);
        ticks(20);
        time("a world behind the back", 400);
        spot(0.5, 4.5, 180, 0);
    }

    /** With Iris and the pack's own shaders and settings. What the player does is the same, so this looks at the pictures. */
    private void shaders() {
        section++;
        // the pack's shaders are made while the first pictures are drawn
        ticks(100);
        act("with shaders", () -> fact("control: a shader pack draws the castle", packInUse(), ""));
        orbSeen("20");
        rim("20");
        film("20-still-alone", 8, 1, n -> { });
        shut();
        mist();
        ready(this::worlds, null);
        spot(-1.2, 2.6, 150, 0);
        look("the centre", () -> tile(worlds(), 0));
        ticks(10);
        act("the words", () -> fact("close up the name has come down to the world in the centre", low() == 1, low()));
        shot("23-wheel-near");
        spot(0.5, 4.5, 180, 0);
        arm("23");
        gold();
        loaded();
        spot(0.5, 4.5, 180, 0);
        ticks(20);
        film("20-still-with-a-world", 8, 1, n -> { });
        seen();
        act("shut the wheel", () -> call(worlds(), "close"));
        ticks(20);
        // from farther aside the end of the wall is rightly seen: it reaches beyond the plane
        view("19-beside-an-orb", -3, 2, 243, 0);
        spot(0.5, 4.5, 180, 0);
        frames();
        switched();
        through();
        act("turn round", () -> MC.player.setYRot(MC.player.getYRot() + 180));
        ticks(10);
        act("behind", () -> {
            picture("16-behind");
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { fact("control: the wall, the sheep and the box behind the player are magenta in these colours too", magenta(i) > 5000, magenta(i) + " points"); }
        });
        direct();
        act("without shaders", () -> shaders(false));
        ticks(80);
        shot("22-direct-without");
        act("alike", () -> same("switched off while a world stood in the door: near a direct look without shaders", "22-door-without", "22-direct-without", true));
        act("control", () -> same("control: with shaders the direct look is another picture", "21-direct", "22-direct-without", false));
    }

    /** A door to a server, which nobody can look into. */
    private void mist() {
        section++;
        ready(this::servers, "Nobody home");
        look("the centre", () -> tile(servers(), 0));
        click(LEFT);
        ticks(20);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 2, 0)));
        add("until open", this::isOpen);
        ticks(5);
        shot("13-door-to-a-server");
        near("the door to a server is filled with bright mist", new int[] {201, 214, 231}, 14, -60, -60, 60, 60);
        act("give it up", door::cancel);
        ticks(20);
    }

    /** The shader pack is switched off and on again while a world is seen in the door. */
    private void switched() {
        section++;
        spot(0.5, 4.5, 180, 0);
        ticks(40);
        shot("22-door-before");
        act("switch it off", () -> shaders(false));
        ticks(80);
        act("off", () -> fact("control: the shader pack is off now", !packInUse(), ""));
        shot("22-door-without");
        stays();
        orbSeen("22-without");
        act("switch it on", () -> shaders(true));
        ticks(80);
        act("on", () -> fact("control: and on again", packInUse(), ""));
        orbSeen("22-again");
        spot(0.5, 4.5, 180, 0);
        ticks(40);
        shot("22-door-again");
        act("alike", () -> same("switched off and on, the door shows what it showed before", "22-door-before", "22-door-again", true));
    }

    /**
     * Without a shader pack the menus are drawn while Iris still holds back what stands in the castle. Seen along the wall, since
     * towards the door the fault changes nothing: there the eye looks straight ahead. In that dark corner the gold measures 124, 109, 39
     * and the bare wall 35, 30, 25.
     */
    private void stays() {
        spot(-3, 2, 243, 0);
        act("a block of gold is shown there", () -> MC.player.connection.sendCommand("doorthing 0 101 2"));
        ticks(20);
        act("look at it", () -> aim(new Vec3(0.5, 101.5, 2.5)));
        ticks(5);
        shot("22-thing");
        judged("what stands in the castle is seen where it stands", () -> { int[] c = mean(-20, -20, 20, 20); return new Seen(c[0] - c[2] > 50 && c[0] > 80, java.util.Arrays.toString(c)); }, on -> theirs = on);
        act("take it away", () -> MC.player.connection.sendCommand("doorthing 0 -60 2"));
        ticks(20);
        act("gone", () -> { int[] c = mean(-20, -20, 20, 20); fact("control: that was the thing and not the wall behind it", c[0] - c[2] < 30, java.util.Arrays.toString(c)); });
        spot(0.5, 4.5, 180, 0);
    }

    /** The orb that is looked at is green on the screen. The stones behind it are not. */
    private void orbSeen(String name) {
        look("the left orb", () -> stand(worlds()).middle());
        ticks(15);
        shot(name + "-orb-seen");
        judged("the orb that is looked at is green on the screen", () -> { int[] c = mean(-20, 10, 20, 30); return new Seen(c[1] > c[0] + 10, "red " + c[0] + ", green " + c[1]); });
    }

    /** An orb from close by. What it does to the picture grows less towards its end from point to point, and nowhere at once. */
    private void rim(String name) {
        section++;
        spot(-1.5, 2.1, 150, 0);
        look("the left orb", () -> stand(worlds()).middle());
        ticks(15);
        shot(name + "-rim");
        act("take it away", () -> undrawn = true);
        ticks(3);
        shot(name + "-rim-bare");
        act("plant the fault", () -> { undrawn = false; hard = true; });
        ticks(3);
        shot(name + "-rim-hard");
        act("soft", () -> {
            hard = false;
            double soft = edge(name + "-rim", name + "-rim-bare"), edge = edge(name + "-rim-hard", name + "-rim-bare");
            fact("an orb has no edge: it fades out over many points of the screen", soft < 0.15, soft + " of its strength from one point to the next at the most");
            fact("control: one that doesn't fade has an edge", edge > 0.3, edge);
        });
        spot(0.5, 4.5, 180, 0);
    }

    /** The largest step from one point outwards to the next in what the orb changes in the picture, as a share of the most it changes. All the way round together, so that the stones behind it don't count. */
    private double edge(String with, String without) {
        try (NativeImage a = read(with); NativeImage b = read(without)) {
            Vec3 middle = stand(worlds()).middle();
            double most = 0, step = 0, was = -1, r = Feel.ORB * scale(a, worlds(), middle);
            for (int out = (int) (0.4 * r); out < 1.5 * r; out++) {
                double sum = 0;
                for (int k = 0; k < 360; k++) {
                    int x = (int) Math.round(a.getWidth() / 2.0 + out * Math.cos(Math.toRadians(k))), y = (int) Math.round(a.getHeight() / 2.0 + out * Math.sin(Math.toRadians(k)));
                    int p = a.getPixelRGBA(x, y), q = b.getPixelRGBA(x, y);
                    for (int c = 0; c < 24; c += 8) sum += Math.abs((p >> c & 255) - (q >> c & 255));
                }
                if (was >= 0) step = Math.max(step, Math.abs(sum - was));
                was = sum;
                most = Math.max(most, sum);
            }
            return step / most;
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    // ---------------------------------------------------------------- what is on the screen

    /** So many points of the picture one metre is there. */
    private static double scale(NativeImage i, Object menu, Vec3 at) {
        Camera c = MC.gameRenderer.getMainCamera();
        return i.getHeight() / 2.0 / Math.tan(Math.toRadians((double) get(menu, "half"))) / at.subtract(c.getPosition()).toVector3f().dot(c.getLookVector());
    }
    /** The colour of the picture at a place in the room. */
    private static int[] colour(NativeImage i, Object menu, Vec3 at) {
        Camera c = MC.gameRenderer.getMainCamera();
        Vector3f d = at.subtract(c.getPosition()).toVector3f();
        double scale = scale(i, menu, at);
        int p = i.getPixelRGBA((int) Math.floor(i.getWidth() / 2.0 - d.dot(c.getLeftVector()) * scale), (int) Math.floor(i.getHeight() / 2.0 - d.dot(c.getUpVector()) * scale));
        return new int[] {p & 255, p >> 8 & 255, p >> 16 & 255};
    }
    private static int[] colour(Object menu, Vec3 at) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { return colour(i, menu, at); }
    }

    private record Seen(boolean ok, String detail) {}

    /** A fact about the picture, and its planted fault: with nothing drawn it must not hold. */
    private void judged(String what, Supplier<Seen> look) { judged(what, look, on -> undrawn = on); }
    private void judged(String what, Supplier<Seen> look, Consumer<Boolean> fault) {
        act(what, () -> { Seen s = look.get(); fact(what, s.ok, s.detail); });
        act("plant the fault", () -> fault.accept(true));
        ticks(3);
        act("control", () -> { Seen s = look.get(); fault.accept(false); fact("control: not so without what is drawn there: " + what, !s.ok, s.detail); });
        ticks(3);
    }

    /** A part of the screen, measured from its middle, has about this colour. */
    private void near(String what, int[] want, int by, int x0, int y0, int x1, int y1) {
        judged(what, () -> {
            int[] c = mean(x0, y0, x1, y1);
            boolean ok = true;
            for (int k = 0; k < 3; k++) ok &= Math.abs(c[k] - want[k]) <= by;
            return new Seen(ok, java.util.Arrays.toString(c) + ", wanted " + java.util.Arrays.toString(want));
        });
    }

    private static int[] mean(int x0, int y0, int x1, int y1) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { return mean(i, x0, y0, x1, y1); }
    }
    private static int[] mean(NativeImage i, int x0, int y0, int x1, int y1) {
        long[] sum = new long[3];
        for (int px = x0; px < x1; px++) for (int py = y0; py < y1; py++) {
            int p = i.getPixelRGBA(i.getWidth() / 2 + px, i.getHeight() / 2 + py);
            for (int k = 0; k < 3; k++) sum[k] += p >> 8 * k & 255;
        }
        int n = (x1 - x0) * (y1 - y0);
        return new int[] {(int) (sum[0] / n), (int) (sum[1] / n), (int) (sum[2] / n)};
    }

    /** Two pictures, compared where the open door lies when it is looked at from (0.5, 4.5): how many of its small squares have about the same colour. */
    private static void same(String what, String a, String b, boolean is) {
        try (NativeImage i = read(a); NativeImage j = read(b)) {
            int alike = 0, all = 0;
            for (int x = -120; x < 120; x += 10) for (int y = -120; y < 120; y += 10, all++) {
                int[] c = mean(i, x, y, x + 10, y + 10), d = mean(j, x, y, x + 10, y + 10);
                int off = 0;
                for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(c[k] - d[k]));
                if (off <= 20) alike++;
            }
            fact(what, is == alike > 0.8 * all, alike + " of " + all + " squares alike");
        } catch (IOException x) { throw new IllegalStateException(x); }
    }
    private static NativeImage read(String name) throws IOException {
        try (var in = Files.newInputStream(OUT.resolve("shots").resolve(name + ".png"))) { return NativeImage.read(in); }
    }

    /**
     * In the world that was seen in the door: what stood before the door over there is taken away, and one looks from where the eye
     * was then. The door must have shown the same.
     */
    private void direct() {
        section++;
        for (String c : new String[] {"fill ~-3 ~ ~-3 ~4 ~4 ~-2 air", "setblock ~ ~2 ~-1 air", "kill @e[type=!player]"})
            command(c, () -> String.format(Locale.ROOT, "execute positioned %.3f %.3f %.3f run %s", came.x, came.y, came.z, c));
        command("tp", () -> {
            Doorway.Arrival to = new Doorway.Arrival(came, cameYaw);
            Vec3 p = Doorway.CASTLE.through(stood, to);
            return String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f 0", p.x, p.y, p.z, Doorway.CASTLE.through(180F, to));
        });
        ticks(80);
        shot("21-direct");
        act("alike", () -> same("the open door shows what a direct look from the same place shows", "21-door", "21-direct", true));
        act("control", () -> same("control: not so with the view not drawn", "21-door-not-drawn", "21-direct", false));
    }

    private static boolean magenta(NativeImage i, int px, int py) {
        int p = i.getPixelRGBA(px, py), r = p & 255, g = p >> 8 & 255, b = p >> 16 & 255;
        return r > 70 && b > 60 && Math.abs(r - b) < 45 && g < 0.5 * Math.min(r, b);
    }
    private static int magenta(NativeImage i) {
        int n = 0;
        for (int px = 0; px < i.getWidth(); px++) for (int py = 0; py < i.getHeight(); py++) if (magenta(i, px, py)) n++;
        return n;
    }
    /** Only what is looked at through the doorway: the castle has a purple carpet of its own before it. */
    private static int magentaInTheDoor(NativeImage i, Object menu) {
        Camera c = MC.gameRenderer.getMainCamera();
        Vec3 eye = c.getPosition(), sill = Doorway.CASTLE.sill();
        double f = i.getHeight() / 2.0 / Math.tan(Math.toRadians((double) get(menu, "half")));
        int n = 0;
        for (int px = 0; px < i.getWidth(); px++) for (int py = 0; py < i.getHeight(); py++) {
            if (!magenta(i, px, py)) continue;
            double left = i.getWidth() / 2.0 - px - 0.5, up = i.getHeight() / 2.0 - py - 0.5;
            double x = c.getLookVector().x * f + c.getLeftVector().x * left + c.getUpVector().x * up, y = c.getLookVector().y * f + c.getLeftVector().y * left + c.getUpVector().y * up;
            double far = (sill.z - eye.z) / (c.getLookVector().z * f + c.getLeftVector().z * left + c.getUpVector().z * up), above = eye.y + far * y - sill.y;
            if (far > 0 && Math.abs(eye.x + far * x - sill.x) <= Doorway.CASTLE.wide() / 2 && above >= 0 && above <= Doorway.CASTLE.high()) n++;
        }
        return n;
    }

    private static Object iris(String name) {
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return c.getMethod(name).invoke(c.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static boolean packInUse() { return (boolean) iris("isShaderPackInUse"); }
    /** What Iris' own key does. */
    private static void shaders(boolean on) {
        try {
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(iris("getConfig"), on);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private void step() {
        through();
        direct();
        ontoAPillar();
        ontoALedge();
        greeted();
    }

    /** Through the door on foot, filmed. */
    private void through() {
        section++;
        act("choose", () -> { if (!new Beyond.Save("w5").equals(chosen())) door.choose(new Beyond.Save("w5")); });
        add("until open", this::isOpen);
        spot(0.5, 4.5, 180, 0);
        ticks(60);
        ClientLevel[] beyond = {null};
        Vec3[] to = {null, null};
        float[] yaw = {0, 0};
        int[] when = {0};
        act("the door", () -> { stood = MC.player.position(); picture("21-door"); undrawn = true; });
        ticks(3);
        act("and not drawn", () -> { picture("21-door-not-drawn"); undrawn = false; });
        ticks(3);
        act("remember", () -> { Beyond.View v = door.view(); beyond[0] = v.level(); to[0] = v.player().position(); yaw[0] = v.player().getYRot(); came = to[0]; cameYaw = yaw[0]; });
        takeTheMouse();
        film("16-walks", 120, 3, n -> {
            if (n == 1) MC.options.keyUp.setDown(true);
            if (when[0] == 0 && !door.inCastle()) {
                when[0] = n;
                to[1] = MC.player.position();
                yaw[1] = MC.player.getYRot();
            }
            if (when[0] != 0 && n == when[0] + 12) MC.options.keyUp.setDown(false);
        });
        act("on the other side", () -> {
            MC.options.keyUp.setDown(false);
            fact("walking through the door leads into the world that was seen in it", when[0] > 0 && MC.level == beyond[0] && !door.inCastle() && MC.getSingleplayerServer() != null, when[0] + ", " + MC.screen);
            fact("on a plain one walks on without a stop", to[1] != null && MC.player.position().distanceTo(to[1]) > 0.5, to[1] + " to " + MC.player.position());
            fact("one comes out where one was last, looking the way one looked then", to[1] != null && to[1].distanceTo(to[0]) < 1.2 && Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw[1] - yaw[0])) < 0.5, to[0] + ", " + yaw[0] + " to " + to[1] + ", " + yaw[1]);
        });
        ticks(40);
        act("still there", () -> fact("and stays there", MC.player != null && to[0] != null && MC.player.position().distanceTo(to[0]) < 4 && MC.level == beyond[0], MC.player == null ? null : MC.player.position()));
        shot("16-there");
    }

    private void again() {
        act("back to the castle", () -> {
            if (door.inCastle()) return;
            castle.begin(new Lent(castleDir));
            MC.level.disconnect();
            MC.disconnect();
            MC.setScreen(new TitleScreen());
        });
        until("in the castle", 120, this::inside);
        ticks(60);
        spot(0.5, 4.5, 180, 0);
    }

    /** A world whose player was last on a pillar: the key that brought them through the door must not take them over its edge. */
    private void ontoAPillar() {
        section++;
        Vec3[] was = {null};
        ontoGold("w6", "setblock ~ ~-1 ~ gold_block", 180, "17-pillar", was, () -> { });
        act("still on it", () -> fact("on a pillar one stands exactly where one was, though the key is still held", MC.player.position().distanceTo(was[0]) < 0.01, was[0] + " and " + MC.player.position()));
        act("let go", () -> MC.options.keyUp.setDown(false));
        ticks(3);
        act("press it again", () -> MC.options.keyUp.setDown(true));
        ticks(12);
        act("moved", () -> { MC.options.keyUp.setDown(false); fact("control: let go and pressed again, the key counts", MC.player.position().distanceTo(was[0]) > 0.3, MC.player.position()); });
    }

    /** The world opens a screen as a greeting. When it closes, the game asks the keyboard anew, and the key was held all the time. */
    private void greeted() {
        section++;
        Vec3[] was = {null};
        ontoGold("w0", "setblock ~ ~-1 ~ gold_block", 180, "17-greeted", was, () -> {
            act("a greeting", () -> MC.setScreen(new ChatScreen("")));
            ticks(5);
            act("control", () -> fact("control: with a screen open the game calls the key not held", !MC.options.keyUp.isDown(), MC.screen));
            act("it is read and closed", () -> { MC.setScreen(null); MC.options.keyUp.setDown(true); });
        });
        act("still on it", () -> {
            fact("a screen that opens and closes right after the step lets no held key lead over the edge", MC.player.position().distanceTo(was[0]) < 0.01 && MC.options.keyUp.isDown(), was[0] + " and " + MC.player.position());
            MC.options.keyUp.setDown(false);
        });
    }

    /** Room for a step, and an edge soon after it. Slantwise through the door, where its back wall turns the last push aside. */
    private void ontoALedge() {
        section++;
        Vec3[] was = {null};
        ontoGold("w2", "fill ~-2 ~-1 ~-2 ~2 ~-1 ~2 gold_block", 160, "17-ledge", was, () -> { });
        act("still on it", () -> {
            MC.options.keyUp.setDown(false);
            Vec3 at = MC.player.position();
            fact("with an edge two blocks ahead one stands still too, however one came through the door", at.distanceTo(was[0]) < 1.3 && Math.abs(at.y - was[0].y) < 0.01, was[0] + " and " + at);
        });
    }

    /**
     * Somebody was last in a tunnel one block wide and two high, looking along it. The door is wider and higher than that. About the
     * rock glows a shell, with a gap between the two: whoever could look into the rock would see it.
     */
    private void inATunnel() {
        section++;
        act("choose", () -> door.choose(new Beyond.Save("w0")));
        add("until open", this::isOpen);
        ticks(40);
        act("dig", () -> {
            IntegratedServer s = (IntegratedServer) get(of("Sessions", "back"), "server");
            s.execute(() -> {
                var p = s.getPlayerList().getPlayers().get(0);
                for (String c : new String[] {"fill ~-9 ~-2 ~-9 ~9 ~8 ~9 sea_lantern hollow", "fill ~-7 ~-1 ~-7 ~7 ~6 ~7 stone", "fill ~ ~ ~-1 ~ ~1 ~5 air", "setblock ~ ~ ~3 torch"}) s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
            });
        });
        until("the tunnel is there", 20, () -> {
            BlockPos p = door.view().player().blockPosition();
            ClientLevel l = door.view().level();
            return l.getBlockState(p.above(2)).is(Blocks.STONE) && l.getBlockState(p.south(3)).is(Blocks.TORCH) && l.getBlockState(p.west(9)).is(Blocks.SEA_LANTERN);
        });
        spot(0.5, 4.5, 180, 0);
        ticks(60);
        shot("18-tunnel");
        // the door's opening reaches 1.5 to each side and 4 up, about 100 points each; the tunnel is one wide and two high, and runs 37 degrees aslant to the door
        judged("left and right of a narrow tunnel and over it the door shows rock", () -> {
            StringBuilder said = new StringBuilder();
            boolean ok = true;
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                for (int[] b : new int[][] {{-140, -120, -70, 120}, {70, -120, 140, 120}, {-40, -130, 40, -60}}) {
                    int[] c = mean(i, b[0], b[1], b[2], b[3]);
                    int glows = glowing(i, b[0], b[1], b[2], b[3]), all = (b[2] - b[0]) * (b[3] - b[1]);
                    ok &= glows < all / 100 && c[0] + c[1] + c[2] > 30;
                    said.append(java.util.Arrays.toString(c)).append(' ').append(glows).append(" of ").append(all).append(" points glow; ");
                }
            }
            return new Seen(ok, said.toString());
        }, on -> hollow = on);
        int[][] middle = {null, null}, rock = {null};
        act("the rock", () -> rock[0] = mean(-140, -120, -70, 120));
        act("the tunnel", () -> { middle[0] = mean(-35, 10, 35, 90); hollow = true; });
        ticks(3);
        act("and hollow", () -> { middle[1] = mean(-35, 10, 35, 90); picture("18-tunnel-hollow"); hollow = false; });
        act("open", () -> {
            int off = 0;
            for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(middle[0][k] - middle[1][k]));
            fact("and nothing stands before the tunnel itself", off <= 12, java.util.Arrays.toString(middle[0]) + " and without the rock " + java.util.Arrays.toString(middle[1]));
        });
        spot(-1, 1.5, 215, 0);
        ticks(10);
        shot("18-tunnel-aslant");
        // beside the tunnel, with the nose at its rock
        spot(1.5, -0.35, 180, 0);
        ticks(10);
        shot("18-tunnel-near");
        judged("right before the door one looks into no rock either", () -> {
            int[] c = mean(-120, -120, 120, 120);
            int off = 0;
            for (int k = 0; k < 3; k++) off = Math.max(off, Math.abs(c[k] - rock[0][k]));
            return new Seen(off < 15, Arrays.toString(c) + ", from farther away the rock is " + Arrays.toString(rock[0]));
        }, on -> hollow = on);
        spot(0.5, 4.5, 180, 0);
        act("let it go", door::cancel);
        until("closed", 60, () -> of("Sessions", "back") == null);
        ticks(5);
    }
    /** How many points there have the colour of the glowing shell, which is rather blue. Stone by the light of a torch never is. */
    private static int glowing(NativeImage i, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int px = x0; px < x1; px++) for (int py = y0; py < y1; py++) {
            int p = i.getPixelRGBA(i.getWidth() / 2 + px, i.getHeight() / 2 + py), r = p & 255, b = p >> 16 & 255;
            if (b > 90 && b > 1.04 * r) n++;
        }
        return n;
    }

    /** Into a save whose ground was dug away but for some gold, with the key for walking and the left button held all the time. */
    private void ontoGold(String save, String gold, float yaw, String name, Vec3[] was, Runnable then) {
        again();
        act("choose", () -> door.choose(new Beyond.Save(save)));
        add("until open", this::isOpen);
        ticks(40);
        act("dig", () -> {
            was[0] = door.view().player().position();
            IntegratedServer s = (IntegratedServer) get(of("Sessions", "back"), "server");
            s.execute(() -> {
                var p = s.getPlayerList().getPlayers().get(0);
                for (String c : new String[] {"fill ~-7 ~-7 ~-7 ~7 ~-1 ~7 air", gold}) s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
            });
        });
        until("the gold is there", 20, () -> {
            BlockPos p = door.view().player().blockPosition().below();
            return door.view().level().getBlockState(p).is(Blocks.GOLD_BLOCK) && door.view().level().getBlockState(p.west(5)).isAir();
        });
        ticks(20);
        shot(name);
        spot(0.5, 2.5, yaw, 0);
        takeTheMouse();
        act("walk", () -> { press(LEFT, true); MC.options.keyUp.setDown(true); });
        act("held", () -> fact("control: the left button is held in the castle", MC.options.keyAttack.isDown(), ""));
        until("through the door", 20, () -> !door.inCastle());
        act("let go for them", () -> fact("a mouse button that was held in the castle does nothing over there", !MC.options.keyAttack.isDown(), ""));
        then.run();
        shot(name + "-on-it");
        ticks(60);
        act("the button too", () -> press(LEFT, false));
    }

    /** Through the door to a server: the castle's own, under its address. First with the menu open, where nobody walks. */
    private void toAServer() {
        section++;
        again();
        ready(this::servers, "The castle itself");
        look("the centre", () -> tile(servers(), 0));
        click(LEFT);
        add("until open", this::isOpen);
        act("look at the door", () -> aim(Doorway.CASTLE.point(0, 1.6, 0)));
        ticks(60);
        act("the castle's menu", () -> key(256));
        until("it is open", 5, () -> is("CastleMenu"));
        spot(0.5, -0.6, 180, 0);
        ticks(20);
        act("in the door with the menu open", () -> fact("with a screen open nobody goes through the door", door.inCastle() && isReady(), MC.screen));
        spot(0.5, 2.5, 180, 0);
        act("close it", () -> MC.screen.onClose());
        ticks(10);
        act("walk", () -> MC.options.keyUp.setDown(true));
        until("through the door", 20, () -> !door.inCastle());
        act("stand", () -> MC.options.keyUp.setDown(false));
        shot("18-on-the-way");
        until("on the server", 60, () -> MC.level != null && MC.player != null && MC.getCurrentServer() != null && MC.screen == null);
        ticks(20);
        act("there", () -> fact("walking through a server's door joins that server", MC.getCurrentServer() != null && MC.getCurrentServer().name.equals("The castle itself") && !door.inCastle(), MC.getCurrentServer() == null ? MC.screen : MC.getCurrentServer().name));
        shot("18-there");
    }

    // ---------------------------------------------------------------- Wicket's own things

    private Object worlds() { return get(orbs, "worlds"); }
    private Object servers() { return get(orbs, "servers"); }
    private static Wheel wheel(Object menu) { return (Wheel) get(menu, "wheel"); }
    private static Bloom bloom(Object menu) { return (Bloom) get(menu, "bloom"); }
    private static Stand stand(Object menu) { return (Stand) get(menu, "stand"); }
    private static boolean open(Object menu) { return bloom(menu).isOpen(); }
    private static double hover(Object orb) { return hover(orb, Stand.Kind.ORB); }
    private static double hover(Object menu, Stand.Kind k) { return ((Bloom.Hover) ((Map<?, ?>) get(menu, "hovers")).get(k)).now(); }
    /** Of all that can be clicked in this menu only the one that is looked at is green. */
    private void green(Supplier<Object> menu, Stand.Kind looked) {
        act(looked + " is green", () -> {
            boolean ok = true;
            StringBuilder all = new StringBuilder();
            for (Stand.Kind k : new Stand.Kind[] {Stand.Kind.UP, Stand.Kind.DOWN, Stand.Kind.PLUS, Stand.Kind.MINUS, Stand.Kind.LAST}) {
                double h = hover(menu.get(), k);
                ok &= k == looked ? h > 0.95 : h < 0.05;
                all.append(k).append(' ').append(h).append("  ");
            }
            fact("looked at, " + looked + " turns green and grows like an orb, and it alone", ok, all);
        });
    }

    /** The middle of the thumbnail so many places from the centre, where it is now. */
    private static Vec3 tile(Object menu, int from) {
        Wheel w = wheel(menu);
        double a = Stand.angle(w, w.place() + from);
        return stand(menu).point(0, Stand.up(a), Stand.out(a));
    }
    /** Plus is the upper one, minus the lower. */
    private static Vec3 sign(Object menu, int up) { Stand s = stand(menu); return s.point(s.away() * Feel.BUTTON_ASIDE, up * Feel.BUTTON_UP, Feel.BUTTON_OUT); }

    /** For what is tried after it, by hand: this wheel is open and stands still, with one of its things in the centre. */
    private void ready(Supplier<Object> menu, String name) {
        act("a wheel, open", () -> {
            Object m = menu.get(), other = m == worlds() ? servers() : worlds();
            if (open(m)) return;
            call(other, "close");
            call(m, "open");
        });
        ticks(15);
        if (name != null) act("turn to " + name, () -> {
            List<?> l = (List<?>) get(menu.get(), "things");
            Wheel w = wheel(menu.get());
            for (int i = 0; i < l.size(); i++) {
                if (!name.equals(((Component) call(l.get(i), "name")).getString())) continue;
                w.turnTo(i + (long) w.places() * Math.round((w.at() - i) / w.places()));
                return;
            }
            throw new IllegalStateException("nothing on the wheel is called " + name);
        });
        stands(menu);
    }
    private void stands(Supplier<Object> menu) { until("the wheel stands", 12, () -> wheel(menu.get()).settled() && wheel(menu.get()).speed() == 0); }

    /** All of what lies behind it is seen. */
    private boolean isOpen() { return isReady() && opening().open() == 1; }
    private static Opening opening() { return (Opening) get(orbs, "door"); }
    private boolean isReady() {
        if (door.state().stage() == Beyond.Stage.FAILED || door.state().stage() == Beyond.Stage.NOTHING) throw new IllegalStateException("no way: " + door.state());
        if (waited > 90 * 20) throw new IllegalStateException("not ready after 90 s: " + door.state());
        return door.state().stage() == Beyond.Stage.READY;
    }
    private boolean inside() { return door.inCastle() && MC.player != null && MC.screen == null; }
    private Beyond.Choice chosen() { return door.state().choice(); }
    private static boolean is(String name) { return MC.screen != null && MC.screen.getClass().getSimpleName().equals(name); }

    /** Wicket keeps its castle to itself: what its page with the terms calls leads to it. */
    private void findCastle(Object screen) {
        if (castle != null || screen == null || !screen.getClass().getSimpleName().equals("TermsScreen")) return;
        try {
            Object call = get(screen, "yes");
            for (Field f : call.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object o = f.get(call);
                if (o == null || !o.getClass().getSimpleName().equals("WicketClient")) continue;
                castle = (Castle) get(o, "castle");
                // Wicket's own server brings its progress along, and a lent one has none
                Progress p = new Progress(castleDir);
                p.begin(Util.getMillis());
                put(o, "progress", p);
            }
            if (castle == null) throw new IllegalStateException("the page leads to no WicketClient");
        } catch (ReflectiveOperationException | IOException x) { throw new IllegalStateException(x); }
    }

    private static Field field(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException x) { /* one of its parents has it */ }
        }
        throw new IllegalStateException("no " + name + " in " + c);
    }
    private static Object get(Object o, String name) {
        try { return field(o.getClass(), name).get(o); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }
    private static void put(Object o, String name, Object value) {
        try { field(o.getClass(), name).set(o, value); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }
    private static Object of(String c, String name) {
        try { return field(Class.forName(DOOR + c), name).get(null); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static void put(String c, String name, Object value) {
        try { field(Class.forName(DOOR + c), name).set(null, value); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    private static Object call(Object o, String name) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name);
                m.setAccessible(true);
                return m.invoke(o);
            } catch (NoSuchMethodException x) { /* one of its parents has it */
            } catch (InvocationTargetException | IllegalAccessException x) { throw new IllegalStateException(x); }
        }
        throw new IllegalStateException("no " + name + "() in " + o.getClass());
    }

    // ---------------------------------------------------------------- hands and eyes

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
    private void look(String what, Supplier<Vec3> p) {
        act("look at " + what, () -> aim(p.get()));
        ticks(4);
    }
    /** The way a real button goes: what a mod hears of it doesn't depend on which event it listens for. */
    private static void press(int button, boolean down) {
        Object t = orbs == null ? null : get(orbs, "target");
        if (down) {
            pressed = t == null || limp ? null : ((Stand.Spot) get(t, "spot")).kind();
            swings = 0;
        } else if (pressed != null) {
            punches.add(new Punch(pressed, button, swings));
            pressed = null;
        }
        mouse("onPress", new Class<?>[] {long.class, int.class, int.class, int.class}, MC.getWindow().getWindow(), button, down ? 1 : 0, 0);
    }
    private static void move(double x, double y) { mouse("onMove", new Class<?>[] {long.class, double.class, double.class}, MC.getWindow().getWindow(), MC.mouseHandler.xpos() + x, MC.mouseHandler.ypos() + y); }
    /** Moves the mouse so that the look goes down by so many degrees, however quick the player has set the mouse. */
    private static void nod(double down) {
        double hand = MC.options.sensitivity().get() * 0.6 + 0.2;
        move(0, down / (hand * hand * hand * 8 * 0.15));
    }
    /** The game takes the mouse only in a window that is in front, and ignores a click until a tick after that. */
    private void takeTheMouse() {
        act("take the mouse", () -> {
            MC.setWindowActive(true);
            if (MC.screen == null) MC.mouseHandler.grabMouse();
            // the first move after that only says where the mouse is
            move(0, 0);
        });
        ticks(3);
    }
    private void click(int button) {
        takeTheMouse();
        act("press", () -> press(button, true));
        ticks(2);
        act("let go", () -> press(button, false));
        ticks(2);
    }
    private static void mouse(String name, Class<?>[] types, Object... with) {
        try {
            Method m = MouseHandler.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            m.invoke(MC.mouseHandler, with);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
    /** The way a real key goes. */
    private static void key(int k) { for (int action : new int[] {1, 0}) MC.keyboardHandler.keyPress(MC.getWindow().getWindow(), k, 0, action, 0); }
    private static Button button(String key) {
        for (GuiEventListener g : MC.screen.children()) if (g instanceof Button b && ((AbstractWidget) b).getMessage().equals(Component.translatable(key))) return b;
        throw new IllegalStateException("no button " + key + " on " + MC.screen);
    }

    private void command(String c) { command(c, () -> c); }
    private void command(String name, Supplier<String> c) {
        act("/" + name, () -> {
            var s = MC.getSingleplayerServer();
            String text = c.get();
            s.execute(() -> { var p = s.getPlayerList().getPlayers().get(0); s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), text); });
        });
        ticks(2);
    }
    private static void copy(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException { Files.createDirectories(to.resolve(from.relativize(d))); return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException { if (!f.endsWith("session.lock")) Files.copy(f, to.resolve(from.relativize(f))); return FileVisitResult.CONTINUE; }
        });
    }
    /** Later than any that is played in this run. */
    private static void playedJustNow(Path level) throws IOException {
        CompoundTag t = NbtIo.readCompressed(level, NbtAccounter.unlimitedHeap());
        t.getCompound("Data").putLong("LastPlayed", System.currentTimeMillis() + 3_600_000);
        NbtIo.writeCompressed(t, level);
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

    // ---------------------------------------------------------------- pictures, films and times

    private void shot(String name) { act("picture " + name, () -> picture(name)); }
    private static void picture(String name) {
        try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            Files.createDirectories(OUT.resolve("shots"));
            i.writeToFile(OUT.resolve("shots").resolve(name + ".png"));
        } catch (IOException x) { throw new IllegalStateException(x); }
    }

    /** The middle of the view lies in the doorway. */
    private void bright(String what) {
        act(what, () -> {
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                long sum = 0;
                int n = 0;
                for (int px = i.getWidth() / 2 - 60; px < i.getWidth() / 2 + 60; px++) for (int py = i.getHeight() / 2 - 60; py < i.getHeight() / 2 + 60; py++, n++) {
                    int p = i.getPixelRGBA(px, py);
                    sum += (p & 255) + (p >> 8 & 255) + (p >> 16 & 255);
                }
                fact(what, sum / 3 / n > 60, sum / 3 / n + " of 255");
            }
        });
    }

    /** The door from another place, and that nothing of what lies before its plane over there is seen. */
    private void view(String name, double x, double z, float yaw, float pitch) {
        spot(x, z, yaw, pitch);
        act("look at " + name, () -> {
            picture(name);
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                int magenta = magentaInTheDoor(i, worlds());
                Set<Integer> colours = new HashSet<>();
                for (int px = 0; px < i.getWidth(); px++) for (int py = 0; py < i.getHeight(); py++) {
                    int p = i.getPixelRGBA(px, py);
                    if (Math.abs(px - i.getWidth() / 2) < 60 && Math.abs(py - i.getHeight() / 2) < 60) colours.add(p);
                }
                fact(name + ": nothing before the door's plane is seen", magenta < 20, magenta + " points of magenta, " + colours.size() + " colours in the middle");
            }
        });
    }

    /** What the game takes for the time. While a film runs it goes on by {@link #FRAME} from one picture to the next, however long a picture takes to save. */
    private static volatile long standing = -1, behind;
    private static long now() {
        long s = standing;
        return s < 0 ? System.nanoTime() + behind : s;
    }

    private static final class Film {
        final String name;
        final int frames, every;
        final IntConsumer hand;
        int n;
        Throwable failed;

        Film(String name, int frames, int every, IntConsumer hand) { this.name = name; this.frames = frames; this.every = every; this.hand = hand; }
    }

    /** So many frames, a picture of every so manieth, and something done before each. */
    private void film(String name, int frames, int every, IntConsumer hand) {
        Film f = new Film(name, frames, every, hand);
        add("film " + name, () -> {
            if (waited == 0) { standing = now(); film = f; return false; }
            if (f.failed != null) throw new IllegalStateException(f.failed);
            return film != f;
        });
    }
    private void endFilm() {
        if (standing >= 0) behind = standing - System.nanoTime();
        standing = -1;
        film = null;
    }

    private void frame() {
        long real = System.nanoTime();
        if (wanted > 0 && lastFrame != 0) { frames.add(real - lastFrame); wanted--; }
        lastFrame = real;
        if (watched && MC.screen != null) pages.add(MC.screen.getClass().getSimpleName());
        Film f = film;
        if (f == null) return;
        try {
            f.hand.accept(f.n);
        } catch (Throwable t) { f.failed = t; }
        standing += FRAME;
        if (++f.n >= f.frames || f.failed != null) endFilm();
    }
    /** Only once the frame is drawn: before it, the window's picture is empty while a world is seen behind the door. */
    private void framed() {
        Film f = film;
        if (f == null || f.n == 0 || (f.n - 1) % f.every != 0) return;
        try { picture(String.format(Locale.ROOT, "%s-%02d", f.name, (f.n - 1) / f.every)); } catch (Throwable t) { f.failed = t; }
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
        beat = System.nanoTime();
        if (carried != null && door.view() != null) {
            LocalPlayer p = door.view().player();
            p.xo = p.getX();
            p.yo = p.getY();
            p.zo = p.getZ();
            p.setPos(p.position().add(carried));
        }
        if (MC.getOverlay() != null || at >= steps.size()) return;
        // a hidden window is never in front by itself
        if (!MC.isWindowActive()) MC.setWindowActive(true);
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
            endFilm();
            uncovered = false;
            leaving = Beyond.Left.NO;
            stepsBack = false;
            doors = List.of();
            carried = null;
            undrawn = unlaid = hollow = hard = unturned = ungilded = still = numb = loose = stiff = limp = false;
            pressed = null;
            MC.options.keyUp.setDown(false);
            press(LEFT, false);
            press(RIGHT, false);
            if (door.inCastle() && MC.screen != null) MC.setScreen(null);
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
