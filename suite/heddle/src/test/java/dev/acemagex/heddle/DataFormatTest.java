package dev.acemagex.heddle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.DataFormat;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The format version: one whole number, read from oldest to current, every refusal naming the file. */
class DataFormatTest {

    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("pack", "quale/purity.json");

    private static DataFormat format(final int current, final int oldest) {
        final DataFormat.Builder b = DataFormat.builder(ResourceLocation.fromNamespaceAndPath("mymod", "quale"), current).oldest(oldest);
        for (int v = 2; v <= current; v++) b.change(v, "change " + v);
        return b.build();
    }

    private static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static String error(final DataResult<Integer> r) {
        assertTrue(r.error().isPresent(), "expected a refusal, got " + r);
        return r.error().get().message();
    }

    @Test
    void readsTheCurrentFormat() {
        assertEquals(3, format(3, 3).check(json("{\"format\": 3}"), FILE).getOrThrow());
    }

    @Test
    void readsOlderFormatsDownToTheOldest() {
        final DataFormat f = format(3, 2);
        assertEquals(2, f.check(json("{\"format\": 2}"), FILE).getOrThrow());
        final String m = error(f.check(json("{\"format\": 1}"), FILE));
        assertTrue(m.contains(FILE.toString()) && m.contains("change 2") && m.contains("change 3"), m);
    }

    @Test
    void byDefaultOnlyTheCurrentFormatIsRead() {
        final String m = error(format(2, 2).check(json("{\"format\": 1}"), FILE));
        assertTrue(m.contains("only format 2") && m.contains("change 2"), m);
    }

    @Test
    void refusesMissingNotWholeAndNewer() {
        final DataFormat f = format(1, 1);
        assertTrue(error(f.check(json("{}"), FILE)).contains("no \"format\""));
        assertTrue(error(f.check(json("{\"format\": 1.5}"), FILE)).contains("whole number"));
        assertTrue(error(f.check(json("{\"format\": \"1\"}"), FILE)).contains("whole number"));
        assertTrue(error(f.check(json("{\"format\": 2}"), FILE)).contains("newer"));
    }

    @Test
    void wholeNumberWrittenWithAPointIsRead() {
        assertEquals(1, format(1, 1).check(json("{\"format\": 1.0}"), FILE).getOrThrow());
    }

    @Test
    void buildRefusesAMissingChangeLineOrABadOldest() {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mymod", "x");
        assertThrows(IllegalStateException.class, () -> DataFormat.builder(id, 2).build());
        assertThrows(IllegalStateException.class, () -> DataFormat.builder(id, 2).change(2, "c").oldest(3).build());
        assertThrows(IllegalStateException.class, () -> DataFormat.builder(id, 2).change(2, "c").oldest(0).build());
        assertThrows(IllegalArgumentException.class, () -> DataFormat.builder(id, 0));
        assertThrows(IllegalArgumentException.class, () -> DataFormat.builder(id, 2).change(1, "c"));
    }
}
