package dev.acemagex.qualia.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.heddle.api.Merged;
import dev.acemagex.heddle.api.Merger;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Landing, reading, setting and merging values, and the stored form's codecs. */
class ValuesTest {

    private static final Quale CUT = TestQualia.quale("mypack:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"colour\":\"red\"}");
    private static final Quale PURITY = TestQualia.quale("mypack:purity", "{\"format\":1,\"shape\":\"percentage\",\"default\":10,\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}");
    private static final Quale LOW = TestQualia.quale("mypack:low", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":\"lowest\",\"colour\":\"red\"}");
    private static final QualeSet SET = new QualeSet(List.of(CUT, PURITY, LOW));
    private static final ResourceLocation GONE = TestQualia.id("mypack:gone");

    private static Map<ResourceLocation, Integer> map(final Object... kv) {
        final Map<ResourceLocation, Integer> m = new TreeMap<>(QualeSet.ORDER);
        for (int i = 0; i < kv.length; i += 2) m.put((ResourceLocation) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    @Test
    void theDefaultIsNeverStored() {
        assertNull(Values.land(map(PURITY.id(), 10), SET.lookup()), "a value at its default is dropped, and an empty set removed");
        assertNull(Values.land(map(CUT.id(), 1, PURITY.id(), 10), SET.lookup()));
        assertEquals(map(PURITY.id(), 70), Values.land(map(CUT.id(), 1, PURITY.id(), 70), SET.lookup()).map());
    }

    @Test
    void landingClampsAndKeepsUndeclaredValues() {
        assertEquals(map(CUT.id(), 3), Values.land(map(CUT.id(), 9), SET.lookup()).map(), "a value past a shape that shrank is held at its top");
        assertEquals(map(GONE, 5), Values.land(map(GONE, 5), SET.lookup()).map(), "an undeclared quale's value is kept untouched");
    }

    @Test
    void readingGivesTheDefaultWhenNoneIsStored() {
        assertEquals(10, Values.read(null, PURITY));
        assertEquals(10, Values.read(QualiaValues.of(map(CUT.id(), 2)), PURITY));
        assertEquals(2, Values.read(QualiaValues.of(map(CUT.id(), 2)), CUT));
        assertTrue(Values.isStored(QualiaValues.of(map(CUT.id(), 2)), CUT));
    }

    @Test
    void setting() {
        assertEquals(map(PURITY.id(), 70), Values.set(null, Carrier.FLUID, PURITY, 70, SET.lookup()).getOrThrow().orElseThrow().map());
        assertEquals(Optional.empty(), Values.set(QualiaValues.of(map(PURITY.id(), 70)), Carrier.ITEM, PURITY, 10, SET.lookup()).getOrThrow(),
                "setting the default leaves a plain stack");
        assertTrue(Values.set(null, Carrier.FLUID, CUT, 2, SET.lookup()).error().isPresent(), "cut does not sit on fluids");
        assertTrue(Values.set(null, Carrier.ITEM, CUT, 4, SET.lookup()).error().isPresent(), "outside the shape");
        assertNull(Values.clear(QualiaValues.of(map(PURITY.id(), 70)), PURITY.id(), SET.lookup()));
    }

    @Test
    void mergeEqualValuesAndDefaults() {
        final Values.Merge m = Values.merge(QualiaValues.of(map(CUT.id(), 2)), 3, QualiaValues.of(map(CUT.id(), 2)), 5, SET.lookup());
        assertEquals(map(CUT.id(), 2), ((Values.Merge.Joined) m).values().map());
        final Values.Merge plain = Values.merge(null, 3, QualiaValues.of(map(PURITY.id(), 10)), 5, SET.lookup());
        assertNull(((Values.Merge.Joined) plain).values(), "all at their defaults: the merged stack is plain");
    }

    @Test
    void mergeCombinesWithTheDefaultForAMissingSide() {
        final Values.Merge m = Values.merge(QualiaValues.of(map(PURITY.id(), 70)), 1000, null, 1000, SET.lookup());
        assertEquals(map(PURITY.id(), 40), ((Values.Merge.Joined) m).values().map(), "(70 + default 10) / 2");
        final Values.Merge low = Values.merge(QualiaValues.of(map(LOW.id(), 60)), 1, QualiaValues.of(map(LOW.id(), 20)), 99, SET.lookup());
        assertEquals(map(LOW.id(), 20), ((Values.Merge.Joined) low).values().map());
    }

    @Test
    void mergeRefusesWhatCannotCombine() {
        final Values.Merge noCombine = Values.merge(QualiaValues.of(map(CUT.id(), 2)), 1, QualiaValues.of(map(CUT.id(), 3)), 1, SET.lookup());
        assertEquals(new Values.Merge.Refused(CUT.id(), "no_combine"), noCombine);
        final Values.Merge undeclared = Values.merge(QualiaValues.of(map(GONE, 1)), 1, null, 1, SET.lookup());
        assertEquals(new Values.Merge.Refused(GONE, "undeclared"), undeclared);
        final Values.Merge sameUndeclared = Values.merge(QualiaValues.of(map(GONE, 1)), 1, QualiaValues.of(map(GONE, 1)), 1, SET.lookup());
        assertInstanceOf(Values.Merge.Joined.class, sameUndeclared, "equal undeclared values are kept");
    }

    @Test
    void savedFormRoundTripsWithItsFormatNumber() {
        final QualiaValues v = QualiaValues.of(map(PURITY.id(), 70, CUT.id(), 2));
        final JsonObject saved = QualiaValues.CODEC.encodeStart(JsonOps.INSTANCE, v).getOrThrow().getAsJsonObject();
        assertEquals(1, saved.get("format").getAsInt());
        assertEquals(70, saved.getAsJsonObject("values").get("mypack:purity").getAsInt());
        assertEquals(v, QualiaValues.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void aNewerFormatIsAnErrorNamingIt() {
        final JsonObject saved = TestQualia.json("{\"format\":2,\"values\":{\"mypack:purity\":70}}");
        final DataResult<QualiaValues> r = QualiaValues.CODEC.parse(JsonOps.INSTANCE, saved);
        assertTrue(r.error().orElseThrow().message().contains("newer"));
    }

    /**
     * What the game does with it: a stack's components are a map decoded by DFU's map codec, and ItemStack.parse keeps
     * a partial result. DFU's own map codec over Qualia's codec drops the entry that fails and keeps the rest.
     */
    @Test
    void dfusMapCodecKeepsTheOtherEntriesWhenQualiasFails() {
        final var codec = com.mojang.serialization.Codec.<String, QualiaValues>dispatchedMap(com.mojang.serialization.Codec.STRING, key -> QualiaValues.CODEC);
        final JsonObject both = TestQualia.json("{\"old\":{\"format\":1,\"values\":{\"mypack:purity\":70}},\"new\":{\"format\":2,\"values\":{}}}");
        final DataResult<Map<String, QualiaValues>> r = codec.parse(JsonOps.INSTANCE, both);
        assertTrue(r.error().isPresent());
        final Map<String, QualiaValues> partial = r.resultOrPartial(m -> { }).orElseThrow();
        assertEquals(java.util.Set.of("old"), partial.keySet(), "the newer one is dropped, the rest load");
    }

    @Test
    void networkFormRoundTrips() {
        final QualiaValues v = QualiaValues.of(map(PURITY.id(), 70, CUT.id(), 2, GONE, -5));
        final ByteBuf buf = Unpooled.buffer();
        QualiaValues.STREAM_CODEC.encode(buf, v);
        assertEquals(v, QualiaValues.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    /**
     * "A value equal to the quale's default is never stored" (B-114, Q3): an entry that reads as the default (a default
     * changed by a reload, or a shape shrunk onto it) counts as not stored.
     */
    @Test
    void anEntryThatReadsAsTheDefaultIsNotStored() {
        assertTrue(!Values.isStored(QualiaValues.of(map(PURITY.id(), 10)), PURITY), "an explicit entry at the default");
        assertTrue(!Values.isStored(QualiaValues.of(map(CUT.id(), 0)), CUT), "an entry the shape lands on its default (cut's lowest step, 1)");
        assertTrue(Values.isStored(QualiaValues.of(map(PURITY.id(), 70)), PURITY));
        assertTrue(Values.isStored(QualiaValues.of(map(CUT.id(), 9)), CUT), "landed on 3, still not the default");
    }

    /** A labels group keeps only its strongest after a write through the value layer (B-114, S4: the analyst's mutant M1). */
    @Test
    void settingBothLabelsOfAGroupKeepsOne() {
        final Quale marks = TestQualia.quale("mypack:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\",\"weak\",\"strong\"],"
                + "\"groups\":[[\"weak\",\"strong\"]]},\"carriers\":[\"item\"],\"combine\":\"union\",\"colour\":\"red\"}");
        final QualeSet set = new QualeSet(List.of(marks));
        final int both = 4 | 8;
        final int stored = Values.set(null, Carrier.ITEM, marks, both, set.lookup()).getOrThrow().orElseThrow().get(marks.id());
        assertEquals(marks.shape().land(both), stored);
        assertTrue(stored != both, "both labels of a group were stored");
        final Values.Merge m = Values.merge(QualiaValues.of(map(marks.id(), both)), 1, null, 1, set.lookup());
        final Integer merged = ((Values.Merge.Joined) m).values() == null ? null : ((Values.Merge.Joined) m).values().get(marks.id());
        assertTrue(merged == null || (merged & both) != both, "a merge landed the group too");
    }

    /** A merge reads each side landed: a raw value above a shape that shrank counts as its top (B-114, S4: mutant M2). */
    @Test
    void aMergeReadsLandedValues() {
        final Values.Merge m = Values.merge(QualiaValues.of(map(PURITY.id(), 300)), 1, QualiaValues.of(map(PURITY.id(), 0)), 1, SET.lookup());
        assertEquals(map(PURITY.id(), 50), ((Values.Merge.Joined) m).values().map(), "(100 + 0) / 2, not (300 + 0) / 2 held at 100");
    }

    /**
     * The network form as fixed bytes (B-114, S2): the count, each ID as a length and its text, each value as a VarInt.
     * If this changes, raise {@code FormatPayload.NETWORK_FORMAT} and update both pins.
     */
    @Test
    void networkFormIsPinned() {
        final QualiaValues v = QualiaValues.of(map(TestQualia.id("a:p"), 70, TestQualia.id("a:q"), -1));
        final ByteBuf buf = Unpooled.buffer();
        QualiaValues.STREAM_CODEC.encode(buf, v);
        final byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        assertEquals("02 03 61 3a 70 46 03 61 3a 71 ff ff ff ff 0f", hex(bytes));
        assertEquals("5", dev.acemagex.qualia.net.FormatPayload.NETWORK_FORMAT, "the network form's version for these bytes");
    }

    /** An entity's empty attachment is never saved (B-114, S2: one of the Fable reviewer's network mutants saved it). */
    @Test
    void anEmptySetIsNotSaved() {
        org.junit.jupiter.api.Assertions.assertFalse(QualiaValues.saved(QualiaValues.EMPTY));
        assertTrue(QualiaValues.saved(QualiaValues.of(map(PURITY.id(), 70))));
    }

    /** The saved form as fixed text (B-114, S2). */
    @Test
    void savedFormIsPinned() {
        final QualiaValues v = QualiaValues.of(map(PURITY.id(), 70, CUT.id(), 2));
        assertEquals("{\"format\":1,\"values\":{\"mypack:cut\":2,\"mypack:purity\":70}}",
                QualiaValues.CODEC.encodeStart(JsonOps.INSTANCE, v).getOrThrow().toString());
    }

    static String hex(final byte[] bytes) {
        final StringBuilder s = new StringBuilder();
        for (final byte b : bytes) {
            if (s.length() > 0) s.append(' ');
            s.append(String.format("%02x", b & 0xff));
        }
        return s.toString();
    }

    @Test
    void sortedByIdAsText() {
        final QualiaValues v = QualiaValues.of(map(TestQualia.id("b:a"), 1, TestQualia.id("a:z"), 2));
        assertEquals(List.of("a:z", "b:a"), v.map().keySet().stream().map(ResourceLocation::toString).toList());
    }

    // ---- H1: many-portion merge, context side and holder remainders

    private static final Quale GRADE = TestQualia.quale("mypack:grade",
            "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}");
    private static final Quale TEMP = TestQualia.quale("mypack:temp",
            "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":-10,\"max\":10,\"decimals\":0},\"default\":0,\"carriers\":[\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}");
    private static final Quale LOW_SHARE = TestQualia.quale("mypack:low_share",
            "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":10},\"colour\":\"red\"}");

    private static Definitions defsOf(final QualeSet server, @Nullable final QualeSet client) {
        final Definitions d = new Definitions(TestQualia.reader(), () -> client == null ? Optional.empty() : Optional.of(Definitions.toValue(client)));
        d.setServer(server, Map.of());
        return d;
    }

    private static QualiaValues val(final Quale q, final int v) {
        return QualiaValues.of(map(q.id(), v));
    }

    @Nullable
    private static QualiaValues valuesOf(final Merged<QualiaValues> m) {
        if (m instanceof Merged.Value<QualiaValues> v) return v.value();
        if (m instanceof Merged.Absent<QualiaValues>) return null;
        return fail("expected Joined or Absent, got " + m);
    }

    @Nullable
    private static Tag remainderOf(final Merged<QualiaValues> m) {
        if (m instanceof Merged.Value<QualiaValues> v) return v.remainder();
        if (m instanceof Merged.Absent<QualiaValues> a) return a.remainder().orElse(null);
        return fail("expected Joined or Absent, got " + m);
    }

    private static CompoundTag remainderTag(final int format, final ResourceLocation id, final String total, final long over, final int shown) {
        final CompoundTag entry = new CompoundTag();
        entry.putString("total", total);
        entry.putLong("over", over);
        entry.putInt("shown", shown);
        final CompoundTag qualia = new CompoundTag();
        qualia.put(id.toString(), entry);
        final CompoundTag root = new CompoundTag();
        root.putInt("format", format);
        root.put("qualia", qualia);
        return root;
    }

    private static BigInteger floorDivBig(final BigInteger a, final BigInteger b) {
        final BigInteger[] qr = a.divideAndRemainder(b);
        return qr[1].signum() < 0 ? qr[0].subtract(BigInteger.ONE) : qr[0];
    }

    private static BigInteger carriedFigure(@Nullable final QualiaValues values, @Nullable final Tag rem, final Quale q, final long amount) {
        if (rem instanceof CompoundTag root && root.contains("qualia", Tag.TAG_COMPOUND)) {
            final CompoundTag qualia = root.getCompound("qualia");
            if (qualia.contains(q.id().toString(), Tag.TAG_COMPOUND)) {
                final CompoundTag entry = qualia.getCompound(q.id().toString());
                final BigInteger total = new BigInteger(entry.getString("total"));
                final BigInteger over = BigInteger.valueOf(entry.getLong("over"));
                final BigInteger num = total.multiply(BigInteger.valueOf(amount));
                return floorDivBig(num.shiftLeft(1).add(over), over.shiftLeft(1));
            }
        }
        return BigInteger.valueOf(Values.read(values, q)).multiply(BigInteger.valueOf(amount));
    }

    /**
     * Proves 1,000 mB at 70 followed by 200 pours of 10 mB at 90 stores 83 when the holder feeds each merge's
     * remainder back in, while the same pours without remainders (the two-portion call) stay at 70 (B-114, H1).
     */
    @Test
    void tankWithRemaindersReaches83WhileWithoutRemaindersStaysAt70() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final QualiaValues pour = val(PURITY, 90);

        QualiaValues tank = val(PURITY, 70);
        Tag rem = null;
        long volume = 1000L;
        for (int i = 0; i < 200; i++) {
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(tank, volume, rem),
                    new MergePortion<>(pour, 10L)));
            tank = valuesOf(m);
            rem = remainderOf(m);
            volume += 10L;
        }
        assertEquals(3000L, volume);
        assertEquals(83, Values.read(tank, PURITY));
        final CompoundTag root = assertInstanceOf(CompoundTag.class, rem);
        assertEquals(1, root.getInt("format"));
        final CompoundTag entry = root.getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("250000", entry.getString("total"));
        assertEquals(3000L, entry.getLong("over"));
        assertEquals(83, entry.getInt("shown"));

        // Control without remainders: the 0.5 two-portion call rounds down at every pour and stays at 70.
        QualiaValues plainTank = val(PURITY, 70);
        long plainVolume = 1000L;
        for (int i = 0; i < 200; i++) {
            final Merged<QualiaValues> m = merger.merge(plainTank, plainVolume, pour, 10L);
            plainTank = valuesOf(m);
            assertNull(remainderOf(m));
            plainVolume += 10L;
        }
        assertEquals(70, Values.read(plainTank, PURITY));
    }

    /**
     * Proves 64 cells (half at 90 and half at 50, 1,000 mB each) evened pairwise over 6,000 fixed-seed exchanges with
     * remainders on both sides all store 70 (the true mean) and the sum of carried exact figures drifts by less than
     * one stored unit per cell (64,000), while without remainders every cell drops well below 70 (B-114, H1).
     */
    @Test
    void sixtyFourCellsEvenedPairwiseKeepTrueMeanAndStayWithinOneUnitPerCell() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.GAS);
        final int cells = 64;
        final long cellAmount = 1000L;
        final BigInteger startSum = BigInteger.valueOf(32L * 90L * cellAmount + 32L * 50L * cellAmount);
        final BigInteger allowance = BigInteger.valueOf(cells * cellAmount);

        final QualiaValues[] vals = new QualiaValues[cells];
        final Tag[] rems = new Tag[cells];
        for (int i = 0; i < cells; i++) vals[i] = val(PURITY, i < 32 ? 90 : 50);

        final Random rng = new Random(1L);
        for (int step = 0; step < 6000; step++) {
            final int a = rng.nextInt(cells);
            int b = rng.nextInt(cells - 1);
            if (b >= a) b++;
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(vals[a], cellAmount, rems[a]),
                    new MergePortion<>(vals[b], cellAmount, rems[b])));
            final QualiaValues joined = valuesOf(m);
            vals[a] = joined;
            vals[b] = joined;
            rems[a] = remainderOf(m);
            rems[b] = remainderOf(m);
        }

        long storedSum = 0L;
        BigInteger exactSum = BigInteger.ZERO;
        for (int i = 0; i < cells; i++) {
            final int stored = Values.read(vals[i], PURITY);
            assertEquals(70, stored, "cell " + i + " must store the true mean 70");
            storedSum += stored * cellAmount;
            exactSum = exactSum.add(carriedFigure(vals[i], rems[i], PURITY, cellAmount));
        }
        assertEquals(startSum.longValueExact(), storedSum);
        final BigInteger exactDrift = exactSum.subtract(startSum).abs();
        assertTrue(exactDrift.compareTo(allowance) < 0,
                "carried exact-figure drift " + exactDrift + " must stay under one stored unit per cell (" + allowance + ")");

        // Control without remainders on the same pairing sequence: cells drift well below 70.
        final QualiaValues[] plainVals = new QualiaValues[cells];
        for (int i = 0; i < cells; i++) plainVals[i] = val(PURITY, i < 32 ? 90 : 50);
        final Random plainRng = new Random(1L);
        for (int step = 0; step < 6000; step++) {
            final int a = plainRng.nextInt(cells);
            int b = plainRng.nextInt(cells - 1);
            if (b >= a) b++;
            final QualiaValues joined = valuesOf(merger.merge(plainVals[a], cellAmount, plainVals[b], cellAmount));
            plainVals[a] = joined;
            plainVals[b] = joined;
        }
        long plainStoredSum = 0L;
        for (int i = 0; i < cells; i++) {
            final int stored = Values.read(plainVals[i], PURITY);
            assertTrue(stored < 70, "without remainders cell " + i + " drifts below 70, got " + stored);
            plainStoredSum += stored * cellAmount;
        }
        assertTrue(startSum.longValueExact() - plainStoredSum >= allowance.longValueExact(),
                "without remainders stored sum loses at least one stored unit per cell");
    }

    /**
     * Proves 2,000 cycles of draining 1 mB and pouring 10 mB at 90 into 1,000 mB at 70 end at 19,000 mB storing 89,
     * with a bounded 7-digit total, a compact tag, and a carried figure staying close to the exact rational mean
     * (B-114, H1).
     */
    @Test
    void savedRemainderTagStaysBoundedOverTwoThousandDrainAndPourCycles() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final QualiaValues pour = val(PURITY, 90);

        QualiaValues tank = val(PURITY, 70);
        Tag rem = null;
        long volume = 1000L;
        BigInteger exactNum = BigInteger.valueOf(70L);
        BigInteger exactDen = BigInteger.ONE;
        int maxTagLength = 0;

        for (int i = 0; i < 2000; i++) {
            final long afterDrain = volume - 1L;
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(tank, afterDrain, rem),
                    new MergePortion<>(pour, 10L)));
            tank = valuesOf(m);
            rem = remainderOf(m);
            volume = afterDrain + 10L;
            if (rem != null) maxTagLength = Math.max(maxTagLength, rem.toString().length());

            exactNum = exactNum.multiply(BigInteger.valueOf(afterDrain)).add(exactDen.multiply(BigInteger.valueOf(900L)));
            exactDen = exactDen.multiply(BigInteger.valueOf(volume));
        }

        assertEquals(19_000L, volume);
        assertEquals(89, Values.read(tank, PURITY));
        final CompoundTag root = assertInstanceOf(CompoundTag.class, rem);
        final CompoundTag entry = root.getCompound("qualia").getCompound(PURITY.id().toString());
        final String totalText = entry.getString("total");
        assertEquals(7, totalText.length(), "bounded total stays 7 digits, got " + totalText);
        assertEquals(19_000L, entry.getLong("over"));
        assertEquals(89, entry.getInt("shown"));
        assertTrue(maxTagLength <= 90, "saved tag stays compact across 2,000 cycles, max length " + maxTagLength);

        final BigInteger exactScaled = exactNum.multiply(BigInteger.valueOf(volume));
        final BigInteger trueTotal = floorDivBig(exactScaled.shiftLeft(1).add(exactDen), exactDen.shiftLeft(1));
        final BigInteger error = new BigInteger(totalText).subtract(trueTotal).abs();
        assertTrue(error.compareTo(BigInteger.valueOf(10L)) < 0,
                "carried total stays within a few units of exact rational (error " + error + ", 1 stored unit = 19000)");
    }

    /**
     * Proves Qualia's merger rounds once over all portions, so levels 1, 2 and 3 of equal amounts give 2 (and no
     * remainder, as the average is exact) in all six orders (B-114, H1).
     */
    @Test
    void threePortionsOfLevels123Give2InEveryOrder() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(new QualeSet(List.of(GRADE)), null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.ITEM);
        final int[][] orders = {
                {1, 2, 3}, {1, 3, 2}, {2, 1, 3},
                {2, 3, 1}, {3, 1, 2}, {3, 2, 1}
        };
        for (final int[] order : orders) {
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(val(GRADE, order[0]), 1L),
                    new MergePortion<>(val(GRADE, order[1]), 1L),
                    new MergePortion<>(val(GRADE, order[2]), 1L)));
            assertEquals(2, Values.read(valuesOf(m), GRADE), "order " + order[0] + "," + order[1] + "," + order[2]);
            assertNull(remainderOf(m), "exact mean writes no remainder");
        }
    }

    /**
     * Proves unusable remainders — mismatched {@code shown}, newer {@code format}, malformed tags, an undeclared quale,
     * and a non-{@code weighted} quale — are ignored cleanly without throwing, giving the same answer as no remainder
     * (B-114, H1).
     */
    @Test
    void unusableRemaindersAreIgnoredWithoutError() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final QualiaValues base = val(PURITY, 70);
        final QualiaValues pour = val(PURITY, 90);

        // Control: a usable remainder at 70.9 lifts the blend of 1000 mB + 10 mB at 90 to 71 (71800 / 1010 = 71).
        final CompoundTag usable = remainderTag(1, PURITY.id(), "70900", 1000L, 70);
        final Merged<QualiaValues> withUsable = merger.merge(ctx, List.of(
                new MergePortion<>(base, 1000L, usable),
                new MergePortion<>(pour, 10L)));
        assertEquals(71, Values.read(valuesOf(withUsable), PURITY));

        // Non-compound tag (obtained via CompoundTag without naming StringTag directly).
        final CompoundTag holder = new CompoundTag();
        holder.putString("s", "not a compound");
        final Tag nonCompound = holder.get("s");

        final CompoundTag badQualiaField = new CompoundTag();
        badQualiaField.putInt("format", 1);
        badQualiaField.putString("qualia", "not a compound");

        final List<Tag> ignored = List.of(
                remainderTag(1, PURITY.id(), "69900", 1000L, 69),       // shown differs from stored 70
                remainderTag(2, PURITY.id(), "70900", 1000L, 70),       // newer format
                nonCompound,                                            // malformed: not a compound tag
                new CompoundTag(),                                      // malformed: missing format and qualia
                badQualiaField,                                         // malformed: qualia is not a compound
                remainderTag(1, PURITY.id(), "not_a_number", 1000L, 70),// malformed: non-numeric total
                remainderTag(1, PURITY.id(), "70900", 0L, 70),          // malformed: non-positive over
                remainderTag(1, PURITY.id(), "999999", 1000L, 70),      // malformed: total inconsistent with shown
                remainderTag(1, GONE, "5500", 1000L, 5));               // undeclared quale in remainder only

        for (final Tag bad : ignored) {
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(base, 1000L, bad),
                    new MergePortion<>(pour, 10L)));
            assertEquals(70, Values.read(valuesOf(m), PURITY), "bad remainder must be ignored: " + bad);
            final CompoundTag outRoot = assertInstanceOf(CompoundTag.class, remainderOf(m));
            final CompoundTag outQualia = outRoot.getCompound("qualia");
            assertEquals(Set.of(PURITY.id().toString()), outQualia.getAllKeys(), "no stray quale entry kept for: " + bad);
            assertEquals("70900", outQualia.getCompound(PURITY.id().toString()).getString("total"));
            assertEquals(1010L, outQualia.getCompound(PURITY.id().toString()).getLong("over"));
        }

        // Non-weighted quale in a remainder: ignored, no remainder written.
        final CompoundTag lowRem = remainderTag(1, LOW.id(), "60500", 1000L, 60);
        final Merged<QualiaValues> lowMerged = merger.merge(ctx, List.of(
                new MergePortion<>(val(LOW, 60), 1000L, lowRem),
                new MergePortion<>(val(LOW, 60), 1000L)));
        assertEquals(60, Values.read(valuesOf(lowMerged), LOW));
        assertNull(remainderOf(lowMerged), "non-weighted combine keeps no remainder");
    }

    /**
     * Proves a {@code weighted} quale takes no equal-values shortcut when any portion carries a usable remainder,
     * including when every quale lands on its default and the remainder rides on {@link Merged.Absent} (B-114, H1).
     */
    @Test
    void equalValuesWithUsableRemainderStillUpdateTheRemainder() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);

        // Equal stored value 70, but portion 0 carries 70.5 (70500 / 1000): diluted to 70.25 (140500 / 2000).
        final CompoundTag rem = remainderTag(1, PURITY.id(), "70500", 1000L, 70);
        final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                new MergePortion<>(val(PURITY, 70), 1000L, rem),
                new MergePortion<>(val(PURITY, 70), 1000L)));
        assertEquals(70, Values.read(valuesOf(m), PURITY));
        final CompoundTag out = assertInstanceOf(CompoundTag.class, remainderOf(m));
        final CompoundTag entry = out.getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("140500", entry.getString("total"));
        assertEquals(2000L, entry.getLong("over"));
        assertEquals(70, entry.getInt("shown"));

        // Default-landed result (PURITY default is 10): plain 1000 mB + 10 mB at 90 lands on 10 -> Merged.Absent with remainder.
        final Merged<QualiaValues> step1 = merger.merge(ctx, List.of(
                new MergePortion<>(null, 1000L),
                new MergePortion<>(val(PURITY, 90), 10L)));
        final Merged.Absent<?> a1 = assertInstanceOf(Merged.Absent.class, step1);
        final Tag r1 = a1.remainder().orElseThrow();
        final CompoundTag e1 = assertInstanceOf(CompoundTag.class, r1).getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("10900", e1.getString("total"));
        assertEquals(1010L, e1.getLong("over"));
        assertEquals(10, e1.getInt("shown"));

        // Both portions are plain (null), yet portion 0 carries r1: no shortcut, remainder dilutes to 11900 / 1110.
        final Merged<QualiaValues> step2 = merger.merge(ctx, List.of(
                new MergePortion<>(null, 1010L, r1),
                new MergePortion<>(null, 100L)));
        final Merged.Absent<?> a2 = assertInstanceOf(Merged.Absent.class, step2);
        final Tag r2 = a2.remainder().orElseThrow();
        final CompoundTag e2 = assertInstanceOf(CompoundTag.class, r2).getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("11900", e2.getString("total"));
        assertEquals(1110L, e2.getLong("over"));
        assertEquals(10, e2.getInt("shown"));

        // Next pour of 100 mB at 90 builds on r2: (11900 + 9000) / 1210 = 17.
        final Merged<QualiaValues> step3 = merger.merge(ctx, List.of(
                new MergePortion<>(null, 1110L, r2),
                new MergePortion<>(val(PURITY, 90), 100L)));
        assertEquals(17, Values.read(valuesOf(step3), PURITY));
    }

    /**
     * Proves a merge with a server context made on the test's own thread (even when {@code threadIsClient} reports
     * client) reads the server's definitions rather than the client's, and a client context reads the client's
     * (B-114, H1).
     */
    @Test
    void mergeReadsTheContextsSideNotTheCallingThread() {
        final Definitions defs = defsOf(new QualeSet(List.of(PURITY)), new QualeSet(List.of(LOW)));
        final Merger<QualiaValues> onClientThread = Values.merger(defs, () -> true);

        final Merged<QualiaValues> serverPurity = onClientThread.merge(
                MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID),
                List.of(new MergePortion<>(val(PURITY, 70), 1000L), new MergePortion<>(val(PURITY, 90), 1000L)));
        assertEquals(80, Values.read(valuesOf(serverPurity), PURITY));
        assertNull(remainderOf(serverPurity), "exact average writes no remainder");

        final Merged<QualiaValues> serverLow = onClientThread.merge(
                MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID),
                List.of(new MergePortion<>(val(LOW, 60), 1000L), new MergePortion<>(val(LOW, 20), 1000L)));
        assertInstanceOf(Merged.Refused.class, serverLow, "LOW is declared only on the client, not the server");

        final Merger<QualiaValues> onServerThread = Values.merger(defs, () -> false);
        final Merged<QualiaValues> clientLow = onServerThread.merge(
                MergeContext.of(LogicalSide.CLIENT, null, MergeKind.FLUID),
                List.of(new MergePortion<>(val(LOW, 60), 1000L), new MergePortion<>(val(LOW, 20), 1000L)));
        assertEquals(20, Values.read(valuesOf(clientLow), LOW));

        final Merged<QualiaValues> clientPurity = onServerThread.merge(
                MergeContext.of(LogicalSide.CLIENT, null, MergeKind.FLUID),
                List.of(new MergePortion<>(val(PURITY, 70), 1000L), new MergePortion<>(val(PURITY, 90), 1000L)));
        assertInstanceOf(Merged.Refused.class, clientPurity, "PURITY is declared only on the server, not the client");
    }

    /**
     * Proves a stack taken out of a holder carries only the rounded stored value with no remainder, and merges back to
     * the same stored value both into the holder (diluting its remainder) and with another plain stack (B-114, H1).
     */
    @Test
    void takenOutStackCarriesOnlyStoredValueAndMergesBackToSameStoredValue() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final QualiaValues pour = val(PURITY, 90);

        QualiaValues tank = val(PURITY, 70);
        Tag rem = null;
        long volume = 1000L;
        for (int i = 0; i < 200; i++) {
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(tank, volume, rem),
                    new MergePortion<>(pour, 10L)));
            tank = valuesOf(m);
            rem = remainderOf(m);
            volume += 10L;
        }
        assertEquals(83, Values.read(tank, PURITY));

        // Take out a 500 mB stack: stored value alone, no remainder; 2,500 mB remains in the holder with the remainder.
        final QualiaValues takenOut = QualiaValues.of(tank.map());
        final Merged<QualiaValues> pouredBack = merger.merge(ctx, List.of(
                new MergePortion<>(tank, 2500L, rem),
                new MergePortion<>(takenOut, 500L)));
        assertEquals(83, Values.read(valuesOf(pouredBack), PURITY));
        // 250000 * 2500 / 3000 = 208333.33 -> 208333, plus 83 * 500 = 41500 -> 249833 over 3000.
        final CompoundTag backEntry = assertInstanceOf(CompoundTag.class, remainderOf(pouredBack)).getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("249833", backEntry.getString("total"));
        assertEquals(3000L, backEntry.getLong("over"));
        assertEquals(83, backEntry.getInt("shown"));

        // Merging two taken-out stacks (no remainders) keeps the same stored value with no remainder.
        final Merged<QualiaValues> twoStacks = merger.merge(ctx, List.of(
                new MergePortion<>(takenOut, 500L),
                new MergePortion<>(takenOut, 250L)));
        assertEquals(83, Values.read(valuesOf(twoStacks), PURITY));
        assertNull(remainderOf(twoStacks));
    }

    /**
     * Proves a minimum share is judged once over all portions with no remainder, negative {@code NumberShape} totals
     * round to nearest and floor below zero cleanly, and a mod's own {@link Shape} offering {@code weighted} keeps its
     * own {@code combine} in one call with no remainder (B-114, H1).
     */
    @Test
    void minimumShareNegativeValuesAndModShapeWeighted() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);

        // Minimum share judged once over all portions: two 5% low portions together reach 10% (pairwise would give 80).
        final Merger<QualiaValues> shareMerger = Values.merger(defsOf(new QualeSet(List.of(LOW_SHARE)), null));
        final Merged<QualiaValues> shared = shareMerger.merge(ctx, List.of(
                new MergePortion<>(val(LOW_SHARE, 80), 90L),
                new MergePortion<>(val(LOW_SHARE, 20), 5L),
                new MergePortion<>(val(LOW_SHARE, 20), 5L)));
        assertEquals(20, Values.read(valuesOf(shared), LOW_SHARE));
        assertNull(remainderOf(shared));

        // Negative NumberShape totals: -3 @ 1000 + -2 @ 1000 -> -5000 / 2000 -> floor -3; then half + -1 @ 1000 -> -3500 / 2000 -> -2;
        // then + -3 @ 500 -> -5000 / 2500 -> -2 exact, no remainder.
        final Merger<QualiaValues> tempMerger = Values.merger(defsOf(new QualeSet(List.of(TEMP)), null));
        final Merged<QualiaValues> t1 = tempMerger.merge(ctx, List.of(
                new MergePortion<>(val(TEMP, -3), 1000L),
                new MergePortion<>(val(TEMP, -2), 1000L)));
        assertEquals(-3, Values.read(valuesOf(t1), TEMP));
        final Tag tr1 = remainderOf(t1);
        assertEquals("-5000", assertInstanceOf(CompoundTag.class, tr1).getCompound("qualia").getCompound(TEMP.id().toString()).getString("total"));

        final Merged<QualiaValues> t2 = tempMerger.merge(ctx, List.of(
                new MergePortion<>(valuesOf(t1), 1000L, tr1),
                new MergePortion<>(val(TEMP, -1), 1000L)));
        assertEquals(-2, Values.read(valuesOf(t2), TEMP));
        final Tag tr2 = remainderOf(t2);
        assertEquals("-3500", assertInstanceOf(CompoundTag.class, tr2).getCompound("qualia").getCompound(TEMP.id().toString()).getString("total"));

        final Merged<QualiaValues> t3 = tempMerger.merge(ctx, List.of(
                new MergePortion<>(valuesOf(t2), 2000L, tr2),
                new MergePortion<>(val(TEMP, -3), 500L)));
        assertEquals(-2, Values.read(valuesOf(t3), TEMP));
        assertNull(remainderOf(t3), "exact negative average writes no remainder");

        // Mod's own Shape offering weighted: Qualia calls shape.combine once over all portions and keeps no remainder.
        final AtomicInteger combineCalls = new AtomicInteger();
        final AtomicInteger seenPortions = new AtomicInteger();
        final Shape customShape = new Shape() {
            @Override
            public ResourceLocation type() {
                return TestQualia.id("test:custom_weighted");
            }

            @Override
            public JsonObject settings() {
                return new JsonObject();
            }

            @Override
            public int min() {
                return 0;
            }

            @Override
            public int max() {
                return 100;
            }

            @Override
            public boolean ordered() {
                return true;
            }

            @Override
            public double read(final int stored) {
                return stored;
            }

            @Override
            public OptionalInt fromNumber(final double number) {
                return OptionalInt.empty();
            }

            @Override
            public OptionalInt fromScore(final double score) {
                return OptionalInt.empty();
            }

            @Override
            public Set<String> combines() {
                return Set.of(Combines.WEIGHTED);
            }

            @Override
            public int combine(final Combining combining, final List<Portion> portions) {
                combineCalls.incrementAndGet();
                seenPortions.set(portions.size());
                return 42;
            }

            @Override
            public Component display(final ResourceLocation quale, final int stored) {
                return Component.literal(String.valueOf(stored));
            }

            @Override
            public DataResult<Integer> parse(final JsonElement written) {
                return DataResult.success(written.getAsInt());
            }

            @Override
            public JsonElement written(final int stored) {
                return new JsonPrimitive(stored);
            }
        };
        final Quale custom = new Quale(TestQualia.id("mypack:custom"), customShape, 0, Set.of(Carrier.FLUID),
                Optional.of(Combining.of(Combines.WEIGHTED)), Component.literal("custom"), Optional.empty(), List.of(), new JsonObject());
        final Merger<QualiaValues> customMerger = Values.merger(defsOf(new QualeSet(List.of(custom)), null));
        final CompoundTag customRem = remainderTag(1, custom.id(), "1050", 100L, 10);
        final Merged<QualiaValues> customMerged = customMerger.merge(ctx, List.of(
                new MergePortion<>(val(custom, 10), 100L, customRem),
                new MergePortion<>(val(custom, 20), 100L),
                new MergePortion<>(val(custom, 30), 100L)));
        assertEquals(1, combineCalls.get());
        assertEquals(3, seenPortions.get());
        assertEquals(42, Values.read(valuesOf(customMerged), custom));
        assertNull(remainderOf(customMerged), "mod shape gets no remainder");
    }

    /** Two parts of one holder, each with a copy of its remainder, merged back together. */
    private static Merged<QualiaValues> twoParts(final Merger<QualiaValues> merger, final Merged<QualiaValues> holder, final long part) {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        return merger.merge(ctx, List.of(
                new MergePortion<>(valuesOf(holder), part, remainderOf(holder)),
                new MergePortion<>(valuesOf(holder), part, remainderOf(holder))));
    }

    /**
     * Proves a portion's scaled figure stays inside what its {@code shown} allows, so small parts of one holder never
     * merge to more than the holder shows (the Fable reviewer's last pass, finding 1: 900 mB at 83 and 100 mB at 92 give
     * 83.9, shown 83; two parts of 1, 2, 3 or 5 mB merged to 84 before the bound) (B-114).
     */
    @Test
    void smallPartsOfOneHolderNeverMergeAboveWhatItShows() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final Merged<QualiaValues> holder = merger.merge(ctx, List.of(
                new MergePortion<>(val(PURITY, 83), 900L),
                new MergePortion<>(val(PURITY, 92), 100L)));
        assertEquals(83, Values.read(valuesOf(holder), PURITY));
        final CompoundTag entry = assertInstanceOf(CompoundTag.class, remainderOf(holder)).getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("83900", entry.getString("total"));
        assertEquals(1000L, entry.getLong("over"));
        for (final long part : new long[] {1L, 2L, 3L, 5L, 10L, 100L}) {
            assertEquals(83, Values.read(valuesOf(twoParts(merger, holder, part)), PURITY), "two parts of " + part + " mB");
        }

        // Near the top: 999 mB at 100 and 1 mB at 99 show 99 (99.999); parts of 1 mB stay at 99, never 100.
        final Merged<QualiaValues> nearTop = merger.merge(ctx, List.of(
                new MergePortion<>(val(PURITY, 100), 999L),
                new MergePortion<>(val(PURITY, 99), 1L)));
        assertEquals(99, Values.read(valuesOf(nearTop), PURITY));
        assertEquals(99, Values.read(valuesOf(twoParts(merger, nearTop, 1L)), PURITY));

        // At the top: a remainder showing the shape's highest value is exactly that value; its parts merge to it, never above.
        final CompoundTag topRem = remainderTag(1, PURITY.id(), "100000", 1000L, 100);
        final Merged<QualiaValues> top = merger.merge(ctx, List.of(
                new MergePortion<>(val(PURITY, 100), 1L, topRem),
                new MergePortion<>(val(PURITY, 100), 1L, topRem)));
        assertEquals(100, Values.read(valuesOf(top), PURITY));

        // Below zero (floor semantics): -3 @ 1000 + -2 @ 1000 shows -3 (-2.5); two parts of 1 mB stay at -3, never -2.
        final Merger<QualiaValues> tempMerger = Values.merger(defsOf(new QualeSet(List.of(TEMP)), null));
        final Merged<QualiaValues> cold = tempMerger.merge(ctx, List.of(
                new MergePortion<>(val(TEMP, -3), 1000L),
                new MergePortion<>(val(TEMP, -2), 1000L)));
        assertEquals(-3, Values.read(valuesOf(cold), TEMP));
        for (final long part : new long[] {1L, 3L, 1000L}) {
            assertEquals(-3, Values.read(valuesOf(twoParts(tempMerger, cold, part)), TEMP), "two cold parts of " + part + " mB");
        }
    }

    /**
     * The Fable reviewer's wider check: sixteen cells of 100 mB (eight at 90, eight at 11) even out pairwise with copies
     * of the merged remainder, while each step one cell takes in 1 mB at 50 and vents back to 100 mB. After 20,000
     * steps the carried total (each cell's remainder scaled to 100 mB, or its stored value times 100) stays within one
     * unit per cell of the exact total, kept to 60 digits (B-114). Measured: 797 off 80,000, the same with and without
     * the shown bound: whole-number figures cannot follow a 1 mB pour's change of under half a unit, so each cell's
     * carried mean stays about half a unit off the true mean, on the side the cell came from (merging.md says so); the
     * offset is bounded and does not grow.
     */
    @Test
    void sixteenCellsWithPoursAndVentsKeepTheCarriedTotal() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final java.math.MathContext mc = new java.math.MathContext(60);
        final int cells = 16;
        final long cellAmount = 100L;
        final QualiaValues[] vals = new QualiaValues[cells];
        final Tag[] rems = new Tag[cells];
        final java.math.BigDecimal[] exact = new java.math.BigDecimal[cells];
        for (int i = 0; i < cells; i++) {
            final int v = i < 8 ? 90 : 11;
            vals[i] = val(PURITY, v);
            exact[i] = java.math.BigDecimal.valueOf(v * cellAmount);
        }
        final java.math.BigDecimal keep = java.math.BigDecimal.valueOf(cellAmount).divide(java.math.BigDecimal.valueOf(cellAmount + 1), mc);
        final Random rng = new Random(2L);
        for (int step = 0; step < 20_000; step++) {
            final int a = rng.nextInt(cells);
            int b = rng.nextInt(cells - 1);
            if (b >= a) b++;
            final Merged<QualiaValues> m = merger.merge(ctx, List.of(
                    new MergePortion<>(vals[a], cellAmount, rems[a]),
                    new MergePortion<>(vals[b], cellAmount, rems[b])));
            vals[a] = valuesOf(m);
            vals[b] = valuesOf(m);
            rems[a] = remainderOf(m);
            rems[b] = remainderOf(m);
            final java.math.BigDecimal half = exact[a].add(exact[b]).divide(java.math.BigDecimal.valueOf(2), mc);
            exact[a] = half;
            exact[b] = half;
            final int k = rng.nextInt(cells);
            final Merged<QualiaValues> poured = merger.merge(ctx, List.of(
                    new MergePortion<>(vals[k], cellAmount, rems[k]),
                    new MergePortion<>(val(PURITY, 50), 1L)));
            vals[k] = valuesOf(poured);
            rems[k] = remainderOf(poured);
            exact[k] = exact[k].add(java.math.BigDecimal.valueOf(50)).multiply(keep, mc);
        }
        java.math.BigDecimal carried = java.math.BigDecimal.ZERO;
        java.math.BigDecimal truth = java.math.BigDecimal.ZERO;
        for (int i = 0; i < cells; i++) {
            truth = truth.add(exact[i]);
            final Tag r = rems[i];
            if (r == null) {
                carried = carried.add(java.math.BigDecimal.valueOf((long) Values.read(vals[i], PURITY) * cellAmount));
            } else {
                final CompoundTag e = ((CompoundTag) r).getCompound("qualia").getCompound(PURITY.id().toString());
                carried = carried.add(new java.math.BigDecimal(e.getString("total")).multiply(java.math.BigDecimal.valueOf(cellAmount))
                        .divide(java.math.BigDecimal.valueOf(e.getLong("over")), mc));
            }
        }
        final java.math.BigDecimal drift = carried.subtract(truth).abs();
        assertTrue(drift.compareTo(java.math.BigDecimal.valueOf(cells * cellAmount)) < 0,
                "carried total within one unit per cell of the exact total, off by " + drift.toPlainString());
    }

    /**
     * Pins the shown bound's one cost (the reviewer of the last-pass fix, finding 3): a 1 mB part split off a holder
     * of 83.9 and poured back, both carrying a copy of the remainder, has its figure held to 83 while the rest rounds
     * to nearest, so the carried total falls by one per cycle until the part's share rounds within the bound. It stops
     * at half a unit of carried mean (83,500 over 1,000), the stored value 83 throughout (B-114).
     */
    @Test
    void aSmallPartPouredBackLosesAtMostHalfAUnitOfCarriedMean() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        Merged<QualiaValues> holder = merger.merge(ctx, List.of(
                new MergePortion<>(val(PURITY, 83), 900L),
                new MergePortion<>(val(PURITY, 92), 100L)));
        String afterHalf = null;
        for (int cycle = 0; cycle < 4000; cycle++) {
            holder = merger.merge(ctx, List.of(
                    new MergePortion<>(valuesOf(holder), 1L, remainderOf(holder)),
                    new MergePortion<>(valuesOf(holder), 999L, remainderOf(holder))));
            assertEquals(83, Values.read(valuesOf(holder), PURITY), "cycle " + cycle);
            if (cycle == 1999) afterHalf = assertInstanceOf(CompoundTag.class, remainderOf(holder)).getCompound("qualia").getCompound(PURITY.id().toString()).getString("total");
        }
        final CompoundTag entry = assertInstanceOf(CompoundTag.class, remainderOf(holder)).getCompound("qualia").getCompound(PURITY.id().toString());
        assertEquals("83500", entry.getString("total"), "stops at half a unit of carried mean");
        assertEquals(1000L, entry.getLong("over"));
        assertEquals(afterHalf, entry.getString("total"), "no further loss after it stops");
    }

    private static Merged<QualiaValues> mergeTwo(final Merger<QualiaValues> merger, final MergePortion<QualiaValues> a, final MergePortion<QualiaValues> b) {
        return merger.merge(MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID), List.of(a, b));
    }

    private static String totalOf(final Merged<QualiaValues> m, final Quale q) {
        return assertInstanceOf(CompoundTag.class, remainderOf(m)).getCompound("qualia").getCompound(q.id().toString()).getString("total");
    }

    /**
     * Gemini's last pass, finding 1: four more cases the shown bound must hold. Near the top (99.999 halves stay 99),
     * dilution (1 mB of 1.5 with 1 mB at plain 0 stores 0), a negative bound (-9.001 halves stay -10), and thin cells
     * (64 cells of 1 mB of a levels quale, one at 2, evened pairwise: the carried total never passes the start's 65 and
     * no step shows more cells at 2 than the start) (B-114).
     */
    @Test
    void theBoundHoldsNearTheTopUnderDilutionBelowZeroAndInThinCells() {
        final Merger<QualiaValues> merger = Values.merger(defsOf(SET, null));
        final Merged<QualiaValues> nearTop = mergeTwo(merger, new MergePortion<>(val(PURITY, 99), 1L), new MergePortion<>(val(PURITY, 100), 999L));
        assertEquals("99999", totalOf(nearTop, PURITY));
        assertEquals(99, Values.read(valuesOf(mergeTwo(merger,
                new MergePortion<>(valuesOf(nearTop), 100L, remainderOf(nearTop)),
                new MergePortion<>(valuesOf(nearTop), 100L, remainderOf(nearTop)))), PURITY), "two 100 mB portions of 99.999");

        final Merged<QualiaValues> half = mergeTwo(merger, new MergePortion<>(val(PURITY, 1), 500L), new MergePortion<>(val(PURITY, 2), 500L));
        assertEquals("1500", totalOf(half, PURITY));
        assertEquals(0, Values.read(valuesOf(mergeTwo(merger,
                new MergePortion<>(valuesOf(half), 1L, remainderOf(half)),
                new MergePortion<>(val(PURITY, 0), 1L))), PURITY), "1 mB of 1.5 diluted with 1 mB at 0");

        final Merger<QualiaValues> tempMerger = Values.merger(defsOf(new QualeSet(List.of(TEMP)), null));
        final Merged<QualiaValues> cold = mergeTwo(tempMerger, new MergePortion<>(val(TEMP, -10), 1L), new MergePortion<>(val(TEMP, -9), 999L));
        assertEquals("-9001", totalOf(cold, TEMP));
        assertEquals(-10, Values.read(valuesOf(cold), TEMP));
        assertEquals(-10, Values.read(valuesOf(mergeTwo(tempMerger,
                new MergePortion<>(valuesOf(cold), 100L, remainderOf(cold)),
                new MergePortion<>(valuesOf(cold), 100L, remainderOf(cold)))), TEMP), "two 100 mB halves of -9.001");

        final Merger<QualiaValues> gradeMerger = Values.merger(defsOf(new QualeSet(List.of(GRADE)), null));
        final int cells = 64;
        final QualiaValues[] vals = new QualiaValues[cells];
        final Tag[] rems = new Tag[cells];
        for (int i = 0; i < cells; i++) vals[i] = val(GRADE, i == 0 ? 2 : 1);
        final java.math.BigDecimal start = java.math.BigDecimal.valueOf(65);
        for (int sweep = 0; sweep < 100; sweep++) {
            for (int i = 0; i < cells; i++) {
                final int j = (i + 1) % cells;
                final Merged<QualiaValues> m = mergeTwo(gradeMerger, new MergePortion<>(vals[i], 1L, rems[i]), new MergePortion<>(vals[j], 1L, rems[j]));
                vals[i] = valuesOf(m);
                vals[j] = valuesOf(m);
                rems[i] = remainderOf(m);
                rems[j] = remainderOf(m);
                java.math.BigDecimal carried = java.math.BigDecimal.ZERO;
                int atTwo = 0;
                for (int k = 0; k < cells; k++) {
                    final int shown = Values.read(vals[k], GRADE);
                    if (shown >= 2) atTwo++;
                    if (rems[k] == null) {
                        carried = carried.add(java.math.BigDecimal.valueOf(shown));
                    } else {
                        final CompoundTag e = ((CompoundTag) rems[k]).getCompound("qualia").getCompound(GRADE.id().toString());
                        carried = carried.add(new java.math.BigDecimal(e.getString("total")).divide(java.math.BigDecimal.valueOf(e.getLong("over")), new java.math.MathContext(40)));
                    }
                }
                assertTrue(carried.compareTo(start) <= 0, "sweep " + sweep + ", pair " + i + ": carried " + carried + " passed 65");
                assertTrue(atTwo <= 1, "sweep " + sweep + ", pair " + i + ": " + atTwo + " cells show 2");
            }
        }
    }
}
