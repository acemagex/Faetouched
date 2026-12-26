package dev.acemagex.haftandhelm.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** How what got worse in one tick is put in one line. A garment's name goes in by a translation, which only a game has loaded. */
class ToldTest {

    private static Told.Of of(final String... parts) {
        final Map<String, Component> out = new LinkedHashMap<>();
        for (final String part : parts) out.put(part, Component.literal(part));
        return new Told.Of(null, out);
    }

    private static String line(final Told.Of... all) {
        return Told.line(List.of(all)).getString();
    }

    @Test
    void allPartsOfAToolAreInOneLine() {
        assertEquals("Edge: dull", line(of("Edge: dull")));
        assertEquals("Edge: dull, Haft: split", line(of("Edge: dull", "Haft: split")));
        assertEquals("Edge: dull; Haft: split", line(of("Edge: dull"), of("Haft: split")), "of two tools");
    }

    @Test
    void ofMoreThanFourTheFirstAreTold() {
        assertEquals("a, b, c, d", line(of("a", "b", "c", "d")));
        assertEquals("a, b, c, d, ...", line(of("a", "b", "c", "d", "e")));
        assertEquals("a, b, c; d, ...", line(of("a", "b", "c"), of("d", "e")));
        assertEquals("a, b, c, d, ...", line(of("a", "b", "c", "d"), of("e")));
    }
}
