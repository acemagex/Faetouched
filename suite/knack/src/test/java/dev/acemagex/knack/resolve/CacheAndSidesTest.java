package dev.acemagex.knack.resolve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.DefinitionsValue;
import dev.acemagex.knack.data.KnackReader;
import dev.acemagex.knack.data.KnackSet;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The resolution cache (keys stood in for stacks), each call reading its own side's set, and the channel's size and format. */
class CacheAndSidesTest {

    private static final Resolution R1 = new Resolution(java.util.Optional.empty(), List.of(), List.of());
    private static final Resolution R2 = new Resolution(java.util.Optional.empty(), List.of(), List.of());

    @Test
    void theCacheAnswersOnlyForTheSameKeyAndGenerations() {
        final ResolutionCache<String> c = new ResolutionCache<>(2, String::equals);
        c.put(7, "pick", 1, 1, R1);
        assertTrue(c.get(7, "pick", 1, 1).isPresent(), "the same stack is answered without asking again");
        assertTrue(c.get(7, "pick+patch", 1, 1).isEmpty(), "another component patch with the same hash is asked again");
        assertTrue(c.get(7, "pick", 2, 1).isEmpty(), "a new set's generation is asked again");
        assertTrue(c.get(7, "pick", 1, 2).isEmpty(), "new Heddle rule types are asked again");
        c.put(8, "a", 1, 1, R2);
        c.put(9, "b", 1, 1, R2);
        assertTrue(c.get(7, "pick", 1, 1).isEmpty(), "the least recently used goes first past the size");
    }

    @Test
    void newTagsEmptyTheCache() {
        final ResolutionCache<String> c = new ResolutionCache<>(2, String::equals);
        c.put(7, "pick", 1, 1, R1);
        c.clear();
        assertTrue(c.get(7, "pick", 1, 1).isEmpty(), "an answer by the old tags is asked again");
    }

    @Test
    void eachCallReadsItsOwnSidesSet() {
        final ResourceLocation id = ResourceLocation.parse("mypack:surge");
        final KnackDefinition<?> d = KnackReader.read(id, TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\" }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
        final Definitions defs = new Definitions();
        defs.set(LogicalSide.SERVER, new KnackSet(Map.of(id, d), List.of(), Map.of(), List.of()));
        final KnacksImpl knacks = new KnacksImpl(defs, () -> null, () -> 0);
        assertTrue(knacks.knack(LogicalSide.SERVER, id).isPresent());
        assertTrue(knacks.knack(LogicalSide.CLIENT, id).isEmpty(), "the client's set is the one the server sent, not the server's");
        assertEquals(0, knacks.all(LogicalSide.CLIENT).size());
        assertTrue(knacks.knack(LogicalSide.SERVER, id, d.behaviour()).isPresent());
        assertTrue(knacks.knack(LogicalSide.SERVER, id, TestEnv.BEHAVIOURS.get(ResourceLocation.parse("knack:test_mode")).orElseThrow()).isEmpty(), "typed by identity");
    }

    @Test
    void theChannelsExactSizeAndItsFormat() {
        final DefinitionsValue small = new DefinitionsValue(1, Map.of(ResourceLocation.parse("mypack:surge"), "{}"), Map.of());
        // varint format (1) + count (1) + id (1 + 12) + json (1 + 2) + count (1)
        assertEquals(19, small.bytes());
        final DefinitionsValue big = new DefinitionsValue(1, Map.of(ResourceLocation.parse("mypack:big"), "x".repeat(49 * 1024)), Map.of());
        assertTrue(big.bytes() > 48 * 1024);
        assertTrue(DefinitionsValue.sizeWarning(big.bytes()).startsWith("knack definitions are 50 KiB"));
        assertNull(DefinitionsValue.sizeWarning(small.bytes()));
        assertTrue(small.readable());
        assertTrue(!new DefinitionsValue(2, Map.of(), Map.of()).readable(), "a newer channel format is held as none");
    }
}
