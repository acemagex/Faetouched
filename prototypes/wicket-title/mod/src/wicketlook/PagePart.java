package wicketlook;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The game's own page for a new world with World Preview's map on it, with no castle. The making of the map's server is held for three
 * seconds, so that there is time to count pictures, to type and to leave. What the land is at twelve places, on the map and in the
 * world made from the page, is written down for run.js, which holds the start without the mend against the one with it.
 */
final class PagePart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String SEED = "tulips", OTHER = "roses";
    private static final long HOLD = 3000;
    /** Corners of chunks: World Preview may look at no more than those, and fill the rest of a chunk alike. All are on its map as it opens. */
    private static final int[][] PLACES = {{0, 0}, {-1200, 800}, {1200, 800}, {-1200, -800}, {1200, -800}, {-640, 96}, {640, -96}, {160, 608}, {-160, -608}, {-1008, 0}, {1104, 304}, {800, 512}};

    private final Scene s;
    private final DoorPart part;
    /** What the map that was looked at last says, place by place. */
    private List<String> onTheMap = List.of();
    /** How high up that map looked. */
    private int y;

    PagePart(Scene s, DoorPart part) {
        this.s = s;
        this.part = part;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> Held.picture());
    }

    void play(String start) {
        s.first();
        s.until("the title", 60, () -> Scene.is("TitleScreen"));
        switch (start) {
            case "page-unmended" -> part.page(false);
            case "page-waits" -> { aWorld(false); theOtherSeed(); readOnce(); }
            case "page-left" -> { aWorld(true); madeMeanwhile(); leftMeanwhile(); readOnce(); }
            default -> { aWorld(true); madeMeanwhile(); typedMeanwhile(); leftMeanwhile(); part.page(true); readOnce(); }
        }
    }

    /** What was read for a map must still be there when its server comes for it, also if the player left in between. */
    private void readOnce() {
        s.section++;
        s.act("the readings", () -> Scene.fact("page: no map's server reads the game's data a second time", Held.read() == 0, Held.read() + " did"));
    }

    /** A map, and a world made from the page once it is drawn. */
    private void aWorld(boolean goesOn) {
        s.section++;
        open("After its map", SEED, HOLD);
        drawn(SEED);
        s.act("the pictures", () -> Scene.fact(goesOn ? "page: the picture goes on while the map's server is made" : "control: without the mend the picture stands still while the map's server is made",
            goesOn ? Held.pictures > 20 : Held.pictures == 0 || Held.pictures == 1, Held.pictures + " pictures in " + Held.ms + " ms"));
        make("after its map was drawn");
    }

    /** "Create New World" is pressed while the map's server is being made. */
    private void madeMeanwhile() {
        s.section++;
        open("Meanwhile", SEED, HOLD);
        s.until("a map's server is being made", 180, Held::runs);
        make("while its map's server was made");
    }

    /** With no hold: what the map of the other seed is, for the one that is typed. */
    private void theOtherSeed() {
        s.section++;
        open("Another", OTHER, 0);
        drawn(OTHER);
        leave();
    }

    private void typedMeanwhile() {
        s.section++;
        open("Typed", SEED, HOLD);
        s.until("a map's server is being made", 180, Held::runs);
        s.act("what the player sees meanwhile", () -> Scene.shot("page-being-made"));
        s.act("type another seed", () -> {
            EditBox box = (EditBox) WheelRow.get(container(), "seedEdit");
            MC.screen.setFocused(box);
            box.moveCursorToEnd(false);
            box.setHighlightPos(0);
            // letter by letter, as a player types: each of them asks for a map of its own
            for (char c : OTHER.toCharArray()) MenuPart.letter(c);
            Scene.fact("page: another seed can be typed while a map's server is made", Held.runs() && page().getUiState().getSeed().equals(OTHER), "the seed is now \"" + page().getUiState().getSeed() + "\", " + (Held.runs() ? "still made" : "made already"));
        });
        drawn(OTHER);
        leave();
    }

    private void leftMeanwhile() {
        s.section++;
        open("Left", SEED, HOLD);
        s.until("a map's server is being made", 180, Held::runs);
        leave();
        s.act("look", () -> Scene.fact("page: who leaves while a map's server is made leaves no server behind", !Held.runs() && Held.pictures >= 0 && !DoorPart.mapStands(), Held.pictures + " pictures in " + Held.ms + " ms"));
        // nothing may come after the page either
        s.ticks(100);
        s.act("look again", () -> Scene.fact("page: and none comes later", !DoorPart.mapStands() && MC.screen instanceof TitleScreen, MC.screen));
    }

    // ---------------------------------------------------------------- the steps

    private void open(String name, String seed, long hold) {
        s.act("make a new world", () -> CreateWorldScreen.openFresh(MC, MC.screen));
        s.until("the page to make one", 180, () -> MC.screen instanceof CreateWorldScreen);
        s.act("its name and its seed", () -> {
            page().getUiState().setName(name);
            page().getUiState().setSeed(seed);
            Held.next(hold);
        });
        s.act("open its preview", DoorPart::preview);
    }

    private void drawn(String seed) {
        s.until("the map of \"" + seed + "\" is drawn", 300, () -> map() != null);
        // had it been another seed's, its own would have come by now
        s.ticks(60);
        s.until("it stays", 300, () -> map() != null);
        s.act("note it", () -> {
            onTheMap = map();
            y = height();
            Scene.line("land", "of", "map", "seed", seed, "when", "drawn", "places", onTheMap);
            Scene.shot("page-map-" + seed);
        });
    }

    private void leave() {
        s.act("Escape", () -> Scene.key(256));
        s.until("the title again", 60, () -> Scene.is("TitleScreen") && !DoorPart.mapStands());
        s.ticks(20);
    }

    private void make(String when) {
        s.act("Create New World", () -> Scene.press("selectWorld.create"));
        s.until("in the world", 300, () -> {
            MenuPart.question();
            return MC.level != null && MC.player != null && MC.getSingleplayerServer() != null && !Scene.is("ReceivingLevelScreen");
        });
        s.ticks(40);
        s.act("the land of the world", () -> {
            Scene.fact("page: no server is kept for the map once the world is made, " + when, !DoorPart.mapStands(), "");
            DoorPart.alike("page: the world made " + when, MC.level, MC.player.blockPosition());
            List<String> land = world(), names = land.stream().map(l -> l.substring(0, l.indexOf(','))).toList();
            Scene.line("land", "of", "world", "seed", SEED, "when", when, "places", land);
            // the map was drawn before the first of the two, and is the same seed's for the second
            List<String> wrong = new ArrayList<>();
            for (int i = 0; i < PLACES.length; i++) if (!names.get(i).equals(onTheMap.get(i))) wrong.add(PLACES[i][0] + " " + PLACES[i][1] + ": " + names.get(i) + ", on the map " + onTheMap.get(i));
            Scene.fact("page: the world made " + when + " has the land of the map, place by place", wrong.isEmpty() && onTheMap.size() == PLACES.length, onTheMap.size() + " places, wrong: " + wrong);
            Scene.shot("page-world");
        });
        s.until("EMI is ready", 120, DoorPart::emiReady);
        s.act("out of it", DoorPart::byTheMenu);
        s.until("the title after the world", 120, () -> MC.level == null && MC.getSingleplayerServer() == null && Scene.is("TitleScreen"));
        s.ticks(20);
    }

    // ---------------------------------------------------------------- what the land is

    private static CreateWorldScreen page() { return (CreateWorldScreen) MC.screen; }

    /** World Preview's own half of the page. */
    private static Object container() {
        var bar = (TabNavigationBar) MC.screen.children().stream().filter(c -> c instanceof TabNavigationBar).findFirst().orElseThrow();
        List<?> tabs = (List<?>) WheelRow.get(bar, "tabs");
        return WheelRow.get(tabs.getLast(), "previewContainer");
    }

    /** What the map says at each place. Null as long as it isn't there, is being made anew, or lacks one of them. */
    private static List<String> map() {
        Object land = MenuPart.works("previewStorage"), page = container();
        if (land == null || !DoorPart.mapStands() || (boolean) WheelRow.get(page, "isUpdating")) return null;
        Object[] biomes = (Object[]) WheelRow.get(WheelRow.get(page, "previewData"), "biomeId2BiomeData");
        List<String> says = new ArrayList<>();
        try {
            var at = land.getClass().getMethod("getBiome4", BlockPos.class);
            for (int[] p : PLACES) {
                short id = (short) at.invoke(land, new BlockPos(p[0], height(), p[1]));
                if (id < 0) return null;
                says.add(String.valueOf(WheelRow.get(biomes[id], "tag")));
            }
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        return says;
    }

    /** How high up the map looks. */
    private static int height() {
        try {
            Object preview = Class.forName("com.caeruleusTait.world.preview.WorldPreview").getMethod("get").invoke(null), view = preview.getClass().getMethod("renderSettings").invoke(preview);
            return ((BlockPos) view.getClass().getMethod("center").invoke(view)).getY();
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** The biome, the six figures of the climate and the height of the ground at each place. Asked of the generator: no land is made for it. */
    private List<String> world() {
        IntegratedServer server = MC.getSingleplayerServer();
        return server.submit(() -> {
            var level = server.overworld();
            var source = level.getChunkSource();
            List<String> is = new ArrayList<>();
            for (int[] p : PLACES) {
                var biome = level.getUncachedNoiseBiome(p[0] >> 2, y >> 2, p[1] >> 2).unwrapKey().orElseThrow().location();
                is.add(biome + ", ground " + source.getGenerator().getBaseHeight(p[0], p[1], Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState()) + ", " + source.randomState().sampler().sample(p[0] >> 2, 16, p[1] >> 2));
            }
            is.add("seed " + level.getSeed() + ", spawn " + level.getSharedSpawnPos().toShortString() + ", sea " + source.getGenerator().getSeaLevel());
            return is;
        }).join();
    }
}
