package dev.acemagex.stint.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.step.Reveal;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The summary's cap (8 KiB, measured in encoded bytes) and its round trip, with no game. */
class SummaryTest {

    private static String longest(final char c, final int n) {
        return String.valueOf(c).repeat(n);
    }

    private static ResourceLocation id(final int length) {
        return ResourceLocation.fromNamespaceAndPath("m", longest('a', length - 2));
    }

    private static CompoundTag bytes(final int n) {
        final CompoundTag t = new CompoundTag();
        t.putByteArray("b", new byte[n]);
        return t;
    }

    private static final Reveal.Look WHITE = new Reveal.Look(0xFFFFFFFF, Reveal.Style.OUTLINE, Reveal.Edges.ALL, true, Reveal.Width.THICK);

    /**
     * The largest summary the formats allow: an identity whose key is 256 characters (the most Stint begins on), 32
     * steps with the longest IDs and type IDs and 4 KiB of shown data each, pending (so the first drop leaves them), 8
     * numbers, 8 preview lines of 256 characters, 64 members and a choreography with 1 KiB of params.
     */
    private static Summary largest() {
        // asKey() = kind + "|" + dimension + "|b:x,y,z": fill kind and dimension so the key is 256 characters
        final String where = "b:0,0,0";
        final int room = 256 - 2 - where.length();
        final TargetIdentity identity = TargetIdentity.of(id(room / 2), ResourceKey.create(Registries.DIMENSION, id(room - room / 2)), new TargetId.AtBlock(BlockPos.ZERO));
        assertEquals(256, identity.asKey().length(), identity.asKey());
        final List<Summary.StepLine> steps = new ArrayList<>();
        for (int i = 0; i < Summary.MAX_STEPS; i++) {
            steps.add(new Summary.StepLine(longest((char) ('a' + i % 26), 31) + i % 10, id(Readers.MAX_ID), StepState.PENDING, OptionalDouble.of(1),
                    OptionalLong.of(Long.MAX_VALUE), Optional.of(bytes(Summary.MAX_SHOWN - 32))));
        }
        final Map<String, Double> numbers = new LinkedHashMap<>();
        for (int i = 0; i < Summary.MAX_NUMBERS; i++) numbers.put(longest('n', 31) + i, Double.MAX_VALUE);
        final List<Summary.PreviewLine> preview = new ArrayList<>();
        for (int i = 0; i < Summary.MAX_PREVIEW; i++) preview.add(new Summary.PreviewLine(longest('k', 256), 1));
        final List<Long> members = new ArrayList<>();
        for (int i = 0; i < Summary.MAX_MEMBERS; i++) members.add(Long.MAX_VALUE - i);
        return new Summary(identity, id(Readers.MAX_ID), Optional.of(id(Readers.MAX_ID)), false, steps, numbers, preview, members,
                Optional.of(new Summary.Playing(id(Readers.MAX_ID), Long.MAX_VALUE, Integer.MAX_VALUE, bytes(Summary.MAX_PARAMS - 16))),
                Optional.of(WHITE), true);   // 0.5.0: the reveal's look, never dropped
    }

    @Test
    void theLargestSummaryIsCutUnderItsCap() {
        final Summary big = largest();
        assertTrue(big.bytes() > Summary.MAX_BYTES, "the test's summary must start over the cap: " + big.bytes());
        final List<String> dropped = new ArrayList<>();
        final Summary fit = big.fit(dropped::add);
        assertTrue(fit.bytes() <= Summary.MAX_BYTES, "after fit: " + fit.bytes() + " bytes, dropped " + dropped);
        assertFalse(dropped.isEmpty());
        assertEquals(Summary.MAX_STEPS, fit.steps().size(), "steps are never dropped");
        assertEquals(Summary.MAX_MEMBERS, fit.members().size(), "members are never dropped");
    }

