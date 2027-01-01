package dev.acemagex.wicket.start;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The command, the choice of mods and the look at the memory. */
class StartTest {

    private static final Launch.Versions V = new Launch.Versions("21.1.268", "4.0.45", "1.21.1", "20240808.144430");
    private static final List<String> BOOT = List.of("bootstraplauncher-2.0.2.jar", "securejarhandler-3.0.8.jar", "asm-commons-9.10.1.jar", "asm-util-9.10.1.jar", "asm-analysis-9.10.1.jar",
            "asm-tree-9.10.1.jar", "asm-9.10.1.jar", "JarJarFileSystems-0.4.1.jar");

    @TempDir
    Path dir;

    @Test
    void theCommandComesFromTheGameItself() {
        // as Prism starts it: everything on the class path, nothing on the module path
        final Properties p = game(BOOT, List.of("guava-32.jar", "minecraft-1.21.1-client.jar"));
        final List<String> c = arguments(p, 25);
        final List<String> modules = List.of(c.get(c.indexOf("-p") + 1).split(File.pathSeparator)), classes = List.of(c.get(c.indexOf("-cp") + 1).split(File.pathSeparator));
        assertEquals(BOOT, modules.stream().map(m -> Path.of(m).getFileName().toString()).toList());
        assertTrue(classes.contains(full("guava-32.jar")) && classes.contains(full("boot.jar")), "the game's libraries and the start class");
        assertTrue(c.contains("-Xmx1280M") && c.contains("-DignoreList=client-extra,x.jar") && c.contains("-DlibraryDirectory=" + dir.resolve("libraries").toAbsolutePath()), "its own libraries, not the player's");
        assertTrue(c.contains("-XX:MaxNewSize=320M") && c.contains("-XX:ReservedCodeCacheSize=192M"), "room for what stays, and for compiled code");
        assertTrue(c.contains("-Dsome.mod=on") && !c.contains("-D"), "a property from the settings");
        assertTrue(c.lastIndexOf("-Dwicket.game=42@7") > c.indexOf("-Dwicket.game=other"), "it must know which game to end with, whatever the settings say");
        assertEquals("wicketcastleserver", c.get(c.indexOf("--launchTarget") + 1));
        assertEquals("21.1.268", c.get(c.indexOf("--fml.neoForgeVersion") + 1));
        assertTrue(c.contains("-XX:+UseCompactObjectHeaders"));
        assertFalse(arguments(p, 21).contains("-XX:+UseCompactObjectHeaders"), "Java 21 doesn't know it and would not start");
        assertFalse(String.join(" ", c).toLowerCase().contains("eula"), "no start says yes to the terms");
    }

    @Test
    void anotherLauncherPutsTheModulesElsewhere() {
        final Properties p = game(List.of(), List.of("guava-32.jar"));
        p.setProperty("jdk.module.path", path(BOOT));
        final List<String> c = arguments(p, 25);
        assertEquals(path(BOOT), c.get(c.indexOf("-p") + 1));
        assertFalse(c.get(c.indexOf("-cp") + 1).contains("securejarhandler"));
    }

    @Test
    void aGameItCannotReadIsRefusedWithWhatIsMissing() {
        assertTrue(assertThrows(IllegalStateException.class, () -> arguments(game(BOOT.subList(0, 6), List.of()), 25)).getMessage().contains("asm-"));
        final Properties p = game(BOOT, List.of());
        p.remove("ignoreList");
        assertTrue(assertThrows(IllegalStateException.class, () -> arguments(p, 25)).getMessage().contains("ignoreList"));
    }

    /** Java itself reads the file back: a path with a space, a backslash and a letter that isn't English arrives as it was. */
    @Test
    void javaReadsTheArgumentsAsTheyWereWritten() throws Exception {
        final Path file = dir.resolve("start.args");
        final List<String> said = List.of("C:\\Users\\J\u00f6rg B\\libs", "a \"quoted\" word", "#5");
        final List<String> all = new ArrayList<>(List.of("-cp", System.getProperty("java.class.path"), Echo.class.getName(), dir.resolve("out.txt").toString()));
        all.addAll(said);
        Launch.write(file, all);
        final Process p = new ProcessBuilder(Launch.java(Path.of(System.getProperty("java.home"))).toString(), "@" + file).start();
        assertTrue(p.waitFor(60, TimeUnit.SECONDS) && p.exitValue() == 0);
        assertEquals(said, Files.readAllLines(dir.resolve("out.txt")));
    }

