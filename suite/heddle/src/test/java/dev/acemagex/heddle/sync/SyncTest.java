package dev.acemagex.heddle.sync;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.SyncChannel;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Heddle's sync without a server or a client (B-114, S2): what sync.md and SyncChannel's Javadoc promise of the
 * service, the payload and a channel, each held by a test the Fable reviewer's network mutants would fail.
 */
class SyncTest {

    static final ResourceLocation NUMBERS = ResourceLocation.fromNamespaceAndPath("pack", "numbers");
    static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("pack", "other");

    static SyncService service() {
        final SyncService s = new SyncService();
        s.register(NUMBERS, ByteBufCodecs.VAR_INT, server -> 5);
        s.register(OTHER, ByteBufCodecs.STRING_UTF8, server -> "x");
        s.fix();
        return s;
    }

    @SuppressWarnings("unchecked")
    static Channel<Integer> numbers(final SyncService s) {
        return (Channel<Integer>) s.channel(NUMBERS);
    }

    @Test
    void aWholeValueIsReceivedAndTold() {
        final SyncService s = service();
        final List<Integer> told = new ArrayList<>();
        numbers(s).onClientUpdate(told::add);
        s.receive(NUMBERS, numbers(s).encodeValue(300, null), null);
        assertEquals(300, numbers(s).clientValue().orElseThrow());
        assertEquals(List.of(300), told);
    }

    @Test
    void aTrailingByteIsRefusedAndTheOldValueKept() {
        final SyncService s = service();
        s.receive(NUMBERS, numbers(s).encodeValue(7, null), null);
        final byte[] good = numbers(s).encodeValue(300, null);
        final byte[] longer = java.util.Arrays.copyOf(good, good.length + 1);
        assertThrows(IllegalStateException.class, () -> numbers(s).decode(longer, null), "the bytes must read as one whole value");
        s.receive(NUMBERS, longer, null);
        assertEquals(7, numbers(s).clientValue().orElseThrow(), "a value that does not read keeps the old one");
    }

    @Test
    void anUnknownChannelIsSkippedHarmlessly() {
        final SyncService s = service();
        assertDoesNotThrow(() -> s.receive(ResourceLocation.fromNamespaceAndPath("pack", "absent"), new byte[] {1, 2, 3}, null));
        assertDoesNotThrow(() -> s.receive(ResourceLocation.fromNamespaceAndPath("pack", "absent"), new byte[] {1, 2, 3}, null), "and again");
    }

    @Test
    void aValueOverTheLimitIsNotSent() {
        assertNull(SyncService.payloadOf(NUMBERS, new byte[SyncPayload.MAX_VALUE_BYTES + 1]), "refused at 1,000,001 bytes");
        assertNotNull(SyncService.payloadOf(NUMBERS, new byte[SyncPayload.MAX_VALUE_BYTES]), "sent at 1,000,000");
        // and the receiving side refuses a body over the limit
        final ByteBuf buf = Unpooled.buffer();
        ResourceLocation.STREAM_CODEC.encode(buf, NUMBERS);
        net.minecraft.network.FriendlyByteBuf.writeByteArray(buf, new byte[SyncPayload.MAX_VALUE_BYTES + 1]);
        assertThrows(RuntimeException.class, () -> SyncPayload.STREAM_CODEC.decode(buf));
    }

    @Test
    void leavingAServerForgetsEveryValue() {
        final SyncService s = service();
        s.receive(NUMBERS, numbers(s).encodeValue(9, null), null);
        s.receive(OTHER, new byte[] {1, 'y'}, null);
        for (final SyncChannel<?> c : s.sendOrder()) {
            if (c.id().equals(SyncService.MANIFEST)) continue;
            assertTrue(c.clientValue().isPresent(), c.id() + " received");
        }
        s.clearClient();
        for (final SyncChannel<?> c : s.sendOrder()) assertTrue(c.clientValue().isEmpty(), c.id() + " forgotten");
    }

    /**
     * Proves leaving a server empties every channel before telling any {@code onClientCleared} subscriber, tells each
     * once, keeps going when one throws, and refuses a null listener (B-114, H5).
     */
    @Test
    void leavingAServerTellsTheSubscribers() {
        final SyncService s = service();
        final SyncChannel<Integer> a = numbers(s);
        final SyncChannel<?> b = s.channel(OTHER);
        assertThrows(NullPointerException.class, () -> a.onClientCleared(null), "a null listener is refused");

        s.receive(NUMBERS, numbers(s).encodeValue(9, null), null);
        s.receive(OTHER, new byte[] {1, 'y'}, null);
        assertTrue(a.clientValue().isPresent() && b.clientValue().isPresent());

        final List<String> seen = new ArrayList<>();
        a.onClientCleared(() -> {
            assertTrue(a.clientValue().isEmpty(), "channel A is already empty");
            assertTrue(b.clientValue().isEmpty(), "channel B is already empty when channel A's listener runs");
            seen.add("a1");
        });
        a.onClientCleared(() -> {
            seen.add("a-throws");
            throw new IllegalStateException("broken cleared listener");
        });
        a.onClientCleared(() -> seen.add("a2"));
        b.onClientCleared(() -> {
            assertTrue(a.clientValue().isEmpty(), "channel A is already empty when channel B's listener runs");
            assertTrue(b.clientValue().isEmpty(), "channel B is already empty");
            seen.add("b1");
        });

        assertDoesNotThrow(s::clearClient);
        assertEquals(List.of("a1", "a-throws", "a2", "b1"), seen, "each subscriber is told once, and a throw stops none");
    }

    @Test
    void theManifestGoesLastInARound() {
        final List<ResourceLocation> order = service().sendOrder().stream().map(SyncChannel::id).toList();
        assertEquals(List.of(NUMBERS, OTHER, SyncService.MANIFEST), order);
    }

    /** The payload's wire form as fixed bytes: the channel ID as a string, then the value's length and its bytes. */
    @Test
    void thePayloadIsPinned() {
        final ByteBuf buf = Unpooled.buffer();
        SyncPayload.STREAM_CODEC.encode(buf, new SyncPayload(ResourceLocation.fromNamespaceAndPath("a", "b"), new byte[] {5, 6}));
        final byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        assertArrayEquals(new byte[] {3, 'a', ':', 'b', 2, 5, 6}, bytes);
    }
}
