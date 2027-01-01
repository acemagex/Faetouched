package dev.acemagex.wicket.start;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The castle's server may do what it likes in its folder: nothing of it reaches the player's worlds, settings or passwords. */
class FolderTest {

    @TempDir
    Path game;
    private Path castle;
    private final List<Path> links = new ArrayList<>();

    @BeforeEach
    void aGame() throws IOException {
        castle = Folder.of(game);
        put("saves/Home/level.dat", "the player's world");
        put("config/some.toml", "a = 1");
        put("config/key.json", "secret");
        put("kubejs/startup_scripts/items.js", "items");
        put("kubejs/exported/big.json", "big");
        put("mods/a.jar", "A");
        put("mods/b.jar", "B");
    }

    /** JUnit can't delete a folder that still holds a junction. */
    @AfterEach
    void noLinksLeft() throws IOException {
        for (final Path l : links) Files.deleteIfExists(l);
    }

    @Test
    void itGetsCopiesWithoutWhatIsNeverCopied() throws IOException {
        copy("config", "kubejs", "not_there");
        assertEquals("a = 1", text(castle.resolve("config/some.toml")));
        assertEquals("items", text(castle.resolve("kubejs/startup_scripts/items.js")));
        assertFalse(Files.exists(castle.resolve("config/key.json")), "a password");
        assertFalse(Files.exists(castle.resolve("kubejs/exported")), "a folder left out");
        Files.writeString(castle.resolve("config/some.toml"), "changed by the castle");
        assertEquals("a = 1", text(game.resolve("config/some.toml")), "the player's own setting");
        copy("config", "kubejs");
        assertEquals("a = 1", text(castle.resolve("config/some.toml")), "the next castle starts from the player's settings again");
    }

    @Test
    void aFileThePlayerNoLongerHasGoesAndTheCastlesOwnStays() throws IOException {
        copy("config", "kubejs");
        put("wicket/castle/config/made_there.toml", "own");
        Files.delete(game.resolve("kubejs/startup_scripts/items.js"));
        copy("config", "kubejs");
        assertFalse(Files.exists(castle.resolve("kubejs/startup_scripts/items.js")));
        assertTrue(Files.exists(castle.resolve("config/made_there.toml")));
    }

    @Test
    void aFolderOutsideTheGameIsRefused() {
        for (final String bad : new String[] {"../elsewhere", "", ".", "config/../.."}) assertThrows(IOException.class, () -> copy(bad), bad);
    }

    @Test
    void itGetsTheModsNamedAndNoOthers() throws IOException {
        Folder.mods(game.resolve("mods"), castle, List.of("a.jar", "b.jar"));
        put("mods/a.jar", "A, a newer one");
        Folder.mods(game.resolve("mods"), castle, List.of("a.jar"));
        assertEquals("A, a newer one", text(castle.resolve("mods/a.jar")));
        assertFalse(Files.exists(castle.resolve("mods/b.jar")));
        assertEquals("B", text(game.resolve("mods/b.jar")), "the player's jar, of which only the link went");
    }

    @Test
    void itsLibrariesHoldMinecraftUnderTheServersNameTooAndThePlayersStayAsTheyAre() throws IOException {
        final Launch.Versions v = new Launch.Versions("21.1.268", "4.0.45", "1.21.1", "20240808.144430");
        final String client = "net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430", server = "net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar";
        put("libs/" + client + "-srg.jar", "classes");
        put("libs/" + client + "-extra.jar", "pictures");
        for (final String n : new String[] {"client", "universal"}) put("libs/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-" + n + ".jar", n);
        final Path own = Folder.libraries(game.resolve("libs"), castle, v);
        assertEquals("classes", text(own.resolve(server)));
        assertEquals("classes", text(own.resolve(client + "-srg.jar")));
        assertEquals("pictures", text(own.resolve(client + "-extra.jar")));
        assertEquals("universal", text(own.resolve("net/neoforged/neoforge/21.1.268/neoforge-21.1.268-universal.jar")));
        assertFalse(Files.exists(game.resolve("libs/net/minecraft/server")), "nothing is put among the player's");
        // the launcher put another file there since
        Files.delete(game.resolve("libs/" + client + "-srg.jar"));
        put("libs/" + client + "-srg.jar", "newer classes");
        Folder.libraries(game.resolve("libs"), castle, v);
        assertEquals("newer classes", text(own.resolve(server)));
        Files.delete(game.resolve("libs/" + client + "-extra.jar"));
        Files.delete(own.resolve(client + "-extra.jar"));
        assertThrows(IOException.class, () -> Folder.libraries(game.resolve("libs"), castle, v), "a library that is missing is said at once");
    }