    static final class Echo {
        public static void main(final String[] a) throws Exception {
            Files.write(Path.of(a[0]), List.of(a).subList(1, a.length));
        }
    }

    @Test
    void modsForThePlayersSideStayOutUnlessTheCastleNeedsThem() {
        final List<Mods.Jar> jars = List.of(
                jar("plain", false), jar("shader", true), jar("marked", false),
                jar("photon", true), new Mods.Jar("spells.jar", Set.of("spells"), Set.of("photon", "minecraft", "stops_it"), false),
                jar("jei", false), jar("wanted", true), jar("stops_it", false),
                new Mods.Jar("library.jar", Set.of(), Set.of(), false), jar("wicket", false));
        assertEquals(List.of("plain.jar", "photon.jar", "spells.jar", "jei.jar", "wanted.jar", "library.jar", "wicket.jar"),
                Mods.chosen(jars, Set.of("marked.jar", "jei.jar", "wicket.jar"), Set.of("minecraft", "jei", "plain", "stops_it"), Set.of("stops_it", "wicket"), Set.of("wanted", "stops_it")));
    }

    @Test
    void aLaunchersRecordSaysWhoseSideAModIsFor() {
        assertEquals("a b.jar", Mods.clientFile("name = \"A\"\nfilename = \"a b.jar\"\nside = \"client\"\n"));
        assertEquals("a.jar", Mods.clientFile("filename = 'a.jar'\r\nside = 'client'\r\n"));
        assertNull(Mods.clientFile("filename = \"a.jar\"\nside = \"both\"\n"));
        assertNull(Mods.clientFile("filename = \"a.jar\"\n"));
    }

    @Test
    void windowsHasNoMoreThanItCanStillPromise() {
        assertEquals(2, Memory.usable(9, 2, true));
        assertEquals(9, Memory.usable(9, 2, false), "elsewhere that figure is the swap space alone");
        assertTrue(Memory.freeMb() > 0);
    }

    @Test
    void aGameStillLoadingKeepsRoomForItself() {
        assertEquals(6700, Memory.toCome(5000, 800));
        assertEquals(4700, Memory.toCome(2000, 800), "a small heap can fill no more than itself");
        // the settings as shipped, and a heap that only a world would fill
        assertTrue(14_000 - Memory.toCome(12_000, 800) >= 4500, "14 GB free: the castle starts early");
        assertFalse(9_000 - Memory.toCome(12_000, 800) >= 4500, "9 GB free: it waits for the title");
        assertEquals(0, Memory.toCome(1000, 9000), "one that has taken more than was reckoned");
        assertTrue(Memory.toComeMb() > 0);
    }

    @Test
    void aCastleRestsOnlyWhereThereIsRoomBesideTheGame() {
        assertTrue(Memory.roomForRest(1500, 0));
        assertFalse(Memory.roomForRest(1499, 0));
        assertFalse(Memory.roomForRest(4000, 3000), "a world that is only about to open takes its share first");
    }

    @Test
    void aWorldBesideTheCastleIsReckonedWithTheHeapItFills() {
        assertEquals(3000, Memory.aWorldTakes(6000, 4000));
        assertEquals(3000, Memory.aWorldTakes(12_000, 4000), "what a larger heap fills until the crossing");
        assertEquals(1500, Memory.aWorldTakes(3000, 2500), "a small heap can fill no more than itself");
        assertEquals(1000, Memory.aWorldTakes(12_000, 7000), "one that has taken more than was reckoned");
        assertTrue(Memory.aWorldTakesMb() >= 1000);
    }

    private static Mods.Jar jar(final String id, final boolean client) {
        return new Mods.Jar(id + ".jar", Set.of(id), Set.of(), client);
    }

    private List<String> arguments(final Properties p, final int java) {
        return Launch.arguments(p, java, V, dir, dir.resolve("libraries"), dir.resolve("boot.jar"), 1280, List.of("some.mod=on", " ", "wicket.game=other"), "42@7");
    }

    private Properties game(final List<String> boot, final List<String> others) {
        final Properties p = new Properties();
        final List<String> all = new ArrayList<>(others);
        all.addAll(boot);
        p.setProperty("java.class.path", path(all));
        p.setProperty("ignoreList", "client-extra,x.jar");
        return p;
    }

    private String path(final List<String> names) {
        return String.join(File.pathSeparator, names.stream().map(this::full).toList());
    }

    private String full(final String name) {
        return dir.resolve(name).toAbsolutePath().toString();
    }
}
