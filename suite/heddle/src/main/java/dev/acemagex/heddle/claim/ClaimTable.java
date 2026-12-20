package dev.acemagex.heddle.claim;

import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.ClaimSource;
import dev.acemagex.heddle.api.ClaimedInput;
import dev.acemagex.heddle.api.PickButton;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One side's claims on places for a player's input (api-sketch-0.11.md, section 2): placed claims by dimension, and kind
 * claims by owner. Answers the strongest claim taking a button at a block or an entity: the highest band, a tie to the
 * claim made first (each claim and each kind set carries a number from one counter). Pure: dimensions, blocks and entity
 * types are any objects, so it is tested without the game. Not thread-safe: one thread a side. Internal.
 */
public final class ClaimTable {

    /** A placed claim. {@code buttons} is a bit per {@link PickButton} ordinal. */
    public record Entry(long id, ResourceLocation owner, int band, int buttons, ClaimPlace place) { }

    /** An owner's kind claim. */
    public record Kinds(long seq, ResourceLocation owner, int band, int buttons, Set<?> blocks, Set<?> entities) { }

    private final Map<Object, LinkedHashMap<Long, Entry>> places = new HashMap<>();
    private final Map<ResourceLocation, Kinds> kinds = new LinkedHashMap<>();

    public static int mask(final Collection<PickButton> buttons) {
        int m = 0;
        for (final PickButton b : buttons) m |= 1 << b.ordinal();
        return m;
    }

    private static boolean takes(final int mask, final PickButton b) {
        return (mask & (1 << b.ordinal())) != 0;
    }

    /** Adds or replaces (by id) a claim in a dimension. */
    public void put(final Object dimension, final Entry e) {
        places.computeIfAbsent(dimension, d -> new LinkedHashMap<>()).put(e.id(), e);
    }

    public boolean remove(final Object dimension, final long id) {
        final Map<Long, Entry> m = places.get(dimension);
        return m != null && m.remove(id) != null;
    }

    @Nullable
    public Entry get(final Object dimension, final long id) {
        final Map<Long, Entry> m = places.get(dimension);
        return m == null ? null : m.get(id);
    }

    /** The claims of a dimension, in the order made. */
    public List<Entry> entries(final Object dimension) {
        final Map<Long, Entry> m = places.get(dimension);
        return m == null ? List.of() : new ArrayList<>(m.values());
    }

    public int count(final Object dimension) {
        final Map<Long, Entry> m = places.get(dimension);
        return m == null ? 0 : m.size();
    }

    public void clearDimension(final Object dimension) {
        places.remove(dimension);
    }

    /** Sets an owner's kinds; both sets empty removes them. */
    public void setKinds(final Kinds k) {
        if (k.blocks().isEmpty() && k.entities().isEmpty()) kinds.remove(k.owner());
        else kinds.put(k.owner(), k);
    }

    public Collection<Kinds> kinds() {
        return List.copyOf(kinds.values());
    }

    public void clearKinds() {
        kinds.clear();
    }

    public void clear() {
        places.clear();
        kinds.clear();
    }

    /** The strongest claim taking {@code button} at a block, by place (in {@code dimension}) or by its block's kind. */
    public Optional<ClaimedInput> atBlock(final Object dimension, final BlockPos pos, @Nullable final Object block, final PickButton button) {
        Best best = new Best();
        final Map<Long, Entry> m = places.get(dimension);
        if (m != null) for (final Entry e : m.values()) if (takes(e.buttons(), button) && e.place().contains(pos)) best.offer(e.band(), e.id(), e.owner(), ClaimSource.PLACE);
        if (block != null) for (final Kinds k : kinds.values()) if (takes(k.buttons(), button) && k.blocks().contains(block)) best.offer(k.band(), k.seq(), k.owner(), ClaimSource.KIND);
        return best.answer();
    }

    /** The strongest claim taking {@code button} on an entity, by place (in {@code dimension}) or by its type's kind. */
    public Optional<ClaimedInput> atEntity(final Object dimension, final UUID uuid, @Nullable final Object type, final PickButton button) {
        Best best = new Best();
        final Map<Long, Entry> m = places.get(dimension);
        if (m != null) {
            for (final Entry e : m.values()) {
                if (takes(e.buttons(), button) && e.place() instanceof ClaimPlace.OfEntity o && o.uuid().equals(uuid)) best.offer(e.band(), e.id(), e.owner(), ClaimSource.PLACE);
            }
        }
        if (type != null) for (final Kinds k : kinds.values()) if (takes(k.buttons(), button) && k.entities().contains(type)) best.offer(k.band(), k.seq(), k.owner(), ClaimSource.KIND);
        return best.answer();
    }

    private static final class Best {
        private int band = -1;
        private long first;
        private ResourceLocation owner;
        private ClaimSource source;

        void offer(final int b, final long order, final ResourceLocation o, final ClaimSource s) {
            if (b > band || (b == band && order < first)) {
                band = b;
                first = order;
                owner = o;
                source = s;
            }
        }

        Optional<ClaimedInput> answer() {
            return band < 0 ? Optional.empty() : Optional.of(new ClaimedInput(owner, band, source));
        }
    }
}
