package dev.acemagex.stint.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.stint.api.Traced;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What is written for a tracing table: piece files, a side's lines, and the lines half traced that a piece keeps. */
class TableDataTest {

    private static final ResourceLocation STAFF = ResourceLocation.parse("mypack:staff");
    private static final String AROUND = ", \"around\": { \"width\": 0.125, \"height\": 1 }";

    private static PieceFile piece(final String rest) {
        return PieceFile.read(JsonParser.parseString("{ \"format\": 1, " + rest + " }"), STAFF::equals);
    }

    private static void refused(final String rest, final String why) {
        final String said = assertThrows(IllegalArgumentException.class, () -> piece(rest), rest).getMessage();
        assertTrue(said.contains(why), said);
    }

    @Test
    void aPieceHasAPatternsShapeOrABoxs() {
        final PieceFile box = piece("\"items\": \"mypack:staff\", \"box\": [2, 32, 2]" + AROUND);
        assertTrue(box.takes(STAFF, t -> false));
        assertFalse(box.takes(ResourceLocation.parse("mypack:other"), t -> false));
        final PieceShape s = box.shape(id -> Optional.empty()).orElseThrow();
        assertEquals(1, s.reach(Resting.laid(net.minecraft.core.Direction.SOUTH), net.minecraft.core.Direction.EAST), "two blocks long");
        assertEquals(s, PieceShape.CODEC.parse(JsonOps.INSTANCE, PieceShape.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow(), "as a client is sent it");
        final PieceFile pattern = piece("\"items\": [\"#mypack:staves\"], \"pattern\": \"mypack:stave\"" + AROUND);
        assertTrue(pattern.takes(STAFF, t -> t.location().equals(ResourceLocation.parse("mypack:staves"))));
        assertTrue(pattern.shape(id -> Optional.empty()).isEmpty(), "while its pattern is not there");
    }

    @Test
    void aPieceFileThatIsWrongSaysWhere() {
        refused("\"items\": \"mypack:stick\", \"box\": [2, 32, 2]" + AROUND, "there is no item mypack:stick");
        refused("\"items\": [], \"box\": [2, 32, 2]" + AROUND, "\"items\"");
        refused("\"items\": \"mypack:staff\"" + AROUND, "one of them");
        refused("\"items\": \"mypack:staff\", \"box\": [2, 33, 2]" + AROUND, "\"box\"");
        refused("\"items\": \"mypack:staff\", \"box\": [2, 32, 2]", "\"around\" is required");
        refused("\"items\": \"mypack:staff\", \"box\": [2, 32, 2], \"around\": { \"width\": 0.01, \"height\": 1 }", "\"around\" measures");
        refused("\"items\": \"mypack:staff\", \"box\": [2, 9, 2], \"ends\": { \"width\": 0.125, \"height\": 0.125 }" + AROUND, "at most 8 cells");
        refused("\"items\": \"mypack:staff\", \"box\": [2, 32, 2], \"colour\": 3" + AROUND, "no key \"colour\"");
    }

    @Test
    void aSidesLinesAreRead() {
        final SideSource s = new SideSource();
        assertEquals(new SideSource.Lines(List.of(List.of(-0.05, 0.0, 0.05, 0.25))),
                s.settings(JsonParser.parseString("{ \"lines\": [[[-0.05, 0], [0.05, 0.25]]] }").getAsJsonObject()).getOrThrow());
        for (final String bad : List.of("{}", "{ \"lines\": [] }", "{ \"lines\": [[[0, 0]]] }", "{ \"lines\": [[[0, 0], [0, 1.5]]] }", "{ \"lines\": [[[0, 0], [0, 1, 0]]] }",
                "{ \"lines\": [[[0, 0], [0, 1]]], \"face\": \"up\" }")) {
            assertTrue(s.settings(JsonParser.parseString(bad).getAsJsonObject()).error().isPresent(), bad);
        }
    }

    @Test
    void aHalfTracedLineStaysWithItsSideAndItsWork() {
        final ResourceLocation one = ResourceLocation.parse("mypack:glyph");
        final ResourceLocation two = ResourceLocation.parse("mypack:rune");
        final Traced half = new Traced(List.of(new Traced.Stretch(0, 0, 0.1)), 9, 8);
        final Traced more = new Traced(List.of(new Traced.Stretch(0, 0, 0.2)), 20, 18);
        final HalfTraced h = HalfTraced.NONE.with(1, one, "a", half).with(2, one, "a", half).with(1, two, "a", half).with(1, one, "b", half).with(1, one, "a", more);
        assertEquals(Optional.of(more), h.of(1, one, "a"));
        assertEquals(Optional.of(half), h.of(1, one, "b"), "another step's line");
        assertEquals(Optional.of(half), h.of(2, one, "a"));
        assertEquals(Optional.of(half), h.of(1, two, "a"));
        assertEquals(Optional.empty(), h.of(3, one, "a"));
        final HalfTraced read = HalfTraced.CODEC.parse(JsonOps.INSTANCE, HalfTraced.CODEC.encodeStart(JsonOps.INSTANCE, h).getOrThrow()).getOrThrow();
        assertEquals(h, read);
        assertEquals(3, h.with(1, one, "a", Traced.NONE).lines().size());
        assertEquals(2, h.without(1, one).lines().size(), "a side that is done is gone, every step of it");
    }
}
