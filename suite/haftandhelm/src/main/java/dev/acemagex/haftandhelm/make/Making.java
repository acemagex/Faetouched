package dev.acemagex.haftandhelm.make;

import dev.acemagex.haftandhelm.data.Build;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.wear.PartWear;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import dev.acemagex.heddle.api.StackPart;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What becomes of stacks as pieces are put together and taken apart. It knows no bench and no player, and loses nothing: each
 * piece's wear goes with it, and all else the tool bore (its name, its enchantments) goes with the piece at the build's first
 * place, to be the tool's again when that piece is next in one.
 */
public final class Making {

    private final Wearing wearing;
    private final Supplier<DataComponentType<DataComponentPatch>> bore;
    private final Supplier<DataComponentType<DataComponentPatch>> given;
    private final Supplier<DataComponentType<List<ResourceLocation>>> off;

    /**
     * @param bore the component a piece keeps the rest of its last tool in
     * @param given the component a tool keeps in what its build gave it, so that what is otherwise by now is known for the player's doing
     * @param off the component a tool, and the piece that bears the rest of it, keep in what a player took off of that, so that no build gives it anew
     */
    public Making(final Wearing wearing, final Supplier<DataComponentType<DataComponentPatch>> bore, final Supplier<DataComponentType<DataComponentPatch>> given,
            final Supplier<DataComponentType<List<ResourceLocation>>> off) {
        this.wearing = wearing;
        this.bore = bore;
        this.given = given;
        this.off = off;
    }

    // ---- what loose pieces are ----

    /** What putting one more piece to some would come to. */
    public sealed interface Join {
        /** @param pieces all of them, loose or as the tool they are now */
        record Fits(List<ItemStack> pieces) implements Join { }

        /** There is a piece at its place already. */
        record Taken(String place) implements Join { }

        /** No build has it together with the others, or it is no piece. */
        record Nothing() implements Join { }
    }

    /** Its piece file. A tool that was put together is no piece itself, whatever its item is: tools within tools would grow past what the game can read back. */
    private Optional<Piece> piece(final Catalog catalog, final ItemStack stack) {
        return wearing.madeOf(stack).isEmpty() ? catalog.pieceOf(stack) : Optional.empty();
    }

    /** The shape at each place, or nothing where one is no piece or two are of one place. */
    private Optional<Map<String, String>> shapes(final Catalog catalog, final List<ItemStack> pieces) {
        final Map<String, String> out = new LinkedHashMap<>();
        for (final ItemStack stack : pieces) {
            final Piece piece = piece(catalog, stack).orElse(null);
            if (piece == null || out.put(piece.place(), piece.shape()) != null) return Optional.empty();
        }
        return Optional.of(out);
    }

    /** What these could still become, or are: the builds that have a place for all of them. */
    public List<Build> builds(final Catalog catalog, final List<ItemStack> pieces, final Build.Fit fit) {
        return shapes(catalog, pieces).map(now -> catalog.builds().values().stream().filter(b -> b.fit(now) == fit).toList()).orElse(List.of());
    }

    /** What the loose pieces lack to be that build, by place. */
    public List<String> lacks(final Catalog catalog, final List<ItemStack> pieces, final Build build) {
        return shapes(catalog, pieces).map(build::lacks).orElse(List.of());
    }

    /** What would go at that place of any of these builds: one item of each piece file that fits there, then the rest of them. */
    public List<ItemStack> fitting(final Catalog catalog, final List<Build> builds, final String place) {
        final List<List<ItemStack>> all = catalog.pieces().values().stream().filter(p -> p.place().equals(place) && builds.stream().anyMatch(b -> b.takes(place, p.shape())))
                .map(p -> p.items().all().stream().map(ItemStack::new).filter(s -> catalog.pieceOf(s).filter(its -> its == p).isPresent()).toList()).toList();
        return Stream.concat(all.stream().flatMap(items -> items.stream().limit(1)), all.stream().flatMap(items -> items.stream().skip(1))).toList();
    }

    // ---- together ----

    /**
     * @param lying a tool, or loose pieces; neither is changed
     * @param piece one of what is held; a copy of it goes in
     */
    public Join join(final Catalog catalog, final List<ItemStack> lying, final ItemStack piece) {
        final Piece file = piece(catalog, piece).orElse(null);
        if (file == null || lying.stream().anyMatch(s -> wearing.madeOf(s).unread())) return new Join.Nothing();
        final List<ItemStack> all = new ArrayList<>(loose(catalog, lying));
        if (all.stream().anyMatch(s -> piece(catalog, s).filter(p -> p.place().equals(file.place())).isPresent())) return new Join.Taken(file.place());
        all.add(piece.copyWithCount(1));
        if (builds(catalog, all, Build.Fit.WHOLE).isEmpty() && builds(catalog, all, Build.Fit.BEGUN).isEmpty()) return new Join.Nothing();
        return new Join.Fits(settled(catalog, all));
    }

    /** These loose pieces as they lie: the tool that they are now, or themselves. */
    public List<ItemStack> settled(final Catalog catalog, final List<ItemStack> pieces) {
        final List<Build> whole = builds(catalog, pieces, Build.Fit.WHOLE);
        return whole.isEmpty() ? pieces : List.of(together(catalog, whole.getFirst(), pieces));
    }

