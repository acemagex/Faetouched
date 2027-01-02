package dev.acemagex.wicket.room;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.flight.Plan;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BuildingTest {

    private static final Predicate<String> ALL = m -> true;

    @TempDir
    Path at;

    @BeforeAll
    static void game() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static byte[] zip(final Map<String, String> files) throws IOException {
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(all)) {
            for (final Map.Entry<String, String> e : files.entrySet()) {
                out.putNextEntry(new ZipEntry(e.getKey()));
                out.write(e.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return all.toByteArray();
    }

    private static List<String> files(final Path in) throws IOException {
        if (!Files.exists(in)) return List.of();
        try (var all = Files.walk(in)) {
            return all.filter(Files::isRegularFile).map(p -> in.relativize(p).toString().replace('\\', '/')).sorted().toList();
        }
    }

    @Test
    void wicketsOwnCastleIsACastle() throws IOException {
        final Path world = at.resolve("world");
        final Plan p = Building.put(at, "", ALL, world);
        assertEquals(p.distance(), Building.plan(world).distance(), "the game reads what the castle wrote");
        assertTrue(files(world).stream().anyMatch(n -> n.startsWith("region/r.")), files(world).toString());
    }

    /** What the author builds on and saves is the same castle, without the empty land one meets while flying about. */
    @Test
    void aCastleCanBeSavedAndPutUpAgain() throws IOException {
        final Path world = at.resolve("world"), own = at.resolve(Building.OWN);
        Building.put(at, "", ALL, world);
        final int all = pack(world, own, "work");
        final Path far = world.resolve("region/r.5.5.mca");
        try (RegionFile f = new RegionFile(new RegionStorageInfo("castle", Level.OVERWORLD, "region"), far, far.getParent(), false); DataOutputStream d = f.getChunkDataOutputStream(new ChunkPos(165, 165))) {
            NbtIo.write(new CompoundTag(), d);
        }
        final Path again = at.resolve("again");
        Building.put(at, "", ALL, again);
        assertFalse(files(again).contains("region/r.5.5.mca"));
        assertEquals(all, pack(world, own, "work-2"), "the empty chunk counts");
        assertEquals(all, pack(again, own, "work-3"), "some of it was lost");
        assertTrue(all >= 16, "only " + all + " chunks");
    }

    /** A building whose level.dat was lost is none that the game could open, and is somebody's work all the same. */
    @Test
    void whatLiesInTheWayIsKept() throws IOException {
        final Path world = at.resolve("saves/wickets_castle");
        assertNull(Building.aside(world), "nothing was there");
        for (final String work : List.of("the first", "the second")) {
            Files.createDirectories(world.resolve("region"));
            Files.writeString(world.resolve("region/r.0.0.mca"), work);
            final Path left = Building.aside(world);
            assertFalse(Files.exists(world), "its place is free");
            assertEquals(work, Files.readString(left.resolve("region/r.0.0.mca")));
        }
        assertEquals("the first", Files.readString(at.resolve("saves/wickets_castle-left-1/region/r.0.0.mca")), "the one before it is still there");
    }

    /** A file of Wicket's own land that says something else in castle.json, so that one can tell which castle stands. */
    private void castle(final String name, final int roam, final String mods, final Map<String, String> picture) throws IOException {
        final Path world = at.resolve("made-" + roam);
        Building.unpack(Building.class.getResourceAsStream("/wicket/castle.zip"), "", ALL, world);
        final String plan = Files.readString(world.resolve(Building.PLAN)).replaceFirst("\"roam\": *\\d+", "\"roam\": " + roam);
        Files.writeString(world.resolve(Building.PLAN), plan.replaceFirst("\\{", "{\"mods\": [" + mods + "],"));
        for (final Map.Entry<String, String> e : picture.entrySet()) {
            Files.createDirectories(world.resolve("picture"));
            Files.writeString(world.resolve("picture").resolve(e.getKey()), e.getValue());
        }
        pack(world, at.resolve(Building.file(name)), "work-of-" + roam);
    }

    private int pack(final Path world, final Path file, final String work) throws IOException {
        return Building.pack(world, file, Files.createDirectory(at.resolve(work)), ALL);
    }

    private Building.Saved save(final Path world, final String work) throws IOException {
        return Building.save(at, world, ALL, Files.createDirectories(at.resolve(work)));
    }

    /** One more chunk with one kind of block in it. */
    private static void build(final Path world, final String block) throws IOException {
        final CompoundTag kind = new CompoundTag(), states = new CompoundTag(), section = new CompoundTag(), chunk = new CompoundTag();
        kind.putString("Name", block);
        final ListTag kinds = new ListTag(), sections = new ListTag();
        kinds.add(kind);
        states.put("palette", kinds);
        section.put("block_states", states);
        sections.add(section);
        chunk.put("sections", sections);
        final Path far = world.resolve("region/r.5.5.mca");
        try (RegionFile f = new RegionFile(new RegionStorageInfo("castle", Level.OVERWORLD, "region"), far, far.getParent(), false); DataOutputStream d = f.getChunkDataOutputStream(new ChunkPos(165, 165))) {
            NbtIo.write(chunk, d);
        }
    }

    private double roams(final String wanted, final Predicate<String> mods, final String world) throws IOException {
        return Building.put(at, wanted, mods, at.resolve(world)).roam();
    }

    /** The one thing that must never happen: whoever builds on a pack's castle and has chosen their own again meanwhile keeps both. */
    @Test
    void aSaveGoesBackToTheCastleItsWorldWasMadeOf() throws IOException {
        castle("", 11, "", Map.of());
        castle("crescent", 22, "", Map.of());
        final Path own = at.resolve(Building.OWN), named = at.resolve("config/wicket/castles/crescent.zip"), world = at.resolve("saves/any name at all");
        final byte[] ownWas = Files.readAllBytes(own);
        assertEquals(22, Building.putToBuild(at, "crescent", ALL, world).roam());
        Files.writeString(world.resolve(Building.PLAN), Files.readString(world.resolve(Building.PLAN)).replace("\"roam\": 22", "\"roam\": 33"));
        // the settings ask for the player's own by now, and its world is there too
        assertEquals(11, Building.putToBuild(at, "", ALL, at.resolve("saves/wickets_castle")).roam());
        assertEquals("", save(world, "work").kept(), "it is the file this world was made of");
        assertArrayEquals(ownWas, Files.readAllBytes(own), "the player's own castle was written over");
        assertEquals(33, roams("crescent", ALL, "again"));
        final byte[] namedIs = Files.readAllBytes(named);
        assertEquals(Building.OWN, Building.save(at, at.resolve("saves/wickets_castle"), ALL, Files.createDirectory(at.resolve("work-2"))).file());
        assertArrayEquals(namedIs, Files.readAllBytes(named), "and the other way round");
    }

    @Test
    void aWorldThatNamesNoCastleIsSavedNowhere() throws IOException {
        castle("", 11, "", Map.of());
        final byte[] was = Files.readAllBytes(at.resolve(Building.OWN));
        final Path world = at.resolve("world");
        Building.putToBuild(at, "", ALL, world);
        for (final String s : List.of("", "../castle", "Crescent")) {
            Files.writeString(world.resolve("castle_name.txt"), s);
            assertThrows(IOException.class, () -> Building.save(at, world, ALL, at.resolve("work")), s);
        }
        assertArrayEquals(was, Files.readAllBytes(at.resolve(Building.OWN)));
    }

    /** Something must stand where the player comes in. But nobody builds on another castle than the one they asked for. */
    @Test
    void anotherCastleStandsInForOneThatCantButIsNeverBuiltOn() throws IOException {
        castle("", 11, "", Map.of());
        castle("modded", 22, "\"here\", \"gone\"", Map.of());
        Files.writeString(at.resolve(Building.file("broken")), "no zip at all");
        final Predicate<String> mods = "here"::equals;
        for (final String wanted : List.of("missing", "broken", "modded", "../castle")) {
            assertEquals(11, roams(wanted, mods, "stands"), wanted);
            final Path world = at.resolve("saves/" + wanted.length());
            assertThrows(Exception.class, () -> Building.putToBuild(at, wanted, mods, world), wanted);
            assertEquals(List.of(), files(world), wanted);
        }
        assertEquals(22, roams("modded", ALL, "stands"));
        // the player's own, too: Wicket's in its place would be saved over it
        Files.writeString(at.resolve(Building.OWN), "half a zip");
        assertThrows(Exception.class, () -> Building.putToBuild(at, "", ALL, at.resolve("saves/own")));
        assertEquals(List.of(), files(at.resolve("saves/own")));
    }

    /** The game puts air where a lost mod's blocks were, and a save would make that last. */
    @Test
    void aCastleIsNotSavedWithoutItsMods() throws IOException {
        castle("modded", 22, "\"gone\"", Map.of());
        final Path world = at.resolve("world"), file = at.resolve(Building.file("modded"));
        final byte[] was = Files.readAllBytes(file);
        Building.putToBuild(at, "modded", ALL, world);
        assertTrue(assertThrows(IOException.class, () -> Building.save(at, world, "here"::equals, at.resolve("work"))).getMessage().contains("gone"));
        assertArrayEquals(was, Files.readAllBytes(file));
    }

    /** The same with the mod there again by the time of the save: the holes are in the world by then. */
    @Test
    void aWorldThatWasOpenWithoutItsModsIsNotSaved() throws IOException {
        castle("modded", 22, "\"gone\"", Map.of());
        final Path world = at.resolve("world"), file = at.resolve(Building.file("modded"));
        Building.putToBuild(at, "modded", ALL, world);
        Building.opens(world, ALL);
        Building.opened(world, ALL);
        save(world, "work");
        final byte[] saved = Files.readAllBytes(file);
        assertTrue(assertThrows(IOException.class, () -> Building.opens(world, "here"::equals)).getMessage().contains("gone"));
        Building.opened(world, "here"::equals);
        assertTrue(assertThrows(IOException.class, () -> save(world, "work-2")).getMessage().contains("gone"));
        Building.opened(world, ALL);
        assertThrows(IOException.class, () -> save(world, "work-3"), "once is enough");
        assertArrayEquals(saved, Files.readAllBytes(file));
        Files.delete(world.resolve("castle_opened_without.txt"));
        save(world, "work-4");
    }

    /** Nobody writes down what they built with. A castle with a hole still stands, but nobody builds on it until the mod is back. */
    @Test
    void aCastleKnowsWhoseBlocksStandInIt() throws IOException {
        castle("", 11, "", Map.of());
        final Path world = at.resolve("world"), built = world.resolve("built_with.txt");
        Building.putToBuild(at, "", ALL, world);
        assertFalse(Files.exists(built), "the game's own blocks are always there");
        build(world, "create:brass_block");
        save(world, "work");
        assertEquals(List.of("create"), Files.readAllLines(built));
        final Predicate<String> without = m -> !m.equals("create");
        assertTrue(assertThrows(IOException.class, () -> Building.putToBuild(at, "", without, at.resolve("new"))).getMessage().contains("create"));
        assertEquals(List.of(), files(at.resolve("new")));
        assertTrue(assertThrows(IOException.class, () -> Building.opens(world, without)).getMessage().contains("create"));
        assertEquals(11, roams("", without, "stands"));
        Building.putToBuild(at, "", ALL, at.resolve("new"));
        assertEquals(List.of("create"), Files.readAllLines(at.resolve("new/built_with.txt")), "it goes along in the file");
        Files.delete(world.resolve("region/r.5.5.mca"));
        save(world, "work-2");
        assertFalse(Files.exists(built), "it was taken down again");
        Building.putToBuild(at, "", without, at.resolve("last"));
    }

    /** A pack brings a new castle under the old name, or the player lays another one there: a save keeps it. */
    @Test
    void aCastleThatIsNotThisWorldsIsKeptBesideIt() throws IOException {
        castle("crescent", 22, "", Map.of());
        final Path file = at.resolve(Building.file("crescent")), world = at.resolve("world"), left = at.resolve("config/wicket/castles/crescent-left-1.zip");
        Building.putToBuild(at, "crescent", ALL, world);
        castle("crescent", 33, "", Map.of());
        final byte[] other = Files.readAllBytes(file);
        assertEquals("config/wicket/castles/crescent-left-1.zip", save(world, "work").kept());
        assertArrayEquals(other, Files.readAllBytes(left));
        assertEquals(22, roams("crescent", ALL, "stands"));
        assertEquals("", save(world, "work-2").kept(), "this is its own by now");
        // a world from before 0.14 doesn't know what it was made of
        Files.delete(world.resolve("castle_was.txt"));
        assertEquals("config/wicket/castles/crescent-left-2.zip", save(world, "work-3").kept());
        assertArrayEquals(other, Files.readAllBytes(left), "the first one is still there");
        // a save that fails leaves nothing behind
        Files.delete(world.resolve("castle_was.txt"));
        Files.move(world.resolve("region"), at.resolve("elsewhere"));
        assertTrue(assertThrows(IOException.class, () -> save(world, "work-4")).getMessage().contains("nothing stands"));
        assertFalse(Files.exists(at.resolve("config/wicket/castles/crescent-left-3.zip")));
    }

    @Test
    void thePictureStaysWithItsCastle() throws IOException {
        castle("", 11, "", Map.of("picture.json", "the player's"));
        castle("crescent", 22, "\"here\"", Map.of("picture.json", "{}", "sky.png", "blue", "notes.txt", "none of it"));
        final Path world = at.resolve("world");
        Building.putToBuild(at, "crescent", ALL, world);
        Building.save(at, world, ALL, Files.createDirectory(at.resolve("work")));
        final Map<String, byte[]> picture = Building.picture(at, "crescent", ALL).files();
        assertEquals(Building.words(world), Building.picture(at, "crescent", ALL).of(), "by this the game tells whose picture it is");
        assertEquals(List.of("picture.json", "sky.png"), List.copyOf(picture.keySet()));
        assertEquals("blue", new String(picture.get("sky.png"), StandardCharsets.UTF_8));
        for (final Building.Picture p : List.of(Building.picture(at, "", ALL), Building.picture(at, "crescent", m -> false), Building.picture(at, "missing", ALL))) {
            assertEquals(List.of("picture.json"), List.copyOf(p.files().keySet()), "the picture is of the castle that stands");
            assertEquals("the player's", new String(p.files().get("picture.json"), StandardCharsets.UTF_8));
        }
        castle("", 12, "", Map.of());
        assertEquals(Map.of(), Building.picture(at, "missing", ALL).files(), "one without a picture");
    }

    /** Few bytes in the file, and more than the memory holds once they are unpacked. */
    @Test
    void aPictureThatWouldFillTheMemoryIsNone() throws IOException {
        castle("crescent", 22, "", Map.of("picture.json", "{}", "sky.png", " ".repeat(Building.LARGEST_PICTURE - 2)));
        assertEquals(2, Building.picture(at, "crescent", ALL).files().size(), "as large as one may be");
        castle("crescent", 23, "", Map.of("picture.json", "{}", "sky.png", " ".repeat(Building.LARGEST_PICTURE - 1)));
        final Building.Picture p = Building.picture(at, "crescent", ALL);
        assertEquals(Map.of(), p.files());
        assertFalse(p.of().isEmpty(), "the castle still stands");
    }

    @Test
    void aFileCanPutNothingElsewhere() throws IOException {
        final Path world = at.resolve("deep/world");
        Building.put(at, "", ALL, at.resolve("first"));
        final String plan = Files.readString(at.resolve("first/castle.json"));
        Building.unpack(new ByteArrayInputStream(zip(Map.of("castle.json", plan, "region/r.0.0.mca", "", "../evil.txt", "", "region/../../r.0.0.mca", "", "level.dat", "", "datapacks/a.zip", "", "/region/r.1.1.mca", "", "region/r.0.0.mca.exe", "", "picture/a/../../b.png", "", "picture/run.exe", ""))), "", ALL, world);
        assertEquals(List.of("castle.json", "region/r.0.0.mca"), files(world));
        assertEquals(List.of("world/castle.json", "world/region/r.0.0.mca"), files(at.resolve("deep")));
    }

    @Test
    void aBrokenOneWritesNothingAndWicketsTakesItsPlace() throws IOException {
        for (final Map<String, String> broken : List.of(Map.of("region/r.0.0.mca", ""), Map.of("castle.json", "{}", "region/r.0.0.mca", ""), Map.of("notes.txt", ""))) {
            final Path world = at.resolve("broken");
            assertThrows(Exception.class, () -> Building.unpack(new ByteArrayInputStream(zip(broken)), "", ALL, world), broken.toString());
            assertEquals(List.of(), files(world));
        }
        final Path own = at.resolve(Building.OWN);
        Files.createDirectories(own.getParent());
        Files.writeString(own, "no zip at all");
        Building.put(at, "", ALL, at.resolve("world"));
        assertTrue(files(at.resolve("world")).size() > 1);
    }
}
