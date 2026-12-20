package dev.acemagex.heddle.merge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.heddle.api.MergeResult;
import dev.acemagex.heddle.api.Merged;
import dev.acemagex.heddle.api.Merger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The contract's walk over two carriers' data, on unregistered component types (no game needed). */
class MergeTest {

    private static final DataComponentType<Integer> GRADE = DataComponentType.<Integer>builder().persistent(Codec.INT).build();
    private static final DataComponentType<String> MARK = DataComponentType.<String>builder().persistent(Codec.STRING).build();

    private MergersImpl mergers;

    @BeforeEach
    void setUp() {
        // Registry names need a bootstrapped game; name the two test types directly.
        mergers = new MergersImpl(type -> type == GRADE ? "grade" : type == MARK ? "mark" : "other");
    }

    private static DataComponentPatch patch(final Integer grade, final String mark) {
        final DataComponentPatch.Builder b = DataComponentPatch.builder();
        if (grade != null) b.set(GRADE, grade);
        if (mark != null) b.set(MARK, mark);
        return b.build();
    }

    private static <T> T valueOf(final MergeResult r, final DataComponentType<T> type) {
        final DataComponentPatch p = assertInstanceOf(MergeResult.Joined.class, r).patch();
        return PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, p).get(type);
    }

    @Test
    void equalDataJoinWithNoMerger() {
        final MergeResult r = mergers.merge(DataComponentMap.EMPTY, patch(3, "x"), 1, patch(3, "x"), 1);
        assertEquals(3, valueOf(r, GRADE));
        assertEquals("x", valueOf(r, MARK));
    }

    @Test
    void differentDataWithNoMergerStayApart() {
        final MergeResult r = mergers.merge(DataComponentMap.EMPTY, patch(3, "x"), 1, patch(3, "y"), 1);
        assertSame(MARK, assertInstanceOf(MergeResult.Refused.class, r).type());
    }

    @Test
    void aMergerGetsTheAmountsAndItsValueIsKept() {
        mergers.register(GRADE, (a, na, b, nb) -> Merged.value((int) ((a * na + b * nb) / (na + nb))));
        final MergeResult r = mergers.merge(DataComponentMap.EMPTY, patch(10, "x"), 3, patch(2, "x"), 1);
        assertEquals(8, valueOf(r, GRADE));
        assertEquals("x", valueOf(r, MARK));
    }

    @Test
    void oneDifferingComponentWithoutAMergerFailsTheWholeMerge() {
        mergers.register(GRADE, (a, na, b, nb) -> Merged.value(Math.min(a, b)));
        assertInstanceOf(MergeResult.Refused.class, mergers.merge(DataComponentMap.EMPTY, patch(1, "x"), 1, patch(2, "y"), 1));
    }

    @Test
    void aMissingSideIsNullAndAbsentRemovesTheComponent() {
        final List<Integer> seen = new ArrayList<>();
        mergers.register(GRADE, (a, na, b, nb) -> {
            seen.add(a);
            seen.add(b);
            return Merged.absent();
        });
        final MergeResult r = mergers.merge(DataComponentMap.EMPTY, patch(5, null), 1, patch(null, null), 1);
        assertEquals(5, seen.get(0));
        assertNull(seen.get(1));
        assertNull(valueOf(r, GRADE));
    }

    @Test
    void aRefusalNamesTheComponentAndReason() {
        mergers.register(GRADE, (a, na, b, nb) -> Merged.refused(Component.literal("too far apart")));
        final MergeResult.Refused r = assertInstanceOf(MergeResult.Refused.class, mergers.merge(DataComponentMap.EMPTY, patch(1, null), 1, patch(9, null), 1));
        assertSame(GRADE, r.type());
        assertEquals("too far apart", r.reason().getString());
    }

    @Test
    void thePrototypeCountsAsBothSidesValue() {
        final DataComponentMap prototype = DataComponentMap.builder().set(MARK, "base").build();
        // Neither side changes MARK, so both read "base": equal, kept, and not written into the patch.
        final MergeResult r = mergers.merge(prototype, patch(1, null), 1, patch(1, null), 1);
        final DataComponentPatch p = assertInstanceOf(MergeResult.Joined.class, r).patch();
        assertEquals("base", PatchedDataComponentMap.fromPatch(prototype, p).get(MARK));
        assertTrue(p.get(MARK) == null, "an unchanged prototype value stays out of the patch");
    }

    @Test
    void oneMergerPerType() {
        mergers.register(GRADE, (a, na, b, nb) -> Merged.absent());
        assertThrows(IllegalStateException.class, () -> mergers.register(GRADE, (a, na, b, nb) -> Merged.absent()));
        mergers.fix();
        assertThrows(IllegalStateException.class, () -> mergers.register(MARK, (a, na, b, nb) -> Merged.absent()));
    }

    private static CompoundTag tag(final String key, final int value) {
        final CompoundTag t = new CompoundTag();
        t.putInt(key, value);
        return t;
    }

    /**
     * Proves the default {@link Merger#merge(MergeContext, List)} over three portions equals the pairwise fold in
     * order (counting its calls), skips the two-portion call for equal values, carries a mid-fold absent on as null,
     * stops on a refusal, and returns no remainder (B-114, H1).
     */
    @Test
    void defaultManyPortionMergeFoldsPairwiseInOrder() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.OTHER);
        final AtomicInteger calls = new AtomicInteger();
        final Merger<Integer> weighted = (a, na, b, nb) -> {
            calls.incrementAndGet();
            final int va = a == null ? 0 : a;
            final int vb = b == null ? 0 : b;
            return Merged.value((int) ((va * na + vb * nb) / (na + nb)));
        };

        final Merged.Value<?> first = assertInstanceOf(Merged.Value.class, weighted.merge(10, 1, 2, 1));
        final Merged.Value<?> expected = assertInstanceOf(Merged.Value.class, weighted.merge((Integer) first.value(), 2, 9, 2));
        calls.set(0);

        final Merged.Value<?> folded = assertInstanceOf(Merged.Value.class, weighted.merge(ctx, List.of(
                new MergePortion<>(10, 1, tag("r", 1)),
                new MergePortion<>(2, 1, tag("r", 2)),
                new MergePortion<>(9, 2))));
        assertEquals(expected.value(), folded.value());
        assertEquals(2, calls.get());
        assertNull(folded.remainder(), "the default fold returns no remainder");

        calls.set(0);
        final Merged.Value<?> skipFirst = assertInstanceOf(Merged.Value.class, weighted.merge(ctx, List.of(
                new MergePortion<>(4, 1),
                new MergePortion<>(4, 2),
                new MergePortion<>(10, 3))));
        assertEquals(1, calls.get(), "an equal pair skips the two-portion call");
        assertEquals(7, skipFirst.value());

        calls.set(0);
        final Merged.Value<?> allEqual = assertInstanceOf(Merged.Value.class, weighted.merge(ctx, List.of(
                new MergePortion<>(4, 1),
                new MergePortion<>(4, 2))));
        assertEquals(0, calls.get());
        assertEquals(4, allEqual.value());
        assertNull(allEqual.remainder());

        calls.set(0);
        final Merged.Absent<?> allNull = assertInstanceOf(Merged.Absent.class, weighted.merge(ctx, List.of(
                new MergePortion<Integer>(null, 1),
                new MergePortion<Integer>(null, 2))));
        assertEquals(0, calls.get());
        assertTrue(allNull.remainder().isEmpty());

        final List<String> trace = new ArrayList<>();
        final Merger<Integer> absentMidFold = (a, na, b, nb) -> {
            trace.add(a + "@" + na + "+" + b + "@" + nb);
            return a != null && b != null ? Merged.absent() : Merged.value(b == null ? 0 : b);
        };
        final Merged.Value<?> afterAbsent = assertInstanceOf(Merged.Value.class, absentMidFold.merge(ctx, List.of(
                new MergePortion<>(1, 1),
                new MergePortion<>(2, 1),
                new MergePortion<>(5, 3))));
        assertEquals(List.of("1@1+2@1", "null@2+5@3"), trace);
        assertEquals(5, afterAbsent.value());
        assertNull(afterAbsent.remainder());

        final AtomicInteger stopCalls = new AtomicInteger();
        final Merger<Integer> refuses = (a, na, b, nb) -> {
            stopCalls.incrementAndGet();
            return Merged.refused(Component.literal("stop"));
        };
        final Merged.Refused<?> stopped = assertInstanceOf(Merged.Refused.class, refuses.merge(ctx, List.of(
                new MergePortion<>(1, 1),
                new MergePortion<>(2, 1),
                new MergePortion<>(3, 1))));
        assertEquals(1, stopCalls.get());
        assertEquals("stop", stopped.reason().getString());

        final Merger<Integer> withRem = (a, na, b, nb) -> Merged.value(a + b, tag("rem", 1));
        final Merged.Value<?> stripped = assertInstanceOf(Merged.Value.class, withRem.merge(ctx, List.of(
                new MergePortion<>(1, 1),
                new MergePortion<>(2, 1))));
        assertEquals(3, stripped.value());
        assertNull(stripped.remainder());
    }

    /**
     * Proves the default {@link Merger#merge(MergeContext, List)} checks amount addition for {@code long} overflow
     * with {@link Math#addExact(long, long)}, both when values differ and when they are equal (B-114, H1).
     */
    @Test
    void defaultManyPortionMergeChecksAmountOverflow() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.OTHER);
        final Merger<Integer> keepFirst = (a, na, b, nb) -> Merged.value(a == null ? 0 : a);
        assertThrows(ArithmeticException.class, () -> keepFirst.merge(ctx, List.of(
                new MergePortion<>(1, Long.MAX_VALUE),
                new MergePortion<>(2, 1))));
        assertThrows(ArithmeticException.class, () -> keepFirst.merge(ctx, List.of(
                new MergePortion<>(1, Long.MAX_VALUE),
                new MergePortion<>(1, 1))),
                "overflow is checked even when values are equal");
        assertThrows(ArithmeticException.class, () -> keepFirst.merge(ctx, List.of(
                new MergePortion<>(1, Long.MAX_VALUE - 5),
                new MergePortion<>(2, 3),
                new MergePortion<>(3, 3))));
    }

    /**
     * Proves {@link dev.acemagex.heddle.api.Mergers#merge(DataComponentMap, MergeContext, List)} hands each
     * component's own value and remainder per portion (including when two portions both carry remainders and when a
     * component appears only in a portion's remainders), and returns each merger's remainder for both {@code Value}
     * and {@code Absent} results (B-114, H1).
     */
    @Test
    void manyPortionWalkHandsRemaindersPerComponentAndReturnsThem() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final List<MergePortion<Integer>> seenGrade = new ArrayList<>();
        final List<MergePortion<String>> seenMark = new ArrayList<>();
        mergers.register(GRADE, new Merger<Integer>() {
            @Override
            public Merged<Integer> merge(final Integer a, final long na, final Integer b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<Integer> merge(final MergeContext c, final List<MergePortion<Integer>> portions) {
                seenGrade.addAll(portions);
                int sum = 0;
                for (final MergePortion<Integer> p : portions) sum += p.value() == null ? 0 : p.value();
                return Merged.value(sum, tag("g_out", portions.size()));
            }
        });
        mergers.register(MARK, new Merger<String>() {
            @Override
            public Merged<String> merge(final String a, final long na, final String b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<String> merge(final MergeContext c, final List<MergePortion<String>> portions) {
                seenMark.addAll(portions);
                return Merged.absent(tag("m_out", 99));
            }
        });

        final HeldPortion p0 = new HeldPortion(patch(10, "a"), 3, Map.of(GRADE, tag("g", 1), MARK, tag("m", 10)));
        final HeldPortion p1 = new HeldPortion(patch(20, "b"), 7, Map.of(GRADE, tag("g", 2), MARK, tag("m", 20)));
        final MergeResult.Joined j = assertInstanceOf(MergeResult.Joined.class,
                mergers.merge(DataComponentMap.EMPTY, ctx, List.of(p0, p1)));

        assertEquals(2, seenGrade.size());
        assertEquals(10, seenGrade.get(0).value());
        assertEquals(3, seenGrade.get(0).amount());
        assertEquals(tag("g", 1), seenGrade.get(0).remainder());
        assertEquals(20, seenGrade.get(1).value());
        assertEquals(7, seenGrade.get(1).amount());
        assertEquals(tag("g", 2), seenGrade.get(1).remainder());

        assertEquals(2, seenMark.size());
        assertEquals("a", seenMark.get(0).value());
        assertEquals(tag("m", 10), seenMark.get(0).remainder());
        assertEquals("b", seenMark.get(1).value());
        assertEquals(tag("m", 20), seenMark.get(1).remainder());

        assertEquals(30, valueOf(j, GRADE));
        assertNull(valueOf(j, MARK), "absent removes MARK from the patch");
        assertEquals(tag("g_out", 2), j.remainders().get(GRADE));
        assertEquals(tag("m_out", 99), j.remainders().get(MARK));

        // A component present only in a portion's remainders (both patched values null) still reaches its merger.
        seenGrade.clear();
        final MergeResult.Joined remOnly = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(DataComponentPatch.EMPTY, 5, Map.of(GRADE, tag("only", 7))),
                        new HeldPortion(DataComponentPatch.EMPTY, 5))));
        assertEquals(2, seenGrade.size());
        assertNull(seenGrade.get(0).value());
        assertEquals(tag("only", 7), seenGrade.get(0).remainder());
        assertNull(seenGrade.get(1).value());
        assertNull(seenGrade.get(1).remainder());
        assertEquals(0, valueOf(remOnly, GRADE));
        assertEquals(tag("g_out", 2), remOnly.remainders().get(GRADE));
    }

    /**
     * Proves the walk skips a component's merger only when every portion's value is equal and no portion carries a
     * remainder for that type; with equal values and a remainder, the merger is still called (B-114, H1).
     */
    @Test
    void equalValuesReachMergerOnlyWhenARemainderIsPresent() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);
        final AtomicInteger calls = new AtomicInteger();
        final List<MergePortion<Integer>> lastSeen = new ArrayList<>();
        mergers.register(GRADE, new Merger<Integer>() {
            @Override
            public Merged<Integer> merge(final Integer a, final long na, final Integer b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<Integer> merge(final MergeContext c, final List<MergePortion<Integer>> portions) {
                lastSeen.clear();
                lastSeen.addAll(portions);
                final int n = calls.incrementAndGet();
                return Merged.value(portions.get(0).value(), tag("out", n));
            }
        });

        final MergeResult.Joined noRem = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(5, null), 10),
                        new HeldPortion(patch(5, null), 20))));
        assertEquals(0, calls.get(), "equal values with no remainder skip the merger");
        assertEquals(5, valueOf(noRem, GRADE));
        assertTrue(noRem.remainders().isEmpty());

        final MergeResult.Joined oneRem = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(5, null), 10, Map.of(GRADE, tag("r", 1))),
                        new HeldPortion(patch(5, null), 20))));
        assertEquals(1, calls.get(), "equal values with a remainder still reach the merger");
        assertEquals(2, lastSeen.size());
        assertEquals(tag("r", 1), lastSeen.get(0).remainder());
        assertNull(lastSeen.get(1).remainder());
        assertEquals(tag("out", 1), oneRem.remainders().get(GRADE));

        final MergeResult.Joined twoRems = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(5, null), 10, Map.of(GRADE, tag("r", 1))),
                        new HeldPortion(patch(5, null), 20),
                        new HeldPortion(patch(5, null), 30, Map.of(GRADE, tag("r", 3))))));
        assertEquals(2, calls.get());
        assertEquals(3, lastSeen.size());
        assertEquals(tag("r", 1), lastSeen.get(0).remainder());
        assertNull(lastSeen.get(1).remainder());
        assertEquals(tag("r", 3), lastSeen.get(2).remainder());
        assertEquals(tag("out", 2), twoRems.remainders().get(GRADE));
    }

    /**
     * Proves the {@link MergeContext}'s side and kind reach the merger verbatim from a thread outside any server
     * thread, and that the 0.5 two-portion form passes {@link MergeKind#OTHER} with no remainder in or out (B-114, H1).
     */
    @Test
    void contextSideAndKindReachMergerFromPlainTestThread() {
        final AtomicReference<MergeContext> seen = new AtomicReference<>();
        mergers.register(GRADE, new Merger<Integer>() {
            @Override
            public Merged<Integer> merge(final Integer a, final long na, final Integer b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<Integer> merge(final MergeContext c, final List<MergePortion<Integer>> portions) {
                seen.set(c);
                return Merged.value(portions.get(0).value() + portions.get(1).value(), tag("rem", 1));
            }
        });

        mergers.merge(DataComponentMap.EMPTY, MergeContext.of(LogicalSide.SERVER, null, MergeKind.GAS), List.of(
                new HeldPortion(patch(1, null), 10),
                new HeldPortion(patch(2, null), 10)));
        assertEquals(LogicalSide.SERVER, seen.get().side());
        assertEquals(MergeKind.GAS, seen.get().kind());
        assertTrue(seen.get().registries().isEmpty());

        mergers.merge(DataComponentMap.EMPTY, MergeContext.of(LogicalSide.CLIENT, null, MergeKind.FLUID), List.of(
                new HeldPortion(patch(1, null), 10),
                new HeldPortion(patch(2, null), 10)));
        assertEquals(LogicalSide.CLIENT, seen.get().side());
        assertEquals(MergeKind.FLUID, seen.get().kind());

        final MergeResult.Joined legacy = assertInstanceOf(MergeResult.Joined.class,
                mergers.merge(DataComponentMap.EMPTY, patch(1, null), 10, patch(2, null), 10));
        assertEquals(MergeKind.OTHER, seen.get().kind());
        assertEquals(3, valueOf(legacy, GRADE));
        assertTrue(legacy.remainders().isEmpty(), "the 0.5 form returns no remainder out");
    }

    /**
     * Proves every {@link Tag} is copied on the way in and on the way out across {@link MergePortion},
     * {@link HeldPortion}, {@link Merged} and {@link MergeResult.Joined}, so mutating a caller's tag before or after a
     * merge cannot change any result (B-114, H1).
     */
    @Test
    void tagsAreCopiedInAndOutSoCallerMutationDoesNotChangeResults() {
        final CompoundTag mpTag = tag("v", 2);
        final MergePortion<Integer> mp = new MergePortion<>(1, 10, mpTag);
        mpTag.putInt("v", 999);
        assertEquals(2, ((CompoundTag) mp.remainder()).getInt("v"));
        ((CompoundTag) mp.remainder()).putInt("v", 888);
        assertEquals(2, ((CompoundTag) mp.remainder()).getInt("v"));

        final CompoundTag hpTag = tag("v", 3);
        final Map<DataComponentType<?>, Tag> hpMap = new HashMap<>();
        hpMap.put(GRADE, hpTag);
        final HeldPortion hp = new HeldPortion(patch(1, null), 10, hpMap);
        hpTag.putInt("v", 777);
        hpMap.put(MARK, tag("v", 666));
        assertEquals(1, hp.remainders().size());
        assertEquals(3, ((CompoundTag) hp.remainders().get(GRADE)).getInt("v"));
        ((CompoundTag) hp.remainders().get(GRADE)).putInt("v", 555);
        assertEquals(3, ((CompoundTag) hp.remainders().get(GRADE)).getInt("v"));

        final CompoundTag mergedTag = tag("v", 4);
        final Merged.Value<?> mv = assertInstanceOf(Merged.Value.class, Merged.value(5, mergedTag));
        final Merged.Absent<?> ma = assertInstanceOf(Merged.Absent.class, Merged.absent(mergedTag));
        mergedTag.putInt("v", 444);
        assertEquals(4, ((CompoundTag) mv.remainder()).getInt("v"));
        assertEquals(4, ((CompoundTag) ma.remainder().orElseThrow()).getInt("v"));
        ((CompoundTag) mv.remainder()).putInt("v", 333);
        ((CompoundTag) ma.remainder().orElseThrow()).putInt("v", 222);
        assertEquals(4, ((CompoundTag) mv.remainder()).getInt("v"));
        assertEquals(4, ((CompoundTag) ma.remainder().orElseThrow()).getInt("v"));

        final AtomicReference<Integer> seenIn = new AtomicReference<>();
        mergers.register(GRADE, new Merger<Integer>() {
            @Override
            public Merged<Integer> merge(final Integer a, final long na, final Integer b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<Integer> merge(final MergeContext c, final List<MergePortion<Integer>> portions) {
                seenIn.set(((CompoundTag) portions.get(0).remainder()).getInt("v"));
                final CompoundTag produced = tag("v", 42);
                final Merged<Integer> answer = Merged.value(7, produced);
                produced.putInt("v", -1);
                return answer;
            }
        });

        final CompoundTag callerTag = tag("v", 11);
        final HeldPortion p0 = new HeldPortion(patch(1, null), 10, Map.of(GRADE, callerTag));
        callerTag.putInt("v", 1000);
        final MergeResult.Joined j = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, MergeContext.of(LogicalSide.SERVER, null, MergeKind.OTHER),
                List.of(p0, new HeldPortion(patch(2, null), 10))));
        assertEquals(11, seenIn.get());
        assertEquals(42, ((CompoundTag) j.remainders().get(GRADE)).getInt("v"));
        ((CompoundTag) j.remainders().get(GRADE)).putInt("v", 123);
        assertEquals(42, ((CompoundTag) j.remainders().get(GRADE)).getInt("v"));
        assertThrows(UnsupportedOperationException.class, () -> j.remainders().put(MARK, tag("v", 1)));
    }

    /**
     * Proves fewer than two portions, a null element, and a negative amount are refused with
     * {@link IllegalArgumentException}, while an amount of zero is accepted (B-114, H1).
     */
    @Test
    void refusalsForBadPortionsAndNegativeAmounts() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.OTHER);
        final Merger<Integer> m = (a, na, b, nb) -> Merged.absent();

        assertThrows(IllegalArgumentException.class, () -> new MergePortion<Integer>(1, -1));
        assertThrows(IllegalArgumentException.class, () -> new MergePortion<Integer>(1, -1, tag("r", 1)));
        assertEquals(0, new MergePortion<Integer>(1, 0).amount());

        assertThrows(IllegalArgumentException.class, () -> new HeldPortion(DataComponentPatch.EMPTY, -1));
        assertThrows(IllegalArgumentException.class, () -> new HeldPortion(DataComponentPatch.EMPTY, -1, Map.of()));
        assertEquals(0, new HeldPortion(DataComponentPatch.EMPTY, 0).amount());

        assertThrows(IllegalArgumentException.class, () -> m.merge(ctx, null));
        assertThrows(IllegalArgumentException.class, () -> m.merge(ctx, List.of()));
        assertThrows(IllegalArgumentException.class, () -> m.merge(ctx, List.of(new MergePortion<Integer>(1, 1))));
        assertThrows(IllegalArgumentException.class, () -> m.merge(ctx, Arrays.asList(new MergePortion<Integer>(1, 1), null)));
        assertThrows(IllegalArgumentException.class, () -> m.merge(ctx, Arrays.asList(null, new MergePortion<Integer>(1, 1))));

        assertThrows(IllegalArgumentException.class, () -> mergers.merge(DataComponentMap.EMPTY, ctx, null));
        assertThrows(IllegalArgumentException.class, () -> mergers.merge(DataComponentMap.EMPTY, ctx, List.of()));
        assertThrows(IllegalArgumentException.class, () -> mergers.merge(DataComponentMap.EMPTY, ctx, List.of(new HeldPortion(DataComponentPatch.EMPTY, 1))));
        assertThrows(IllegalArgumentException.class, () -> mergers.merge(DataComponentMap.EMPTY, ctx, Arrays.asList(new HeldPortion(DataComponentPatch.EMPTY, 1), null)));
        assertThrows(IllegalArgumentException.class, () -> mergers.merge(DataComponentMap.EMPTY, ctx, Arrays.asList(null, new HeldPortion(DataComponentPatch.EMPTY, 1))));
    }

    /**
     * Proves {@link Merged.Absent} is no longer one shared instance, carries an optional remainder tag, and that the
     * one-argument constructors on {@link Merged.Value} and {@link MergeResult.Joined} stay compatible (B-114, H1).
     */
    @Test
    void absentIsNotOneSharedInstanceAndCarriesOptionalRemainder() {
        final Merged<Integer> a1 = Merged.absent();
        final Merged<Integer> a2 = Merged.absent();
        assertNotSame(a1, a2, "Merged.absent() is no longer one shared instance");
        assertEquals(a1, a2);
        final Merged.Absent<?> a1Typed = assertInstanceOf(Merged.Absent.class, a1);
        assertTrue(a1Typed.remainder().isEmpty());
        assertEquals(a1, Merged.absent(null));

        final CompoundTag t = tag("k", 5);
        final Merged<Integer> a3 = Merged.absent(t);
        final Merged.Absent<?> a3Typed = assertInstanceOf(Merged.Absent.class, a3);
        assertEquals(Optional.of(t), a3Typed.remainder());
        assertNotEquals(a1, a3);
        assertEquals(a3, Merged.absent(tag("k", 5)));

        final Merged.Value<Integer> v = new Merged.Value<>(5);
        assertEquals(5, v.value());
        assertNull(v.remainder());
        final MergeResult.Joined j = new MergeResult.Joined(DataComponentPatch.EMPTY);
        assertTrue(j.remainders().isEmpty());
    }

    /**
     * Proves that when a component has no merger registered, equal values on every portion, and a remainder on some
     * portion, the merge joins, keeps the component's value and returns no remainder for that type (while keeping
     * registered mergers' remainders, and still refusing differing values with no merger) (B-114, H1).
     */
    @Test
    void remainderForComponentWithNoMergerIsDroppedWhenValuesAreEqual() {
        final MergeContext ctx = MergeContext.of(LogicalSide.SERVER, null, MergeKind.FLUID);

        final MergeResult.Joined equalWithRem = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(null, "x"), 10, Map.of(MARK, tag("r", 1))),
                        new HeldPortion(patch(null, "x"), 20))));
        assertEquals("x", valueOf(equalWithRem, MARK));
        assertTrue(equalWithRem.remainders().isEmpty(), "a remainder for a component with no merger is dropped");

        final MergeResult.Joined absentWithRem = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(DataComponentPatch.EMPTY, 10, Map.of(MARK, tag("r", 2))),
                        new HeldPortion(DataComponentPatch.EMPTY, 20))));
        assertNull(valueOf(absentWithRem, MARK));
        assertTrue(absentWithRem.remainders().isEmpty(), "an unregistered remainder-only key is also dropped");

        final MergeResult.Refused differingWithRem = assertInstanceOf(MergeResult.Refused.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(null, "x"), 10, Map.of(MARK, tag("r", 3))),
                        new HeldPortion(patch(null, "y"), 20))));
        assertSame(MARK, differingWithRem.type());

        mergers.register(GRADE, new Merger<Integer>() {
            @Override
            public Merged<Integer> merge(final Integer a, final long na, final Integer b, final long nb) {
                throw new AssertionError("many-portion form must be called");
            }

            @Override
            public Merged<Integer> merge(final MergeContext c, final List<MergePortion<Integer>> portions) {
                return Merged.value(portions.get(0).value() + portions.get(1).value(), tag("g", 9));
            }
        });
        final MergeResult.Joined mixed = assertInstanceOf(MergeResult.Joined.class, mergers.merge(
                DataComponentMap.EMPTY, ctx, List.of(
                        new HeldPortion(patch(1, "x"), 10, Map.of(MARK, tag("r", 4))),
                        new HeldPortion(patch(2, "x"), 20))));
        assertEquals(3, valueOf(mixed, GRADE));
        assertEquals("x", valueOf(mixed, MARK));
        assertEquals(1, mixed.remainders().size());
        assertEquals(tag("g", 9), mixed.remainders().get(GRADE));
        assertNull(mixed.remainders().get(MARK));
    }
}
