package dev.acemagex.stint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Stint 0.7.1 (B-189): every scene id Stint's code shows with {@code scenes().put} is registered in StintClient's
 * {@code RegisterHeddleClientEvent} listener. Heddle refuses a put of an unregistered id, and 0.7.0 crashed the client
 * the moment a workpiece loaded, because {@code CarveClient.VIEW} was put but never registered. No headless run
 * registers client scenes, so this reads the sources: each id is named by its constant, a bare name meaning the
 * constant of the class it is written in, and a package prefix dropped.
 */
class SceneRegistrationTest {

    // set by build.gradle: tests run in build/test-run, so a relative path would miss the sources
    private static final Path MAIN = Path.of(System.getProperty("stint.sources", "src/main/java"));
    private static final Path STINT_CLIENT = MAIN.resolve(Path.of("dev", "acemagex", "stint", "client", "StintClient.java"));
    private static final Pattern PUT = Pattern.compile("scenes\\(\\)\\.put\\(\\s*([^,]+?)\\s*,");
    private static final Pattern REGISTER = Pattern.compile("\\be\\.scene\\(\\s*([^,]+?)\\s*,");
    private static final Pattern CONSTANT = Pattern.compile("(?:[a-z_][a-z0-9_]*\\.)*(?:([A-Z][A-Za-z0-9_]*)\\.)?([A-Z][A-Z0-9_]*)");

    @Test
    void everySceneStintPutsIsRegistered() {
        final Set<String> put = new TreeSet<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                put.addAll(ids(PUT, read(f), owner(f)));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        final Set<String> registered = ids(REGISTER, read(STINT_CLIENT), "StintClient");
        // control: the scan sees the scenes 0.7.1 shows, so an empty or partial read cannot pass
        assertTrue(put.containsAll(List.of("CarveClient.SCENE", "CarveClient.VIEW", "TraceClient.SCENE", "PropScene.ID")), "puts found: " + put);
        final Set<String> missing = new TreeSet<>(put);
        missing.removeAll(registered);
        assertEquals(Set.of(), missing, "shown but never registered in StintClient (Heddle throws on the put)");
    }

    @Test
    void theCheckCatchesTheZeroSevenZeroGap() {
        // control: StintClient's text without the VIEW registration, as 0.7.0 had it, leaves VIEW out
        final String withoutView = String.join("\n", read(STINT_CLIENT).lines().filter(l -> !l.contains("e.scene(CarveClient.VIEW")).toList());
        final Set<String> before = ids(REGISTER, withoutView, "StintClient");
        assertTrue(!before.contains("CarveClient.VIEW") && before.contains("CarveClient.SCENE"), "registered without VIEW: " + before);
    }

    private static Set<String> ids(final Pattern p, final String text, final String owner) {
        final Set<String> out = new TreeSet<>();
        final List<String> odd = new ArrayList<>();
        final Matcher m = p.matcher(text);
        while (m.find()) {
            final Matcher c = CONSTANT.matcher(m.group(1));
            if (!c.matches()) {
                odd.add(m.group(1));
                continue;
            }
            out.add((c.group(1) != null ? c.group(1) : owner) + "." + c.group(2));
        }
        // a scene id held in a variable could not be checked here: keep every put and registration a named constant
        assertEquals(List.of(), odd, "scene ids not written as a constant in " + owner);
        return out;
    }

    private static String owner(final Path f) {
        final String name = f.getFileName().toString();
        return name.substring(0, name.length() - ".java".length());
    }

    private static String read(final Path f) {
        try {
            return Files.readString(f);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
