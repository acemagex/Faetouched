package wicketlook;

import com.mojang.blaze3d.platform.NativeImage;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.newworld.Land;
import dev.acemagex.wicket.client.newworld.Making;
import dev.acemagex.wicket.doorway.Bloom;
import dev.acemagex.wicket.doorway.Board;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Wish;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.Util;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The menu for a new world among all the pack's mods, with World Preview's map in it as Faetouched Fixes mends that. It is used with the
 * player's own mouse buttons and keys. A world is made in it, held against the map place by place, and gone through.
 * What is measured finely, with faults planted, is the other trial's matter (prototypes/wicket-doorway).
 */
final class MenuPart {
    static final String NAME = "Mint and Moss";
    private static final String SEED = "tulips";
    private static final Minecraft MC = Minecraft.getInstance();
    /** World Preview parts the three with spaces that do not break, which are no ordinary spaces. */
    private static final Pattern WHERE = Pattern.compile("X=(-?\\d+).Y=(-?\\d+).Z=(-?\\d+)");
    /** Places on the map, from its middle: 1 is its edge. */
    private static final double[][] LOOKS = {{0, 0}, {-0.8, 0.8}, {0.8, 0.8}, {-0.8, -0.8}, {0.8, -0.8}, {-0.4, 0.1}, {0.4, -0.1}, {0.1, 0.6}, {-0.1, -0.6}, {-0.9, 0}, {0.9, 0.3}, {0.5, 0.5}};

    /** What the map said of a place. */
    private record Place(int x, int y, int z, String name) {}

    private final Scene s;
    private final DoorPart part;
    private final WheelRow wheel;
    private final Beyond door;
    /** How long each picture kept the player waiting since the last look, in nanoseconds. */
    private final List<Long> waits = new ArrayList<>();
    private long before, since;
    /** What the map that was looked at last was drawn from. */
    private Object drawnFrom;
    private String asked = "";

