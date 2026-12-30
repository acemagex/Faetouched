package dev.acemagex.handandhearth.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.rules.Batch;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * What a process takes of a vessel, all of it together: so much of each thing and of a fluid, once over, and no more than so
 * many times over.
 *
 * @param bath whether the fluid is a bath the things lie in: the same amount however many times over they are there
 */
public record Mix<I>(List<Some<I>> items, Optional<Some<ResourceLocation>> fluid, boolean bath, int most) {

    /** So much of one kind of thing. */
    public record Some<T>(What<T> what, int amount) { }

    /** So much of one thing as it is in a vessel. */
    public record There<T>(T is, Predicate<ResourceLocation> inTag, int amount) { }

    /** The things of one batch, and the stacks a vessel holds. */
    public static final int KINDS = 8;
    static final int STACK = 64;
    /** A thousand buckets. */
    static final int POURED = 1_000_000;

    /** A fluid as a file has it. */
    private record Poured(Some<ResourceLocation> some, boolean once) { }

    static <I> Codec<Mix<I>> codec(final Codec<I> items) {
        final Codec<Some<I>> thing = Strict.object(RecordCodecBuilder.<Some<I>>create(i -> i.group(
                Strict.field("item", What.codec(items)).forGetter(Some::what),
                Strict.field("count", Strict.whole(1, STACK), 1L).forGetter(s -> (long) s.amount())
        ).apply(i, (what, count) -> new Some<>(what, count.intValue()))), "item", "count");
        final Codec<Poured> poured = Strict.object(RecordCodecBuilder.<Poured>create(i -> i.group(
                Strict.field("fluid", What.codec(ResourceLocation.CODEC)).forGetter(p -> p.some().what()),
                Strict.field("amount", Strict.whole(1, POURED)).forGetter(p -> (long) p.some().amount()),
                Strict.field("once", Codec.BOOL, false).forGetter(Poured::once)
        ).apply(i, (what, amount, once) -> new Poured(new Some<>(what, amount.intValue()), once))), "fluid", "amount", "once");
        return Strict.object(RecordCodecBuilder.<Mix<I>>create(i -> i.group(
                Strict.field("items", Strict.list(thing, 1, KINDS), List.of()).forGetter(Mix::items),
                Strict.optional("fluid", poured).forGetter(m -> m.fluid().map(f -> new Poured(f, m.bath()))),
                Strict.field("most", Strict.whole(1, STACK), 1L).forGetter(m -> (long) m.most())
        ).apply(i, (things, fluid, most) -> new Mix<>(things, fluid.map(Poured::some), fluid.filter(Poured::once).isPresent(), most.intValue()))), "items", "fluid", "most").validate(m -> {
            if (m.items().isEmpty() && m.fluid().isEmpty()) return DataResult.error(() -> "a batch takes \"items\", a \"fluid\" or both");
            if (m.items().isEmpty() && m.bath()) return DataResult.error(() -> "fluid: once: with no \"items\" in it nothing says how many times over it is there");
            return m.items().stream().map(Some::what).distinct().count() == m.items().size() ? DataResult.success(m) : DataResult.error(() -> "items: one of them is named twice");
        });
    }

    public Mix {
        items = List.copyOf(items);
    }

    private Batch batch() {
        final OptionalLong in = bath ? OptionalLong.of(fluid.orElseThrow().amount()) : OptionalLong.empty();
        return new Batch(Stream.concat(items.stream(), bath ? Stream.empty() : fluid.stream()).map(s -> (long) s.amount()).toList(), most, in);
    }

    /** How much of its fluid it takes at most. */
    long wet() {
        return fluid.map(f -> (long) f.amount() * (bath ? 1 : most)).orElse(0L);
    }

    /** How much of its bath is there. What is no bath of its own is one of the lots. */
    private long in(final Optional<There<ResourceLocation>> poured) {
        return bath ? poured.filter(this::pours).map(There::amount).orElse(0) : 0;
    }

    /** How many times over all this together is the batch; 0 if it is not. */
    public int times(final List<There<I>> things, final Optional<There<ResourceLocation>> poured) {
        return batch().times(lots(things, poured), in(poured));
    }

    /** Whether all this together is a part of the batch, so many times over as it may be. */
    public boolean room(final List<There<I>> things, final Optional<There<ResourceLocation>> poured) {
        return batch().room(lots(things, poured), in(poured));
    }

    private List<Batch.Lot> lots(final List<There<I>> things, final Optional<There<ResourceLocation>> poured) {
        final List<Batch.Lot> out = new ArrayList<>();
        for (final There<I> t : things) {
            int does = 0;
            for (int k = 0; k < items.size(); k++) if (does(items.get(k), t)) does |= 1 << k;
            out.add(new Batch.Lot(t.amount(), does));
        }
        // another fluid than the bath is one that nothing here has a use for
        poured.filter(t -> !bath || !pours(t)).ifPresent(t -> out.add(new Batch.Lot(t.amount(), pours(t) ? 1 << items.size() : 0)));
        return out;
    }

    private static <T> boolean does(final Some<T> some, final There<T> there) {
        return some.what().by(there.is(), there.inTag());
    }

    /** Whether it has any use for this thing. */
    public boolean wants(final There<I> thing) {
        return items.stream().anyMatch(s -> does(s, thing));
    }

    /** Whether it has any use for this fluid. */
    public boolean pours(final There<ResourceLocation> poured) {
        return fluid.filter(s -> does(s, poured)).isPresent();
    }

    /** How many of its things are named by a tag. */
    int tags() {
        return (int) Stream.concat(items.stream().map(Some::what), fluid.stream().map(Some::what)).filter(w -> !w.one()).count();
    }

    /** How much there is of it once over, things and thousandths of a bucket alike: only for telling a large one from a small one. */
    long size() {
        return Stream.concat(items.stream(), fluid.stream()).mapToLong(Some::amount).sum();
    }

    /** Whether the other takes the very same, in whatever order it says so. */
    boolean same(final Mix<I> other) {
        return Set.copyOf(items).equals(Set.copyOf(other.items)) && fluid.equals(other.fluid) && bath == other.bath;
    }
}