    private ItemStack together(final Catalog catalog, final Build build, final List<ItemStack> pieces) {
        final ItemStack tool = new ItemStack(BuiltInRegistries.ITEM.get(build.makes()));
        final Map<String, ItemStack> at = new LinkedHashMap<>();
        for (final ItemStack stack : pieces) at.put(catalog.pieceOf(stack).orElseThrow().place(), stack.copy());
        final Optional<ItemStack> last = build.places().stream().map(at::get).filter(s -> s != null && bears(s)).findFirst();
        final List<ResourceLocation> without = last.map(s -> s.remove(off.get())).orElse(List.of());
        final DataComponentPatch gives = build.components().forget(type -> without.contains(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type)));
        tool.applyComponents(gives);
        tool.set(given.get(), gives);
        if (!without.isEmpty()) tool.set(off.get(), without);
        last.map(s -> s.remove(bore.get())).ifPresent(tool::applyComponents);

        Wear wear = wearing.wearOf(tool);
        final Set<String> had = new HashSet<>();
        final List<MadeOf.In> in = new ArrayList<>();
        for (final String place : build.places()) {
            final ItemStack stack = at.get(place);
            if (stack == null) continue;
            wear = swapped(wear, stack, catalog, had);
            in.add(new MadeOf.In(place, stack));
        }
        wearing.setWear(tool, wear);
        wearing.setMadeOf(tool, MadeOf.of(in));
        return tool;
    }

    /**
     * The wear of the parts a piece brings changes sides: on its way in it becomes the tool's, on its way out the piece's again.
     * What the other side had there waits in its stead, so a wrap with a finish of its own leaves the tool's as it was.
     *
     * @param had the parts that an earlier piece brought, whose wear is that one's; this one's join them
     * @return the tool's wear then; the piece's is set on it
     */
    private Wear swapped(final Wear tool, final ItemStack piece, final Catalog catalog, final Set<String> had) {
        Wear left = tool;
        Wear own = wearing.wearOf(piece);
        for (final String part : catalog.pieceOf(piece).map(p -> p.parts().keySet()).orElse(Set.of())) {
            if (!had.add(part)) continue;
            final PartWear goes = own.part(part);
            own = own.with(part, left.part(part));
            left = left.with(part, goes);
        }
        wearing.setWear(piece, own);
        return left;
    }

    // ---- apart ----

    private List<ItemStack> loose(final Catalog catalog, final List<ItemStack> lying) {
        return lying.size() == 1 ? apart(catalog, lying.getFirst()) : lying;
    }

    /** A tool's pieces, in its build's order, each as it is now; a stack that was never put together, by itself. */
    public List<ItemStack> apart(final Catalog catalog, final ItemStack tool) {
        final MadeOf made = wearing.madeOf(tool);
        if (made.isEmpty() || made.unread()) return List.of(tool);
        Wear wear = wearing.wearOf(tool);
        final List<ItemStack> out = new ArrayList<>();
        final Set<String> had = new HashSet<>();
        for (final MadeOf.In in : made.pieces()) {
            final ItemStack stack = in.stack().copy();
            wear = swapped(wear, stack, catalog, had);
            out.add(stack);
        }
        final ItemStack rest = tool.copy();
        wearing.setMadeOf(rest, MadeOf.NONE);
        wearing.setWear(rest, wear);
        // one from a loot table or a command does not say: then what is as its build has it now is the build's, and nothing was taken off
        final DataComponentPatch gave = rest.remove(given.get());
        final Set<ResourceLocation> without = new TreeSet<>(Objects.requireNonNullElse(rest.remove(off.get()), List.of()));
        final Stream<DataComponentPatch> its = gave != null ? Stream.of(gave) : builds(catalog, out, Build.Fit.WHOLE).stream().map(Build::components);
        its.flatMap(c -> c.entrySet().stream()).forEach(e -> {
            // what was put in its stead since is the player's, and goes along
            if (Objects.equals(rest.get(e.getKey()), e.getValue().orElse(null))) asNew(rest, e.getKey());
            // and so does that it was taken off: a stack does not say so by itself, and the next tool would have it again
            else if (gave != null && rest.getComponentsPatch().get(e.getKey()) == null) without.add(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(e.getKey()));
        });
        final DataComponentPatch bears = rest.getComponentsPatch();
        if (!bears.isEmpty()) out.getFirst().set(bore.get(), bears);
        if (!without.isEmpty()) out.getFirst().set(off.get(), List.copyOf(without));
        return out;
    }

    /** As Heddle asks for them: the place each has, and the piece as it would come out. */
    public List<StackPart> parts(final ItemStack tool) {
        final MadeOf made = wearing.madeOf(tool);
        if (made.isEmpty() || made.unread()) return List.of();
        final List<ItemStack> out = apart(wearing.here(), tool);
        return IntStream.range(0, out.size()).mapToObj(i -> new StackPart(made.pieces().get(i).place(), out.get(i))).toList();
    }

    private static <T> void asNew(final ItemStack stack, final DataComponentType<T> type) {
        stack.set(type, stack.getPrototype().get(type));
    }

    /** What that would knock out of a tool, and what would be left of it: nothing out when it is no such tool, or all in it holds. */
    public record Knocked(List<ItemStack> out, List<ItemStack> left) { }

    public Knocked knocked(final Catalog catalog, final List<ItemStack> lying, final ItemStack with) {
        final List<ItemStack> out = new ArrayList<>();
        final List<ItemStack> left = new ArrayList<>();
        if (lying.size() == 1 && !wearing.madeOf(lying.getFirst()).isEmpty()) {
            for (final ItemStack piece : apart(catalog, lying.getFirst())) {
                (catalog.pieceOf(piece).flatMap(Piece::outWith).filter(m -> m.test(with)).isPresent() ? out : left).add(piece);
            }
        }
        return new Knocked(out, settled(catalog, left));
    }

    /** Whether a loose piece still bears what its last tool did. */
    public boolean bears(final ItemStack piece) {
        return piece.has(bore.get()) || piece.has(off.get());
    }
}