    MenuPart(Scene s, DoorPart part, WheelRow wheel, Beyond door) {
        this.s = s;
        this.part = part;
        this.wheel = wheel;
        this.door = door;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            long now = System.nanoTime();
            if (before != 0) waits.add(now - before);
            before = now;
        });
    }

    void play() {
        s.section++;
        open();
        plus("the first time");
        s.act("a map", () -> Scene.fact("menu: World Preview's map stands in its middle", Land.mayBeShown() && board().map() && land() != null, fresh()));
        drawn("the first land");
        shot("1-the-map");
        part.tried("menu: the land is seen", () -> {
            Set<Integer> colours = new HashSet<>();
            try (NativeImage i = Screenshot.takeScreenshot(MC.getMainRenderTarget())) { for (double[] l : LOOKS) colours.add(WheelRow.colour(i, onTheMap(l))[0] << 16 | WheelRow.colour(i, onTheMap(l))[1] << 8 | WheelRow.colour(i, onTheMap(l))[2]); }
            Scene.fact("menu: the map shows land of several kinds", colours.size() >= 3, colours.size() + " colours at " + LOOKS.length + " places");
        });
        List<Place> first = new ArrayList<>(), second = new ArrayList<>();
        places(first);
        pick(Board.Part.MODE);
        pick(Board.Part.DIFFICULTY);
        part.tried("menu: switched", () -> Scene.fact("menu: each click goes on to the next kind of game and the next difficulty", wish().mode() == Wish.Mode.CREATIVE && wish().difficulty() == Wish.Difficulty.HARD, fresh()));
        s.ticks(10);
        shot("2-switched");

        pick(Board.Part.MORE);
        s.until("the game's own page", 60, () -> MC.screen instanceof CreateWorldScreen);
        s.ticks(20);
        part.tried("menu: the game's own page", () -> {
            WorldCreationUiState u = ((CreateWorldScreen) MC.screen).getUiState();
            Scene.fact("menu: the three dots lead to the game's own page, with what was picked", u.getGameMode() == WorldCreationUiState.SelectedGameMode.CREATIVE && u.getDifficulty() == net.minecraft.world.Difficulty.HARD, u.getGameMode() + ", " + u.getDifficulty());
            Scene.fact("menu: its line for the name says what the menu said", lines().contains(u.getName()), lines());
        });
        shot("3-three-dots");
        part.tried("menu: its second page", () -> ((TabNavigationBar) MC.screen.children().stream().filter(c -> c instanceof TabNavigationBar).findFirst().orElseThrow()).selectTab(1, false));
        s.ticks(10);
        shot("3-three-dots-world");
        s.act("Escape", () -> Scene.key(256));
        s.until("the castle again", 60, () -> MC.screen == null);
        s.ticks(20);
        part.tried("menu: back", () -> Scene.fact("menu: Escape leads from there back to the wheel, and no stand-in is left", grown() == 0 && WheelRow.bloom().isOpen() && making().stage() == Making.Stage.NOTHING && works("sampleUtils") == null, fresh() + ", " + works("sampleUtils")));
        shot("4-back");

        s.section++;
        plus("once more");
        drawn("the second land");
        type(Board.Part.NAME, NAME);
        type(Board.Part.SEED, SEED);
        drawn("the land of the typed seed");
        shot("5-typed-seed");
        places(second);
        part.tried("menu: another land", () -> Scene.fact("control: another seed is another land", !names(first).equals(names(second)), names(first) + " / " + names(second)));
        pick(Board.Part.COMMANDS);
        make();
        held(second);
        part.cross(NAME, false);
        s.until("the castle is closed behind them", 60, () -> DoorPart.field("Sessions", null, "front") == null && DoorPart.back() == null);
        s.ticks(40);
        shot("8-in-the-new-world");
        part.playedIn(NAME);
        part.tried("menu: the chat", () -> {
            try {
                List<String> chat = Files.readAllLines(Path.of("wicketlook", "chat-" + NAME + ".txt"));
                Scene.fact("menu: nobody is told of cooked tags after a map", chat.stream().noneMatch(l -> l.contains("cooked")), chat);
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        part.goOut(NAME, false);
        s.standsIn("after the new world");
        s.flown("after the new world");
        part.written(NAME);
    }

    // ---------------------------------------------------------------- steps

    private void open() {
        wheel.look(() -> WheelRow.stand().middle());
        s.ticks(10);
        wheel.click(MC.options.keyUse);
        wheel.soon("wheel: open", 5, () -> WheelRow.bloom().isOpen() && WheelRow.bloom().wheel() == 1 && WheelRow.wheel().settled());
    }

    private void plus(String when) {
        wheel.look(() -> WheelRow.stand().point(WheelRow.stand().away() * Feel.BUTTON_ASIDE, Feel.BUTTON_UP, Feel.BUTTON_OUT));
        part.tried("menu: plus", this::anew);
        wheel.click(MC.options.keyAttack);
        s.until("a new world can be made, " + when, 300, () -> {
            if (making().stage() == Making.Stage.FAILED) throw new IllegalStateException("it was not read");
            return making().stage() == Making.Stage.READY && grown() == 1;
        });
        s.act("read", () -> {
            Scene.fact("menu: it grows in the wheel's place, and none of the game's pages is seen, " + when, MC.screen == null && !s.saw("GenericMessageScreen") && !s.saw("CreateWorldScreen"), fresh());
            took("the data is read, " + when);
        });
    }

    /** Until the map has a name for its middle, and is no longer the one it was. */
    private void drawn(String what) {
        part.tried("menu: " + what, this::anew);
        wheel.look(() -> onTheMap(LOOKS[0]));
        s.until(what + " is on the map", 300, () -> works("previewStorage") != null && works("previewStorage") != drawnFrom && !name().isEmpty());
        s.act("drawn", () -> {
            took(what + " is on the map");
            drawnFrom = works("previewStorage");
        });
        // its edges come after its middle
        s.ticks(200);
    }

    private void places(List<Place> into) {
        for (double[] l : LOOKS) {
            wheel.look(() -> onTheMap(l));
            wheel.soon("menu: a name", 20, () -> place() != null);
            part.tried("menu: a place", () -> {
                Place p = place();
                if (p == null) throw new IllegalStateException("the map says \"" + asked + "\", the menu \"" + name() + "\"");
                into.add(p);
            });
        }
    }

    private void pick(Board.Part p) {
        wheel.look(() -> board().middle(p, 1));
        wheel.click(MC.options.keyAttack);
    }
    private void type(Board.Part p, String text) {
        pick(p);
        part.tried("menu: type " + text, () -> { for (char c : text.toCharArray()) letter(c); });
        s.ticks(2);
        part.tried("menu: enter", () -> Scene.key(257));
        s.ticks(2);
    }

    private void make() {
        wheel.look(() -> board().middle(Board.Part.MAKE, 1));
        s.ticks(6);
        shot("6-make-it");
        part.tried("menu: what was picked", () -> {
            Scene.fact("menu: everything stands there as it was picked", says("name").equals(NAME) && says("seed").equals(SEED) && wish().commands(), fresh());
            anew();
            Scene.line("chosen", "save", NAME);
        });
        wheel.click(MC.options.keyAttack);
        s.until("it is made", 120, () -> {
            question();
            return door.state().choice() != null;
        });
        s.act("made", () -> {
            took("the world is made");
            Scene.fact("menu: the new world opens behind the door", new Beyond.Save(NAME).equals(door.state().choice()), door.state());
        });
        part.ready(NAME);
        // the light in the door has to thin first
        s.ticks(60);
        part.tried("menu: ready", () -> Scene.fact("menu: the wheel is back in its place", grown() == 0 && WheelRow.bloom().isOpen() && making().page() == null, fresh()));
        shot("7-behind-the-door");
    }

    /** Whether the game or a mod asks something before a world is made. Said, and answered with yes. */
    private void question() {
        if (!(MC.screen instanceof ConfirmScreen)) return;
        Scene.line("question", "says", MC.screen.getTitle().getString());
        Scene.shot("menu-question");
        ((Button) MC.screen.children().stream().filter(c -> c instanceof Button).findFirst().orElseThrow()).onPress();
    }

    /** The places of the map against those of the world that waits behind the door. */
    private void held(List<Place> noted) {
        part.tried("menu: the map against the world", () -> DoorPart.onServer(p -> {
            List<String> wrong = new ArrayList<>();
            var level = p.server.overworld();
            long own = WorldOptions.parseSeed(SEED).orElseThrow();
            if (level.getSeed() != own) wrong.add("the world's seed is " + level.getSeed() + ", the map's " + own);
            for (Place at : noted) {
                var id = level.getUncachedNoiseBiome(at.x >> 2, at.y >> 2, at.z >> 2).unwrapKey().orElseThrow().location();
                String said = Component.translatable(Util.makeDescriptionId("biome", id)).getString();
                if (!at.name.equals(said) && !at.name.equals(id.toString())) wrong.add(at + " is " + id + " (" + said + ")");
            }
            Scene.fact("menu: the world made has the land of the map, place by place", wrong.isEmpty() && noted.size() == LOOKS.length, noted.size() + " places, wrong: " + wrong + "; " + names(noted));
        }));
        part.tried("menu: the stand-in", () -> Scene.fact("menu: no stand-in is kept for the map once the world is made", works("sampleUtils") == null, works("sampleUtils")));
    }

    private void shot(String name) { part.tried("menu: a picture", () -> Scene.shot("menu-" + name)); }

    private void anew() {
        s.clear();
        waits.clear();
        since = System.nanoTime();
    }
    private void took(String what) {
        long longest = waits.stream().mapToLong(l -> l).max().orElse(0) / 1_000_000;
        Scene.line("menu", "what", what, "ms", (System.nanoTime() - since) / 1_000_000, "pictures", waits.size(), "longestMs", longest);
        Scene.fact("menu: the castle goes on meanwhile: " + what, waits.size() > 20 && longest < 2000, String.format(Locale.ROOT, "%d pictures, the longest wait %d ms", waits.size(), longest));
    }

    // ---------------------------------------------------------------- what Wicket and World Preview keep to themselves

    private static Object fresh() { return WheelRow.get(OrbsKnown.orbs, "fresh"); }
    private static Making making() { return (Making) WheelRow.get(fresh(), "making"); }
    private static Wish wish() { return (Wish) WheelRow.get(fresh(), "wish"); }
    private static Board board() { return (Board) WheelRow.get(fresh(), "board"); }
    private static Object land() { return WheelRow.get(fresh(), "land"); }
    private static double grown() { return ((Bloom) WheelRow.get(fresh(), "turn")).wheel(); }
    private static String says(String which) { return ((EditBox) WheelRow.get(fresh(), which)).getValue(); }
    private static String name() { return land() == null ? "" : ((Land) land()).name(); }
    private static List<String> lines() { return MC.screen.children().stream().filter(c -> c instanceof EditBox).map(c -> ((EditBox) c).getValue()).toList(); }
    private static List<String> names(List<Place> of) { return of.stream().map(Place::name).toList(); }

    private static Vec3 onTheMap(double[] l) {
        Board b = board();
        return b.stand().point(b.right(Board.Part.MAP) + l[0] * Board.Part.MAP.wide * b.size(), b.up(Board.Part.MAP) + l[1] * Board.Part.MAP.high * b.size(), b.out());
    }

    /** What the map says of the place that is looked at. Null while it says nothing. */
    private Place place() {
        Object said = land() == null ? null : WheelRow.get(WheelRow.get(land(), "ear"), "said");
        if (said == null) return null;
        asked = ((Component) WheelRow.get(said, "message")).getString().replaceAll("\u00A7.", "");
        Matcher m = WHERE.matcher(asked);
        return !m.find() || name().isEmpty() ? null : new Place(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), name());
    }

    /** What World Preview draws its map with: the server that stands in for the world, or what that has found out. */
    private static Object works(String what) {
        try {
            Object preview = Class.forName("com.caeruleusTait.world.preview.WorldPreview").getMethod("get").invoke(null), works = preview.getClass().getMethod("workManager").invoke(preview);
            return works.getClass().getMethod(what).invoke(works);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static void letter(char c) {
        try {
            Method m = KeyboardHandler.class.getDeclaredMethod("charTyped", long.class, int.class, int.class);
            m.setAccessible(true);
            m.invoke(MC.keyboardHandler, MC.getWindow().getWindow(), (int) c, 0);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