    @Test
    void aFoldersOwnFilesComeWithoutTheFoldersInIt() throws IOException {
        put("local/switch.json", "on");
        put("local/dumps/big.json", "big");
        copy("local/*");
        assertEquals("on", text(castle.resolve("local/switch.json")));
        assertFalse(Files.exists(castle.resolve("local/dumps")));
        assertThrows(IOException.class, () -> copy("/*"), "the whole game's folder");
    }

    @Test
    void switchesAreOffInTheCastleAndThePlayersStayAsTheyAre() throws IOException {
        Folder.switches(castle);
        final String asked = "{\n  \"enableWarning\": true,\n  \"enableMirrorCreation\": true\n}";
        final String world = "{\n  \"server\": {\n    \"force_default_world_preset\": true\n  }\n}";
        put("config/immersive_portals.json", asked);
        put("config/wover/main.json", world);
        final String rivers = "# generateStreams=true is a comment\ngenerateStreams=true\ngenerateLakes=true\nplayersHelpServer=true\nlargeRivers=true\nlargeRiverInTerrain=true\n";
        put("config/reflowing.properties", rivers);
        for (int start = 1; start <= 2; start++) {
            copy("config");
            Folder.switches(castle);
            assertEquals("{\n  \"server\": {\n    \"force_default_world_preset\": false\n  }\n}", text(castle.resolve("config/wover/main.json")));
            assertEquals("{\n  \"enableWarning\": false,\n  \"enableMirrorCreation\": true\n}", text(castle.resolve("config/immersive_portals.json")));
            assertEquals("# generateStreams=true is a comment\ngenerateStreams=false\ngenerateLakes=false\nplayersHelpServer=false\nlargeRivers=false\nlargeRiverInTerrain=true\n", text(castle.resolve("config/reflowing.properties")));
        }
        assertEquals(rivers, text(game.resolve("config/reflowing.properties")));
        assertEquals(asked, text(game.resolve("config/immersive_portals.json")));
        assertEquals(world, text(game.resolve("config/wover/main.json")));
    }

    @Test
    void noMapIsDrawnOfTheCastleAndThePlayersStayAsTheyAre() throws IOException {
        Folder.switches(castle);
        assertFalse(Files.exists(castle.resolve("journeymap")), "nobody there who draws maps");
        // the first start: JourneyMap has written nothing yet
        put("wicket/castle/mods/journeymap-neoforge-1.21.1-6.0.11.jar", "a jar");
        Folder.switches(castle);
        final Path global = castle.resolve("journeymap/server/6.0/journeymap.server.global.config");
        for (final String what : List.of("surface", "topo", "biome", "cave")) assertTrue(text(global).contains("\"" + what + "Mapping\": \"NONE\""), what);
        // the later ones: its own files, of whatever version
        final String was = "// Mapping: \"ALL\"\n{\n  \"teleport\": \"OPS\",\n  \"surfaceMapping\": \"ALL\",\n  \"caveMapping\": \"OPS\",\n  \"radarEnabled\": \"ALL\"\n}";
        put("wicket/castle/journeymap/server/6.1/journeymap.server.minecraft~overworld.config", was);
        put("journeymap/server/6.1/journeymap.server.minecraft~overworld.config", was);
        for (int start = 1; start <= 2; start++) {
            Folder.switches(castle);
            assertEquals("// Mapping: \"ALL\"\n{\n  \"teleport\": \"OPS\",\n  \"surfaceMapping\": \"NONE\",\n  \"caveMapping\": \"NONE\",\n  \"radarEnabled\": \"ALL\"\n}", text(castle.resolve("journeymap/server/6.1/journeymap.server.minecraft~overworld.config")));
        }
        assertEquals(was, text(game.resolve("journeymap/server/6.1/journeymap.server.minecraft~overworld.config")));
    }

    @Test
    void theWorldGoesAndWhatALinkInItLeadsToStays() throws Exception {
        put("wicket/castle/world/region/r.0.0.mca", "castle");
        link(castle.resolve("world/link"), game.resolve("saves"));
        Folder.clean(castle);
        assertFalse(Files.exists(castle.resolve("world")));
        assertEquals("the player's world", text(game.resolve("saves/Home/level.dat")));
        Folder.clean(castle);
    }

    @Test
    void aWorldThatIsItselfALinkIsLeftAlone() throws Exception {
        Files.createDirectories(castle);
        link(castle.resolve("world"), game.resolve("saves"));
        assertThrows(IOException.class, () -> Folder.clean(castle));
        assertEquals("the player's world", text(game.resolve("saves/Home/level.dat")));
    }

    @Test
    void aLinkBesideTheWorldIsLeftAloneToo() throws Exception {
        Files.createDirectories(castle);
        link(castle.resolve("mods"), game.resolve("mods"));
        assertThrows(IOException.class, () -> Folder.mods(game.resolve("mods"), castle, List.of("a.jar")));
        assertEquals("B", text(game.resolve("mods/b.jar")), "the player's jar that the castle doesn't get");

        link(castle.resolve("config"), game.resolve("config"));
        assertThrows(IOException.class, () -> copy("config"));
        // and one further down, whose files would all look like copies already made
        Files.createDirectories(castle.resolve("kubejs"));
        link(castle.resolve("kubejs/startup_scripts"), game.resolve("kubejs/startup_scripts"));
        assertThrows(IOException.class, () -> copy("kubejs"));
        assertEquals("items", text(game.resolve("kubejs/startup_scripts/items.js")));
    }

