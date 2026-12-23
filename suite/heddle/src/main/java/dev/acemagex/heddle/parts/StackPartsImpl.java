package dev.acemagex.heddle.parts;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PartSource;
import dev.acemagex.heddle.api.StackPart;
import dev.acemagex.heddle.api.StackParts;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/** Heddle's {@link StackParts} (0.24.0): the sources by item, and copies of what they answer. Internal. */
public final class StackPartsImpl implements StackParts {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<Item, PartSource> registering = new HashMap<>();
    private volatile Map<Item, PartSource> sources = Map.of();
    private boolean fixed;
    /** Item and kind of reason, for one log line each. */
    private final Set<String> said = ConcurrentHashMap.newKeySet();
    private final PartWalk<ItemStack> walk = new PartWalk<>(DEEPEST, MOST, this::inside, ItemStack::isSameItemSameComponents, this::refused, this::failed);

    /** RegisterHeddleEvent.parts. A second source for one item throws. */
    public synchronized void register(final Item item, final PartSource source) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(source, "source");
        if (fixed) throw new IllegalStateException("Heddle: part sources are registered in RegisterHeddleEvent, not later: " + item);
        if (registering.putIfAbsent(item, source) != null) throw new IllegalArgumentException("Heddle: a second part source for " + item);
    }

    public synchronized void fix() {
        fixed = true;
        sources = Map.copyOf(registering);
    }

    @Override
    public boolean has(final Item item) {
        return sources.containsKey(item);
    }

    @Override
    public List<StackPart> of(final ItemStack stack) {
        return copies(walk.direct(stack));
    }

    @Override
    public List<StackPart> all(final ItemStack stack) {
        return copies(walk.all(stack));
    }

    @Override
    public Optional<ItemStack> find(final ItemStack stack, final String path) {
        return walk.find(stack, path).map(ItemStack::copy);
    }

    private static List<StackPart> copies(final List<PartWalk.Part<ItemStack>> parts) {
        return parts.stream().map(p -> new StackPart(p.name(), p.thing().copy())).toList();
    }

    /** What the item's own mod says is in it, one by one; nothing for an item nobody answers for. */
    private Iterator<PartWalk.Part<ItemStack>> inside(final ItemStack stack) {
        final PartSource source = stack.isEmpty() ? null : sources.get(stack.getItem());
        if (source == null) return Collections.emptyIterator();
        return source.parts(stack).stream().map(p -> new PartWalk.Part<>(p.name(), p.stack().isEmpty() ? null : p.stack())).iterator();
    }

    private void failed(final ItemStack holder, final Throwable ex) {
        if (said.add(holder.getItem() + " failed")) LOG.error("Heddle: the part source of {} failed; its stacks are read as having no parts", holder.getItem(), ex);
    }

    private void refused(final ItemStack holder, final PartWalk.Why why, final String text) {
        if (said.add(holder.getItem() + " " + why)) LOG.warn("Heddle: a part of {} is left out: {}", holder.getItem(), text);
    }
}