    /** 0.8.0: a resolved step's props outlast the rest of what it showed, so the spikes stand while the trace and the hammer play. */
    @Test
    void aResolvedStepsPropsAreTheLastOfItToGo() {
        final Summary big = largest();
        final CompoundTag spikes = bytes(3000);
        final net.minecraft.nbt.ListTag props = new net.minecraft.nbt.ListTag();
        props.add(bytes(200));
        spikes.put(dev.acemagex.stint.api.StintProp.SHOWN_KEY, props);
        final List<Summary.StepLine> steps = List.of(
                new Summary.StepLine("memory", big.file(), StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.of(bytes(3000))),
                new Summary.StepLine("spikes", big.file(), StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.of(spikes)),
                new Summary.StepLine("trace", big.file(), StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), Optional.of(bytes(3000))));
        final Summary s = new Summary(big.identity(), big.file(), big.sequence(), false, steps, Map.of(), List.of(), big.members(), Optional.empty());
        assertTrue(s.bytes() > Summary.MAX_BYTES, "starts over the cap: " + s.bytes());
        final Summary fit = s.fit(d -> { });
        assertTrue(fit.bytes() <= Summary.MAX_BYTES);
        assertTrue(fit.steps().get(0).shown().isEmpty());
        assertEquals(props, fit.steps().get(1).shown().orElseThrow().get(dev.acemagex.stint.api.StintProp.SHOWN_KEY));
        assertFalse(fit.steps().get(1).shown().orElseThrow().contains("b"));
        assertTrue(fit.steps().get(2).shown().orElseThrow().contains("b"), "the open step's data stays whole");
    }

    @Test
    void whatIsNeverDroppedFitsWithRoomToSpare() {
        final Summary big = largest();
        final Summary bare = new Summary(big.identity(), big.file(), big.sequence(), false, big.steps().stream().map(Summary.StepLine::withoutShown).toList(),
                big.numbers(), big.preview().subList(0, Summary.KEPT_PREVIEW), big.members(), Optional.empty(), big.reveal(), big.replayed());
        assertTrue(bare.bytes() <= Summary.MAX_BYTES - 1024, "the undroppable core: " + bare.bytes() + " bytes");
    }

    @Test
    void aSmallSummaryIsUntouchedAndRoundTrips() {
        final TargetIdentity identity = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse("minecraft:overworld")), new TargetId.AtBlock(new BlockPos(1, 2, 3)));
        final Summary s = new Summary(identity, ResourceLocation.parse("mypack:vein"), Optional.of(ResourceLocation.parse("mypack:seq")), false,
                List.of(new Summary.StepLine("mark", ResourceLocation.parse("stint:mark"), StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.empty())),
                Map.of("richness", 42.0), List.of(new Summary.PreviewLine("stint.number.richness", 42)), List.of(new BlockPos(1, 2, 3).asLong()), Optional.empty());
        final List<String> dropped = new ArrayList<>();
        assertEquals(s, s.fit(dropped::add));
        assertTrue(dropped.isEmpty());
        final ByteBuf b = Unpooled.buffer();
        Summary.STREAM_CODEC.encode(b, s);
        assertEquals(s, Summary.STREAM_CODEC.decode(b));
        assertEquals(0, b.readableBytes());
    }

    @Test
    void theRevealLookRoundTripsAndIsKeptByFit() {
        // 0.5.0 (B-171): how the target file shows a vein reaches every client, and fit never drops it; 0.8.0: the whole look
        final Summary big = largest();
        assertEquals(Optional.of(WHITE), big.fit(d -> { }).reveal());
        final TargetIdentity identity = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse("minecraft:overworld")), new TargetId.AtBlock(BlockPos.ZERO));
        for (final Optional<Reveal.Look> reveal : List.of(Optional.of(Reveal.Look.tint(0x3840D8C8)), Optional.of(Reveal.Look.tint(-1)), Optional.of(WHITE),
                Optional.of(new Reveal.Look(1, Reveal.Style.OUTLINE, Reveal.Edges.FACING, false, Reveal.Width.MEDIUM)), Optional.<Reveal.Look>empty())) {
            final Summary s = new Summary(identity, ResourceLocation.parse("mypack:vein"), Optional.empty(), false, List.of(), Map.of(), List.of(),
                    List.of(BlockPos.ZERO.asLong()), Optional.empty(), reveal, true);
            final ByteBuf b = Unpooled.buffer();
            Summary.STREAM_CODEC.encode(b, s);
            final Summary back = Summary.STREAM_CODEC.decode(b);
            assertEquals(reveal, back.reveal());
            assertTrue(back.replayed(), "told that a recording is played");
        }
        // a summary of 0.4.0's format is refused rather than misread
        assertEquals(4, Summary.FORMAT);
        final ByteBuf old = Unpooled.buffer();
        new net.minecraft.network.FriendlyByteBuf(old).writeVarInt(1);
        try {
            Summary.STREAM_CODEC.decode(old);
            throw new AssertionError("a format-1 summary was read");
        } catch (final IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("format 1"));
        }
    }

    @Test
    void tooManyNumbersAreRefusedOnBothSides() {
        final TargetIdentity identity = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse("minecraft:overworld")), new TargetId.AtBlock(BlockPos.ZERO));
        final Map<String, Double> nine = new LinkedHashMap<>();
        for (int i = 0; i < Summary.MAX_NUMBERS + 1; i++) nine.put("n" + i, 1.0);
        try {
            new Summary(identity, ResourceLocation.parse("mypack:vein"), Optional.empty(), true, List.of(), nine, List.of(), List.of(BlockPos.ZERO.asLong()), Optional.empty());
            throw new AssertionError("nine numbers were accepted");
        } catch (final IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("numbers"));
        }
    }
}