    @Test
    void aFolderNoLongerCopiedIsNotEmptiedThroughALink() throws Exception {
        copy("kubejs");
        Files.delete(castle.resolve("kubejs/startup_scripts/items.js"));
        Files.delete(castle.resolve("kubejs/startup_scripts"));
        link(castle.resolve("kubejs/startup_scripts"), game.resolve("kubejs/startup_scripts"));
        assertThrows(IOException.class, () -> copy("config"));
        assertEquals("items", text(game.resolve("kubejs/startup_scripts/items.js")));
    }

    @Test
    void aCastleThatIsItselfALinkIsLeftAlone() throws Exception {
        put("elsewhere/world/level.dat", "somebody's world");
        Files.createDirectories(castle.getParent());
        link(castle, game.resolve("elsewhere"));
        assertThrows(IOException.class, () -> Folder.clean(castle));
        assertEquals("somebody's world", text(game.resolve("elsewhere/world/level.dat")));
    }

    @Test
    void aFolderThePlayerKeepsElsewhereIsCopied() throws Exception {
        put("elsewhere/other.toml", "b = 2");
        link(game.resolve("defaultconfigs"), game.resolve("elsewhere"));
        copy("defaultconfigs");
        assertEquals("b = 2", text(castle.resolve("defaultconfigs/other.toml")));
    }

    @Test
    void whatChangedItsKindOrMayNotBeWrittenStopsNoLaterStart() throws IOException {
        put("config/locked.toml", "1");
        assertTrue(game.resolve("config/locked.toml").toFile().setReadOnly());
        put("wicket/castle/mods/.made_there/x", "a mod's own folder");
        Folder.mods(game.resolve("mods"), castle, List.of("a.jar"));
        copy("config", "wicket", "wicket/castle");
        assertFalse(Files.exists(castle.resolve("wicket")), "the castle in itself");

        assertTrue(game.resolve("config/locked.toml").toFile().setWritable(true));
        put("config/locked.toml", "22");
        Files.delete(game.resolve("config/some.toml"));
        put("config/some.toml/inside.toml", "a folder now");
        Folder.mods(game.resolve("mods"), castle, List.of("a.jar"));
        copy("config");
        assertEquals("22", text(castle.resolve("config/locked.toml")));
        assertEquals("a folder now", text(castle.resolve("config/some.toml/inside.toml")));
    }

    @Test
    void theServerListensHereAlone() throws IOException {
        Files.createDirectories(castle);
        Folder.settings(castle, 4711);
        final Properties p = new Properties();
        try (InputStream in = Files.newInputStream(castle.resolve("server.properties"))) {
            p.load(in);
        }
        assertEquals("127.0.0.1", p.getProperty("server-ip"));
        assertEquals("4711", p.getProperty("server-port"));
        assertEquals("minecraft:flat", p.getProperty("level-type"));
        assertEquals("{\"biome\":\"minecraft:the_void\",\"layers\":[{\"block\":\"minecraft:air\",\"height\":1}]}", p.getProperty("generator-settings"));
    }

    @Test
    void onlyAnAcceptedPageIsAYes() throws IOException {
        assertFalse(Terms.accepted(castle), "no file");
        Files.createDirectories(castle);
        Files.writeString(castle.resolve("eula.txt"), "eula=false");
        assertFalse(Terms.accepted(castle), "what Minecraft writes by itself");
        Terms.accept(castle);
        assertTrue(Terms.accepted(castle));
    }

    /** A junction on Windows, which needs no rights, and is a folder to Java; a symbolic link elsewhere. */
    private void link(final Path at, final Path to) throws Exception {
        links.add(at);
        if (!System.getProperty("os.name").startsWith("Windows")) {
            Files.createSymbolicLink(at, to);
            return;
        }
        final Process p = new ProcessBuilder("cmd", "/c", "mklink", "/J", at.toString(), to.toString()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        assertTrue(p.waitFor(20, TimeUnit.SECONDS) && p.exitValue() == 0, "no junction made");
    }

    private void copy(final String... folders) throws IOException {
        Folder.copies(game, castle, List.of(folders), List.of("config/key.json", "kubejs/exported"));
    }

    private void put(final String name, final String text) throws IOException {
        final Path f = game.resolve(name);
        Files.createDirectories(f.getParent());
        Files.deleteIfExists(f);
        Files.writeString(f, text);
    }

    private static String text(final Path f) throws IOException {
        return Files.readString(f);
    }
}
