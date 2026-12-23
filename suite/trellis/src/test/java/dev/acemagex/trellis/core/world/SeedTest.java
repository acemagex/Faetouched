package dev.acemagex.trellis.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Kinds.Grade;
import dev.acemagex.trellis.core.world.SeedBook.Entry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** What a player is told of a seed: the book clients are sent, the lines made of it, and what a species is called. */
class SeedTest {

    private static final Species PLAIN = new Species("mypack:dewcap", 1, 2, 4, 50, 20, 1.5, 40, 3, 45, "dewcap", "");
    private static final Species LEAVES = new Species("mypack:moonbell", 2, 5, 6, 50.25, 30, 2, 60, 8, 45, "moonbell", "mypack:moon_petal");

    private static TranslatableContents words(final Component c) {
        return (TranslatableContents) c.getContents();
    }

    private static List<String> keys(final List<Component> lines) {
        return lines.stream().map(l -> words(l).getKey()).toList();
    }

    private static List<Component> lines(final Species s, final boolean crossbreed, final boolean locked) {
        return SeedLines.lines(Optional.of(new Entry(s, crossbreed)), locked, Component::literal);
    }

    @Test
    void theBookGoesOverTheWireWhole() {
        final SeedBook book = SeedBook.of(TestData.data());
        final ByteBuf b = Unpooled.buffer();
        SeedBook.STREAM_CODEC.encode(b, book);
        assertTrue(b.readableBytes() < 64 * 1024, "Heddle asks for less than 64 KiB: " + b.readableBytes());
        assertEquals(book, SeedBook.STREAM_CODEC.decode(b));
        assertEquals(0, b.readableBytes(), "nothing left over");
        assertEquals(17, book.entries().size());
        assertEquals(TestData.data().weeds().keySet(), book.weeds().keySet());
        assertEquals(TestData.data().pests().keySet(), book.pests().keySet());
        assertTrue(book.weeds().values().stream().noneMatch(String::isEmpty), "a weed's model is its name in the files");

        final SeedBook two = new SeedBook(java.util.Map.of(PLAIN.id(), new Entry(PLAIN, false), LEAVES.id(), new Entry(LEAVES, true)), java.util.Map.of("mypack:bramble", "thorny"), java.util.Map.of("mypack:slug", new SeedBook.Pest("slug", Grade.HARD)));
        SeedBook.STREAM_CODEC.encode(b, two);
        assertEquals(two, SeedBook.STREAM_CODEC.decode(b), "every number, the produce and the crossbreed's mark");
    }

    @Test
    void theBookKnowsACrossbreedAndNotWhoseChildItIs() {
        final SeedBook book = SeedBook.of(TestData.data());
        assertTrue(book.get(TestData.id("moonbell")).orElseThrow().crossbreed());
        assertFalse(book.get(TestData.id("dewcap")).orElseThrow().crossbreed());
        assertTrue(book.get("mypack:nettle").isEmpty());
        assertEquals(List.of("species", "crossbreed"), Arrays.stream(Entry.class.getRecordComponents()).map(c -> c.getName()).toList(),
                "a new part of the book must not give a pair away");
    }

    @Test
    void aSeedSaysWhatItsSpeciesIs() {
        final List<Component> plain = lines(PLAIN, false, false);
        assertEquals(List.of("trellis.seed.tier", "trellis.seed.growth", "trellis.seed.water", "trellis.seed.worth"), keys(plain));
        assertEquals(List.of(1), List.of(words(plain.get(0)).getArgs()));
        assertEquals(List.of("60", "40"), List.of(words(plain.get(1)).getArgs()), "three steps of 20 s to fully grown");
        assertEquals(List.of("50", "45"), List.of(words(plain.get(2)).getArgs()));
        assertEquals(List.of(3, "1.5", 2, 4), List.of(words(plain.get(3)).getArgs()));
    }

    @Test
    void aSeedSaysWhatItLeavesAndWhetherItMayBeBrought() {
        final List<Component> free = lines(LEAVES, true, false);
        assertEquals("trellis.seed.tier_crossbreed", words(free.get(0)).getKey());
        assertEquals("trellis.seed.produce", words(free.get(4)).getKey());
        assertEquals("mypack:moon_petal", ((Component) words(free.get(4)).getArgs()[0]).getString());
        assertEquals(5, free.size());
        assertEquals("trellis.seed.locked", keys(lines(LEAVES, true, true)).get(5));
        assertEquals(List.of("trellis.seed.unknown"), keys(SeedLines.lines(Optional.empty(), false, Component::literal)));
    }

    @Test
    void onlyACrossbreedNotYetWonIsLocked() {
        final Optional<Entry> crossbreed = Optional.of(new Entry(LEAVES, true));
        assertTrue(SeedLines.locked(crossbreed, Optional.of(Set.of("mypack:dewcap"))));
        assertFalse(SeedLines.locked(crossbreed, Optional.of(Set.of(LEAVES.id()))));
        assertFalse(SeedLines.locked(crossbreed, Optional.empty()), "nobody is looking");
        assertFalse(SeedLines.locked(Optional.of(new Entry(PLAIN, false)), Optional.of(Set.of())));
        assertFalse(SeedLines.locked(Optional.empty(), Optional.of(Set.of())));
    }

    @Test
    void numbersAreShort() {
        assertEquals("50", SeedLines.number(50.0));
        assertEquals("100", SeedLines.number(100));
        assertEquals("50.25", SeedLines.number(50.25));
        assertEquals("0.33", SeedLines.number(1 / 3.0));
        assertEquals("0", SeedLines.number(0));
    }

    @Test
    void aSpeciesIsCalledByItsLanguageLineOrItsPath() {
        assertEquals("trellis.species.mypack.herbs.dew_cap", words(Names.species("mypack:herbs/dew_cap")).getKey());
        assertEquals("Dew Cap", words(Names.species("mypack:herbs/dew_cap")).getFallback());
        assertEquals("Moonbell", Names.spelled("mypack:moonbell"));
        assertEquals("Moonbell", Names.spelled("moonbell"), "an ID with no namespace, as a command may give");
        assertEquals("mypack:_", Names.spelled("mypack:_"), "nothing to spell");
    }
}
