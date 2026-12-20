package dev.acemagex.heddle.merge;

import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.heddle.api.MergeResult;
import dev.acemagex.heddle.api.Merged;
import dev.acemagex.heddle.api.Merger;
import dev.acemagex.heddle.api.Mergers;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Heddle's {@link Mergers}: the walk over carriers' components and remainders, and the registered mergers. */
public final class MergersImpl implements Mergers {

    private final Map<DataComponentType<?>, Merger<?>> mergers = new ConcurrentHashMap<>();
    private volatile boolean fixed;
    /** How a component type is named in messages: its registry ID (tests, with no registries, pass their own). */
    private final Function<DataComponentType<?>, String> namer;
    /** Default context for the 0.5 two-portion forms (calling thread's side in game; SERVER without registries in tests). */
    private final Function<MergeKind, MergeContext> defaultContext;

    public MergersImpl() {
        this(type -> String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type)), MergersImpl::threadContext);
    }

    public MergersImpl(final Function<DataComponentType<?>, String> namer) {
        this(namer, kind -> MergeContext.of(LogicalSide.SERVER, null, kind));
    }

    public MergersImpl(final Function<DataComponentType<?>, String> namer, final Function<MergeKind, MergeContext> defaultContext) {
        this.namer = Objects.requireNonNull(namer, "namer");
        this.defaultContext = Objects.requireNonNull(defaultContext, "defaultContext");
    }

    private static MergeContext threadContext(final MergeKind kind) {
        final boolean client = FMLEnvironment.dist != null && FMLEnvironment.dist.isClient() && EffectiveSide.get().isClient();
        final LogicalSide side = client ? LogicalSide.CLIENT : LogicalSide.SERVER;
        HolderLookup.Provider registries = null;
        if (!client) {
            final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) registries = server.registryAccess();
        }
        return MergeContext.of(side, registries, kind);
    }

    /** Registers the one merger for a component type. Throws on a second, and once fixed. */
    public synchronized <T> void register(final DataComponentType<T> type, final Merger<T> merger) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(merger, "merger");
        if (fixed) throw new IllegalStateException("Heddle: a merger was registered after RegisterHeddleEvent");
        if (mergers.containsKey(type)) throw new IllegalStateException("Heddle: a merger is already registered for the component type " + namer.apply(type));
        mergers.put(type, merger);
    }

    public void fix() {
        fixed = true;
    }

    public int count() {
        return mergers.size();
    }

    @Override
    public boolean hasMerger(final DataComponentType<?> type) {
        return mergers.containsKey(type);
    }

    @Override
    public MergeResult merge(final DataComponentMap prototype, final DataComponentPatch a, final long amountA, final DataComponentPatch b, final long amountB) {
        final MergeResult r = merge(prototype, defaultContext.apply(MergeKind.OTHER),
                List.of(new HeldPortion(a, amountA), new HeldPortion(b, amountB)));
        return r instanceof MergeResult.Joined j ? new MergeResult.Joined(j.patch()) : r;
    }

    @Override
    public MergeResult merge(final DataComponentMap prototype, final MergeContext ctx, final List<HeldPortion> portions) {
        Objects.requireNonNull(prototype, "prototype");
        Objects.requireNonNull(ctx, "ctx");
        if (portions == null || portions.size() < 2) {
            throw new IllegalArgumentException("merge requires at least two portions, not " + (portions == null ? "null" : portions.size()));
        }
        for (int i = 0; i < portions.size(); i++) {
            if (portions.get(i) == null) {
                throw new IllegalArgumentException("portion at index " + i + " is null");
            }
        }
        final int n = portions.size();
        final List<PatchedDataComponentMap> maps = new ArrayList<>(n);
        final List<Map<DataComponentType<?>, Tag>> remainderMaps = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            final HeldPortion p = portions.get(i);
            maps.add(PatchedDataComponentMap.fromPatch(prototype, p.patch()));
            remainderMaps.add(p.remainders());
        }
        final PatchedDataComponentMap out = PatchedDataComponentMap.fromPatch(prototype, portions.get(0).patch());
        final Map<DataComponentType<?>, Tag> outRemainders = new LinkedHashMap<>();
        final Set<DataComponentType<?>> types = new LinkedHashSet<>();
        for (final PatchedDataComponentMap m : maps) types.addAll(m.keySet());
        for (final Map<DataComponentType<?>, Tag> r : remainderMaps) types.addAll(r.keySet());
        for (final DataComponentType<?> type : types) {
            final MergeResult.Refused refused = mergeOne(type, ctx, portions, maps, remainderMaps, out, outRemainders);
            if (refused != null) return refused;
        }
        return new MergeResult.Joined(out.asPatch(), outRemainders);
    }

    /**
     * One component: skipped only when every portion's value is equal and no portion carries a remainder for it;
     * otherwise handed to its merger with each portion's value and remainder, in order. Null when it joined.
     */
    private <T> MergeResult.Refused mergeOne(final DataComponentType<T> type, final MergeContext ctx,
            final List<HeldPortion> portions, final List<PatchedDataComponentMap> maps,
            final List<Map<DataComponentType<?>, Tag>> remainderMaps,
            final PatchedDataComponentMap out, final Map<DataComponentType<?>, Tag> outRemainders) {
        final T first = maps.get(0).get(type);
        boolean allEqual = true;
        for (int i = 1; i < maps.size(); i++) {
            if (!Objects.equals(first, maps.get(i).get(type))) {
                allEqual = false;
                break;
            }
        }
        boolean hasRemainder = false;
        for (final Map<DataComponentType<?>, Tag> r : remainderMaps) {
            if (r.containsKey(type)) {
                hasRemainder = true;
                break;
            }
        }
        if (allEqual && !hasRemainder) return null;
        @SuppressWarnings("unchecked")
        final Merger<T> merger = (Merger<T>) mergers.get(type);
        if (merger == null) {
            if (allEqual) return null;
            return new MergeResult.Refused(type, Component.translatableWithFallback("heddle.merge.no_merger",
                    "The two differ in %s, and no merger is registered for it", namer.apply(type)));
        }
        final List<MergePortion<T>> componentPortions = new ArrayList<>(portions.size());
        for (int i = 0; i < portions.size(); i++) {
            componentPortions.add(new MergePortion<>(maps.get(i).get(type), portions.get(i).amount(), remainderMaps.get(i).get(type)));
        }
        final Merged<T> m;
        try {
            m = merger.merge(ctx, List.copyOf(componentPortions));
        } catch (final RuntimeException e) {
            return new MergeResult.Refused(type, Component.translatableWithFallback("heddle.merge.threw",
                    "The merger for %s failed: %s", namer.apply(type), e.toString()));
        }
        if (m instanceof Merged.Value<T> v) {
            out.set(type, v.value());
            final Tag rem = v.remainder();
            if (rem != null) outRemainders.put(type, rem);
            return null;
        }
        if (m instanceof Merged.Refused<T> r) return new MergeResult.Refused(type, r.reason());
        if (m instanceof Merged.Absent<T> a) {
            out.remove(type);
            a.remainder().ifPresent(rem -> outRemainders.put(type, rem));
            return null;
        }
        return new MergeResult.Refused(type, Component.translatableWithFallback("heddle.merge.null",
                "The merger for %s gave no answer", namer.apply(type)));
    }

    @Override
    public Optional<ItemStack> mergeItems(final ItemStack a, final ItemStack b) {
        if (a.isEmpty()) return Optional.of(b.copy());
        if (b.isEmpty()) return Optional.of(a.copy());
        if (!ItemStack.isSameItem(a, b)) return Optional.empty();
        final long total = (long) a.getCount() + b.getCount();
        if (total > Integer.MAX_VALUE) return Optional.empty();
        if (merge(a.getPrototype(), defaultContext.apply(MergeKind.ITEM),
                List.of(new HeldPortion(a.getComponentsPatch(), a.getCount()), new HeldPortion(b.getComponentsPatch(), b.getCount()))) instanceof MergeResult.Joined j) {
            return Optional.of(new ItemStack(a.getItemHolder(), (int) total, j.patch()));
        }
        return Optional.empty();
    }

    @Override
    public Optional<FluidStack> mergeFluids(final FluidStack a, final FluidStack b) {
        if (a.isEmpty()) return Optional.of(b.copy());
        if (b.isEmpty()) return Optional.of(a.copy());
        if (!FluidStack.isSameFluid(a, b)) return Optional.empty();
        final long total = (long) a.getAmount() + b.getAmount();
        if (total > Integer.MAX_VALUE) return Optional.empty();
        // A FluidStack's components are a patch over DataComponentMap.EMPTY (its constructor, read in 21.1.265).
        if (merge(DataComponentMap.EMPTY, defaultContext.apply(MergeKind.FLUID),
                List.of(new HeldPortion(a.getComponentsPatch(), a.getAmount()), new HeldPortion(b.getComponentsPatch(), b.getAmount()))) instanceof MergeResult.Joined j) {
            return Optional.of(new FluidStack(a.getFluidHolder(), (int) total, j.patch()));
        }
        return Optional.empty();
    }
}
