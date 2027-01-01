package dev.acemagex.qualia.quale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The sync value's round trip, and the client's set following the channel's value, emptied included. */
class DefinitionsTest {

    private static final Quale CUT = TestQualia.quale("mypack:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"colour\":\"red\"}");
    private static final Quale PURITY = TestQualia.quale("mypack:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"#E0C060\","
            + "\"bands\":[{\"to\":19,\"band\":\"bad\"}]}");

    @Test
    void theOrderIsThatOfTheIdsAsText() {
        // a namespace that begins with another one is told apart by the colon, which stands between digits and letters
        final List<ResourceLocation> ids = Stream.of("a:b", "a:c", "a:b/c", "a:b_c", "ab:a", "a1:a", "a-b:a", "a.b:a", "a_b:a", "b:a", "b:b", "minecraft:x", "mine:x")
                .map(ResourceLocation::parse).toList();
        for (final ResourceLocation a : ids) {
            for (final ResourceLocation b : ids) {
                assertEquals(Integer.signum(a.toString().compareTo(b.toString())), Integer.signum(QualeSet.ORDER.compare(a, b)), a + " against " + b);
            }
        }
    }

    @Test
    void theSyncValueRoundTripsAndReadsBack() {
        final DefinitionsValue value = Definitions.toValue(new QualeSet(List.of(CUT, PURITY)));
        final ByteBuf buf = Unpooled.buffer();
        DefinitionsValue.STREAM_CODEC.encode(buf, value);
        final DefinitionsValue back = DefinitionsValue.STREAM_CODEC.decode(buf);
        assertEquals(value, back);
        final QualeSet read = new Definitions(TestQualia.reader(), Optional::empty).fromValue(back);
        assertEquals(2, read.size());
        assertEquals(PURITY.bands(), read.get(PURITY.id()).orElseThrow().bands());
        assertEquals(3, read.get(CUT.id()).orElseThrow().shape().max());
    }

    @Test
    void theClientFollowsTheChannelAndEmptiesWithIt() {
        final AtomicReference<Optional<DefinitionsValue>> channel = new AtomicReference<>(Optional.empty());
        final Definitions d = new Definitions(TestQualia.reader(), channel::get);
        assertEquals(0, d.client().size(), "before the first sync: none");

        final DefinitionsValue first = Definitions.toValue(new QualeSet(List.of(CUT)));
        channel.set(Optional.of(first));
        final QualeSet one = d.client();
        assertEquals(1, one.size());
        assertSame(one, d.client(), "the same value object: the same set, not read again");

        channel.set(Optional.of(Definitions.toValue(new QualeSet(List.of(CUT, PURITY)))));
        assertEquals(2, d.client().size(), "a new value: read again");

        channel.set(Optional.empty());
        assertEquals(0, d.client().size(), "after leaving a world (Heddle clears the value): none, never the last world's");
        assertTrue(d.side(true).get(CUT.id()).isEmpty());
    }

    /** Leaving a world drops the client's set and the channel value it was read from (B-114, S5), whatever order the listeners run in. */
    @Test
    void leavingAWorldDropsTheClientsSet() {
        final AtomicReference<Optional<DefinitionsValue>> channel = new AtomicReference<>(Optional.of(Definitions.toValue(new QualeSet(List.of(CUT)))));
        final Definitions d = new Definitions(TestQualia.reader(), channel::get);
        assertEquals(1, d.client().size());
        d.clearClient();
        assertTrue(!d.holdsClient(), "nothing of the last world is held");
        channel.set(Optional.empty());
        assertEquals(0, d.client().size());
    }

    @Test
    void theServerSideIsWhatTheLoaderSet() {
        final Definitions d = new Definitions(TestQualia.reader(), Optional::empty);
        final int before = d.serverGeneration();
        d.setServer(new QualeSet(List.of(CUT)), Map.of(QualeReader.fileOf(PURITY.id()), "refused for a test"));
        assertEquals(before + 1, d.serverGeneration());
        assertEquals(1, d.side(false).size());
        assertEquals(1, d.refused().size());
        assertEquals(0, d.side(true).size(), "the client side does not see the server's set");
    }

    @Test
    void aDefinitionTheClientCannotReadIsLeftOut() {
        final DefinitionsValue value = new DefinitionsValue(List.of(
                new DefinitionsValue.Entry(CUT.id(), "{\"format\":1,\"shape\":\"fraction\",\"carriers\":[\"item\"],\"colour\":\"red\"}"),
                new DefinitionsValue.Entry(PURITY.id(), new com.google.gson.Gson().toJson(PURITY.source()))));
        assertEquals(1, new Definitions(TestQualia.reader(), Optional::empty).fromValue(value).size());
    }
}
