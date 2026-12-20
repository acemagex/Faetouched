package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.renderer.RenderStateShard;
import org.junit.jupiter.api.Test;

/**
 * 0.18.3 (B-209, the author: "It appears the recall game no longer lets me see the lighting of blocks through the
 * vein?"): what Heddle draws seen through blocks switches the depth test off itself. The game's own
 * {@code NO_DEPTH_TEST} does nothing at all when it is set up, so a type using it is tested against depth whenever what
 * was drawn before left the test on, as the face outlines' picture does since 0.18.2 right before the block outlines.
 * A render type cannot be made in a plain test (it needs the game's registries), so the compiled classes are read.
 */
class SeenThroughTest {

    /** Heddle's compiled classes naming a word (a field used is named in the class file). */
    private static List<String> naming(final String word) throws Exception {
        final Path classes = Path.of(OutlineService.class.getProtectionDomain().getCodeSource().getLocation().toURI()).resolve("dev/acemagex/heddle");
        final List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classes)) {
            for (final Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                if (read(p).contains(word)) out.add(p.getFileName().toString());
            }
        }
        return out;
    }

    private static String read(final Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.ISO_8859_1);
    }

    @Test
    void nothingOfHeddlesIsDrawnWithTheGamesEmptyDepthState() throws Exception {
        assertEquals(List.of(), naming("NO_DEPTH_TEST"), "use SeenThrough.STATE: the game's state leaves the depth test as it finds it");
        // control: the scan does read the classes that make render types, where the depth-tested kind is named
        assertTrue(naming("LEQUAL_DEPTH_TEST").contains("CueService.class"));
    }

    @Test
    void theStateTurnsTheTestOffWhenSetUpAndLeavesItOff() {
        final List<String> calls = new ArrayList<>();
        final SeenThrough s = new SeenThrough(() -> calls.add("off"));
        s.setupRenderState();
        assertEquals(List.of("off"), calls);
        s.clearRenderState();
        assertEquals(List.of("off"), calls, "off after it too, as the game's tested states leave it");
        // the game's own, set up here with no GL context: it returns, so it made no GL call
        RenderStateShard.NO_DEPTH_TEST.setupRenderState();
    }

    @Test
    void thePassLeavesTheDepthTestAsItFoundIt() {
        // the stage comes with the test off under Sodium and on without it; the passes leave it on
        for (final boolean found : new boolean[] {true, false}) {
            final boolean[] now = {found};
            SeenThrough.keeping(() -> now[0], on -> now[0] = on, () -> now[0] = !found);
            assertEquals(found, now[0]);
            assertThrows(IllegalStateException.class, () -> SeenThrough.keeping(() -> now[0], on -> now[0] = on, () -> {
                now[0] = !found;
                throw new IllegalStateException("a part failed");
            }));
            assertEquals(found, now[0], "after a failure too");
        }
    }
}
