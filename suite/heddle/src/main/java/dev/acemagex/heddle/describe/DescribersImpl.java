package dev.acemagex.heddle.describe;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Describer;
import dev.acemagex.heddle.api.Describers;
import dev.acemagex.heddle.api.Describing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** Heddle's {@link Describers} (suite/heddle/docs/describers.md). Internal. */
public final class DescribersImpl implements Describers {

    private static final Logger LOG = LogUtils.getLogger();
    private final Map<DataComponentType<?>, Describer<?>> describers = new LinkedHashMap<>();
    private volatile List<Map.Entry<DataComponentType<?>, Describer<?>>> fixed;
    private final Set<DataComponentType<?>> failed = ConcurrentHashMap.newKeySet();

    /** RegisterHeddleEvent.describer. A second describer for one type throws. */
    public synchronized <T> void register(final DataComponentType<T> type, final Describer<T> describer) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(describer, "describer");
        if (fixed != null) throw new IllegalStateException("Heddle: describers are fixed after RegisterHeddleEvent");
        if (describers.putIfAbsent(type, describer) != null) throw new IllegalStateException("Heddle: a second describer for one data component type");
    }

    /** After RegisterHeddleEvent: fixed, in registration order. */
    public synchronized void fix() {
        fixed = List.copyOf(describers.entrySet());
    }

    private List<Map.Entry<DataComponentType<?>, Describer<?>>> all() {
        final List<Map.Entry<DataComponentType<?>, Describer<?>>> f = fixed;
        if (f != null) return f;
        synchronized (this) {
            return List.copyOf(describers.entrySet());
        }
    }

    public int count() {
        return all().size();
    }

    @Override
    public boolean has(final DataComponentType<?> type) {
        for (final Map.Entry<DataComponentType<?>, Describer<?>> e : all()) if (e.getKey() == type) return true;
        return false;
    }

    @Override
    public List<Component> describe(final ItemStack stack, final Item.TooltipContext context, final TooltipFlag flag, @Nullable final Player viewer) {
        Objects.requireNonNull(stack, "stack");
        return describe(stack.getComponents(), Optional.of(stack), context, flag, viewer);
    }

    @Override
    public List<Component> describe(final DataComponentMap components, final Item.TooltipContext context, final TooltipFlag flag, @Nullable final Player viewer) {
        return describe(components, Optional.empty(), context, flag, viewer);
    }

    private List<Component> describe(final DataComponentMap components, final Optional<ItemStack> stack, final Item.TooltipContext context, final TooltipFlag flag,
            @Nullable final Player viewer) {
        Objects.requireNonNull(components, "components");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(flag, "flag");
        final List<Component> out = new ArrayList<>();
        for (final Map.Entry<DataComponentType<?>, Describer<?>> e : all()) lines(e.getKey(), e.getValue(), components, stack, context, flag, viewer, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private <T> void lines(final DataComponentType<T> type, final Describer<?> describer, final DataComponentMap components, final Optional<ItemStack> stack,
            final Item.TooltipContext context, final TooltipFlag flag, @Nullable final Player viewer, final List<Component> out) {
        final T value = components.get(type);
        if (value == null) return;
        try {
            final List<Component> got = ((Describer<T>) describer).describe(new Describing<>(type, value, components, stack, context, flag, Optional.ofNullable(viewer)));
            if (got == null) return;
            for (final Component c : got) if (c != null) out.add(c);
        } catch (final RuntimeException ex) {
            // a describer's own bug costs only its lines (named by its describer's class: a type's toString reaches the registries)
            if (failed.add(type)) LOG.error("Heddle: the describer {} failed; it gives no lines", describer.getClass().getName(), ex);
        }
    }
}
