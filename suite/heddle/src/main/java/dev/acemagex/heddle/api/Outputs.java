package dev.acemagex.heddle.api;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * The stacks about to be given, shared by {@link Outcome#apply} and {@link MadeEvent}.
 *
 * <p>Both lists are fixed in size: a holder may change a stack, or replace the one at an index with
 * {@code set}, but never add or remove one ({@code add} and {@code remove} throw). So a poster that maps its outputs
 * to slots (a machine's output slots, a crafting result) can always hand them back in the same order and number.
 *
 * <p>Since 0.4.0 outputs may also hold <b>named slots</b> beside the positional lists (the offspring, a machine's
 * {@code product}), fixed in their names as the lists are in size: a holder may replace the stack in a named slot, never
 * add or remove a name. An outcome focused on a subject ({@code "subject": "<name>"}) is handed {@link #focus(String)}, a
 * view of that one slot. Outputs made with {@link #of}, {@link #ofItems} or {@link #none} have no named slots.
 */
public final class Outputs {

    private static final Outputs NONE = new Outputs(List.of(), List.of(), Map.of());

    private final List<ItemStack> items;
    private final List<FluidStack> fluids;
    /** Named slots: each value an ItemStack or a FluidStack; the keys never change, only the values. */
    private final Map<String, Object> named;

    private Outputs(final List<ItemStack> items, final List<FluidStack> fluids, final Map<String, Object> named) {
        this.items = items;
        this.fluids = fluids;
        this.named = named;
    }

    /** No stacks: for an outcome that acts only on the world. */
    public static Outputs none() {
        return NONE;
    }

    /** Outputs holding these stacks, in this order. The lists are copied; the stacks themselves are not. */
    public static Outputs of(final List<ItemStack> items, final List<FluidStack> fluids) {
        return new Outputs(fixedCopy(items, ItemStack[]::new), fixedCopy(fluids, FluidStack[]::new), Map.of());
    }

    /** Outputs holding these item stacks and no fluids. */
    public static Outputs ofItems(final List<ItemStack> items) {
        return of(items, List.of());
    }

    /** A builder for outputs with named slots as well as positional stacks. Since 0.4.0. */
    public static Builder builder() {
        return new Builder();
    }

    /** The item stacks: fixed in size, {@code set} allowed. */
    public List<ItemStack> items() {
        return items;
    }

    /** The fluid stacks: fixed in size, {@code set} allowed. */
    public List<FluidStack> fluids() {
        return fluids;
    }

    /** The stack in a named item slot, or empty when there is no item slot by that name. Since 0.4.0. */
    public Optional<ItemStack> item(final String name) {
        return named.get(name) instanceof final ItemStack s ? Optional.of(s) : Optional.empty();
    }

    /** The stack in a named fluid slot, or empty when there is no fluid slot by that name. Since 0.4.0. */
    public Optional<FluidStack> fluid(final String name) {
        return named.get(name) instanceof final FluidStack s ? Optional.of(s) : Optional.empty();
    }

    /** Replaces the stack in a named item slot. Throws for a name that is no item slot (names never grow). Since 0.4.0. */
    public void setItem(final String name, final ItemStack stack) {
        if (!(named.get(name) instanceof ItemStack)) throw new IllegalArgumentException("no named item slot \"" + name + "\" (outputs have " + named.keySet() + ")");
        named.put(name, Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
    }

    /** Replaces the stack in a named fluid slot. Throws for a name that is no fluid slot. Since 0.4.0. */
    public void setFluid(final String name, final FluidStack stack) {
        if (!(named.get(name) instanceof FluidStack)) throw new IllegalArgumentException("no named fluid slot \"" + name + "\" (outputs have " + named.keySet() + ")");
        named.put(name, Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
    }

    /** Every named slot, items and fluids, in the order they were given. Since 0.4.0. */
    public Set<String> names() {
        return Collections.unmodifiableSet(named.keySet());
    }

    /**
     * The outputs an outcome focused on {@code name} is handed: its positional lists are that one named slot (one item,
     * or one fluid), written through to it; empty when there is no slot by that name, so an outcome focused on an input
     * (a subject with no slot) or an entity writes no stack. Every named slot stays reachable by name, shared with these
     * outputs, so an outcome nested inside may focus on another slot. Since 0.4.0.
     */
    public Outputs focus(final String name) {
        final Object s = named.get(name);
        if (s instanceof ItemStack) return new Outputs(new SlotView<>(this, name, ItemStack.class), List.of(), named);
        if (s instanceof FluidStack) return new Outputs(List.of(), new SlotView<>(this, name, FluidStack.class), named);
        return named.isEmpty() ? NONE : new Outputs(List.of(), List.of(), named);
    }

    /** The current stack in a named slot (an ItemStack or a FluidStack), or null; for {@link RuleContext#focus(String, Outputs)}. */
    @Nullable
    Object slot(final String name) {
        return named.get(name);
    }

    private static <T> List<T> fixedCopy(final List<T> source, final java.util.function.IntFunction<T[]> array) {
        Objects.requireNonNull(source, "list");
        if (source.isEmpty()) return Collections.emptyList();
        final T[] copy = source.toArray(array.apply(0));
        for (final T t : copy) Objects.requireNonNull(t, "an output stack is null (use an empty stack)");
        return Arrays.asList(copy);
    }

    @Override
    public String toString() {
        return "Outputs[items=" + items + ", fluids=" + fluids + (named.isEmpty() ? "" : ", named=" + named) + "]";
    }

    /** A one-element list backed by a named slot: {@code set(0, ...)} writes the slot; size is fixed at 1. */
    private static final class SlotView<T> extends AbstractList<T> {
        private final Outputs owner;
        private final String name;
        private final Class<T> type;

        SlotView(final Outputs owner, final String name, final Class<T> type) {
            this.owner = owner;
            this.name = name;
            this.type = type;
        }

        @Override
        public T get(final int index) {
            Objects.checkIndex(index, 1);
            return type.cast(owner.named.get(name));
        }

        @Override
        public T set(final int index, final T element) {
            Objects.checkIndex(index, 1);
            final T before = get(0);
            owner.named.put(name, type.cast(Objects.requireNonNull(element, "an output stack is null (use an empty stack)")));
            return before;
        }

        @Override
        public int size() {
            return 1;
        }
    }

    /**
     * Builds {@link Outputs}: positional stacks in the order given, named slots by name. A name is one slot, an item or
     * a fluid, not both; names follow the rule for subjects' names ({@link Subject#isValidName}). Since 0.4.0.
     */
    public static final class Builder {
        private final List<ItemStack> items = new ArrayList<>();
        private final List<FluidStack> fluids = new ArrayList<>();
        private final Map<String, Object> named = new LinkedHashMap<>();

        private Builder() {
        }

        /** A positional item stack (not copied, as in {@link #of}). */
        public Builder item(final ItemStack stack) {
            items.add(Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
            return this;
        }

        /** A positional fluid stack (not copied). */
        public Builder fluid(final FluidStack stack) {
            fluids.add(Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
            return this;
        }

        /** A named item slot (the stack not copied). Refuses a bad name or a name already given. */
        public Builder item(final String name, final ItemStack stack) {
            return named(name, Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
        }

        /** A named fluid slot (the stack not copied). Refuses a bad name or a name already given. */
        public Builder fluid(final String name, final FluidStack stack) {
            return named(name, Objects.requireNonNull(stack, "an output stack is null (use an empty stack)"));
        }

        private Builder named(final String name, final Object stack) {
            if (!Subject.isValidName(name)) throw new IllegalArgumentException("a slot's name is 1 to 64 characters of a-z, 0-9 and _, not \"" + name + "\"");
            if (named.containsKey(name)) throw new IllegalArgumentException("the slot \"" + name + "\" is given twice");
            named.put(name, stack);
            return this;
        }

        public Outputs build() {
            if (items.isEmpty() && fluids.isEmpty() && named.isEmpty()) return NONE;
            return new Outputs(fixedCopy(items, ItemStack[]::new), fixedCopy(fluids, FluidStack[]::new), new LinkedHashMap<>(named));
        }
    }
}
