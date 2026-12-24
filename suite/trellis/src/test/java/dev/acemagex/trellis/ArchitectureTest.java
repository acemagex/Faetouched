package dev.acemagex.trellis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The cut between Trellis's core and its wiring to Stint, held on the compiled classes (the contract's "The boundary, as
 * an interface"): only {@code wiring} names Stint; {@code core.rules} and {@code core.data} name no game, loader or Heddle
 * class, so their plain tests need no game. tools/suite.js check has no rule per package, so this is Trellis's own.
 * A class file's names are in its constant pool as UTF-8 text, so a search of its bytes finds a reference however it is
 * written (a type, a descriptor, a reflection string).
 */
class ArchitectureTest {

    static final String WIRING = "dev/acemagex/trellis/wiring/";
    static final List<String> ONLY_IN_WIRING = List.of("dev/acemagex/stint", "dev.acemagex.stint", "dev/acemagex/helve", "dev.acemagex.helve");
    static final List<String> NOT_IN_RULES = List.of("net/minecraft", "net.minecraft", "net/neoforged", "net.neoforged",
            "dev/acemagex/heddle", "dev.acemagex.heddle", "com/mojang/blaze3d");

    private static List<Path> classes() {
        final String dirs = System.getProperty("trellis.classes");
        assertTrue(dirs != null && !dirs.isEmpty(), "trellis.classes is set by build.gradle");
        final List<Path> out = new ArrayList<>();
        for (final String d : dirs.split(File.pathSeparator)) {
            final Path root = Path.of(d);
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> s = Files.walk(root)) {
                s.filter(p -> p.toString().endsWith(".class")).forEach(out::add);
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    /** Problems in one class's bytes: what it names that its package may not. */
    static List<String> problems(final String className, final byte[] bytes) {
        final String text = new String(bytes, StandardCharsets.ISO_8859_1);
        final List<String> out = new ArrayList<>();
        if (!className.startsWith(WIRING)) for (final String n : ONLY_IN_WIRING) if (text.contains(n)) out.add(className + " names " + n);
        final boolean rules = className.startsWith("dev/acemagex/trellis/core/rules/") || className.startsWith("dev/acemagex/trellis/core/data/");
        if (rules) for (final String n : NOT_IN_RULES) if (text.contains(n)) out.add(className + " (a rules or data class) names " + n);
        return out;
    }

    @Test
    void onlyTheWiringNamesStintOrHelveAndTheRulesNameNoGame() throws IOException {
        final List<Path> all = classes();
        assertTrue(all.size() > 20, "the classes were found (" + all.size() + ")");
        int rules = 0;
        int wiring = 0;
        final List<String> problems = new ArrayList<>();
        for (final Path p : all) {
            final String name = p.toString().replace(File.separatorChar, '/');
            final String cls = name.substring(name.indexOf("dev/acemagex/"));
            if (cls.startsWith("dev/acemagex/trellis/core/rules/")) rules++;
            final byte[] bytes = Files.readAllBytes(p);
            if (cls.startsWith(WIRING) && new String(bytes, StandardCharsets.ISO_8859_1).contains(ONLY_IN_WIRING.get(0))) wiring++;
            problems.addAll(problems(cls, bytes));
        }
        assertTrue(rules > 10, "the rules' classes were among them (" + rules + ")");
        assertTrue(wiring > 3, "and the wiring's, which do name it (" + wiring + ")");
        assertEquals(List.of(), problems);
    }

    @Test
    void theCheckBitesOnAMadeUpClass() {
        final byte[] stint = "Êþº¾..dev/acemagex/stint/api/Stints..".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals(1, problems("dev/acemagex/trellis/core/world/Anything", stint).size());
        assertEquals(1, problems("dev/acemagex/trellis/Trellis", stint).size(), "the entry class too");
        assertEquals(1, problems("dev/acemagex/trellis/client/Anything", stint).size());
        assertEquals(0, problems(WIRING + "client/Anything", stint).size());
        final byte[] helve = "..dev/acemagex/helve/api/Fan..".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals(1, problems("dev/acemagex/trellis/core/world/Anything", helve).size());
        assertEquals(0, problems(WIRING + "Anything", helve).size());
        final byte[] game = "..Lnet/minecraft/world/level/Level;..".getBytes(StandardCharsets.ISO_8859_1);
        assertEquals(1, problems("dev/acemagex/trellis/core/rules/GardenSession", game).size());
        assertEquals(0, problems("dev/acemagex/trellis/core/world/TrellisBlocks", game).size());
    }
}
