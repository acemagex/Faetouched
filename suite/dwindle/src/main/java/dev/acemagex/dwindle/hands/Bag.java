package dev.acemagex.dwindle.hands;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Tiny blocks in somebody's bag (docs/tiny-hands.md): on a heap for each kind, or all in a pouch. The one rule: a number here changes only
 * by setting down, by taking up, and by {@linkplain Pile#whole as many} of a kind as it takes becoming one real block. Nothing here is lost or made: each method
 * does all of what it says, or nothing and says so.
 */
final class Bag {

    private final Inventory all;

    Bag(final Player who) {
        this.all = who.getInventory();
    }

    // ---- where they lie ---------------------------------------------------------------------------------------------

    /** The heap of a kind, its slot; -1 where there is none. */
    private int heap(final ResourceLocation kind) {
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pile p = Heap.in(all.getItem(i));
            if (p != null && p.kind().equals(kind)) return i;
        }
        return -1;
    }

    /** The pouch that so many of a kind go into: rather one that has some of it already. */
    private int pouch(final ResourceLocation kind, final int more) {
        int any = -1;
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pouched p = Pouch.in(all.getItem(i));
            if (p == null || !p.takes(kind, more)) continue;
            if (p.count(kind) > 0) return i;
            if (any < 0) any = i;
        }
        return any;
    }

    /** Heaps and pouches together. */
    long count(final ResourceLocation kind) {
        long out = 0;
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pile heap = Heap.in(all.getItem(i));
            if (heap != null && heap.kind().equals(kind)) out += heap.count();
            final Pouched pouch = Pouch.in(all.getItem(i));
            if (pouch != null) out += pouch.count(kind);
        }
        return out;
    }

    /** Whether so many would find a place. */
    private boolean takes(final ResourceLocation kind, final int more) {
        if (pouch(kind, more) >= 0 || all.getFreeSlot() >= 0) return true;
        final int heap = heap(kind);
        return heap >= 0 && Heap.in(all.getItem(heap)).fits(more);
    }

    // ---- more and fewer ---------------------------------------------------------------------------------------------

    /**
     * Lays so many of a kind into the pouch, else onto their heap, else onto a new one. The pouch takes their heap along.
     *
     * @return whether there was room for them
     */
    boolean add(final ResourceLocation kind, final int more) {
        final int pouch = pouch(kind, more);
        if (pouch >= 0) {
            Pouch.put(all.getItem(pouch), Pouch.in(all.getItem(pouch)).with(kind, more));
            gather(pouch, kind);
            all.setChanged();
            return true;
        }
        final int heap = heap(kind);
        if (heap >= 0 && Heap.in(all.getItem(heap)).fits(more)) {
            all.setItem(heap, Heap.of(Heap.in(all.getItem(heap)).plus(more)));
            return true;
        }
        final int free = all.getFreeSlot();
        if (free < 0) return false;
        all.setItem(free, Heap.of(new Pile(kind, more)));
        return true;
    }

    /** The heaps of a kind go into this pouch, or those of every kind. */
    private void gather(final int pouch, @Nullable final ResourceLocation kind) {
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pile heap = Heap.in(all.getItem(i));
            if (heap == null || kind != null && !heap.kind().equals(kind)) continue;
            final Pouched in = Pouch.in(all.getItem(pouch));
            if (!in.takes(heap.kind(), heap.count())) continue;
            Pouch.put(all.getItem(pouch), in.with(heap.kind(), heap.count()));
            all.setItem(i, ItemStack.EMPTY);
        }
    }

    /** All heaps go into the pouch, if there is one: it has just come. */
    void gather() {
        for (int i = 0; i < all.getContainerSize(); i++) if (Pouch.in(all.getItem(i)) != null) gather(i, null);
        all.setChanged();
    }

    /** Takes so many of a kind that are there: heaps first, since an empty one leaves its slot. */
    private void remove(final ResourceLocation kind, final int fewer) {
        int left = fewer;
        for (int i = 0; left > 0 && i < all.getContainerSize(); i++) {
            final Pile heap = Heap.in(all.getItem(i));
            if (heap == null || !heap.kind().equals(kind)) continue;
            final int some = Math.min(left, heap.count());
            all.setItem(i, some == heap.count() ? ItemStack.EMPTY : Heap.of(heap.plus(-some)));
            left -= some;
        }
        for (int i = 0; left > 0 && i < all.getContainerSize(); i++) {
            final Pouched pouch = Pouch.in(all.getItem(i));
            if (pouch == null) continue;
            final int some = Math.min(left, pouch.count(kind));
            if (some == 0) continue;
            Pouch.put(all.getItem(i), pouch.with(kind, -some));
            left -= some;
        }
        all.setChanged();
        if (left > 0) throw new IllegalStateException(left + " too few of " + kind);
    }

    /** Where a stack of the hand lies. */
    private int slot(final ItemStack stack) {
        for (int i = 0; i < all.getContainerSize(); i++) if (all.getItem(i) == stack) return i;
        return -1;
    }

    /** Nothing of its own, such as a name or a grade: a heap knows its kind alone, and it would come back without. */
    static boolean plain(final ItemStack real) {
        return real.getComponentsPatch().isEmpty();
    }

    /**
     * Whether so many can be set down: what is tiny already comes first, and then one of the real blocks in the hand is opened, if it is a
     * {@link #plain} one and what is left of it has a place.
     *
     * @param real the stack in the hand; of another kind, or none, when it is a heap or a pouch
     */
    boolean can(final Item kind, final int n, final ItemStack real) {
        final ResourceLocation id = Pile.kind(kind);
        final long has = count(id);
        if (has >= n) return true;
        return real.is(kind) && plain(real) && slot(real) >= 0 && (real.getCount() == 1 || takes(id, Pile.whole(id)));
    }

    /** Does what {@link #can} asks. */
    boolean spend(final Item kind, final int n, final ItemStack real) {
        if (!can(kind, n, real)) return false;
        final ResourceLocation id = Pile.kind(kind);
        if (count(id) < n) {
            final int slot = slot(real);
            final int whole = Pile.whole(id);
            real.shrink(1);
            // the last one of the stack: its heap lies where it was, in the hand
            if (real.isEmpty() && pouch(id, whole) < 0 && heap(id) < 0) all.setItem(slot, Heap.of(new Pile(id, whole)));
            else if (!add(id, whole)) {
                // no heap can be so large that this happens: one real block opened is one too few there
                real.grow(1);
                return false;
            }
            choose(id);
        }
        remove(id, n);
        return true;
    }

    /** What was opened last is what a pouch in the hand sets down. */
    private void choose(final ResourceLocation kind) {
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pouched p = Pouch.in(all.getItem(i));
            if (p != null && p.count(kind) > 0) Pouch.put(all.getItem(i), p.choose(kind));
        }
    }

    // ---- whole ones -------------------------------------------------------------------------------------------------

    /** As many of a kind as make a real block become one, while there is room for it. */
    void join() {
        final Map<ResourceLocation, Long> there = new LinkedHashMap<>();
        for (int i = 0; i < all.getContainerSize(); i++) {
            final Pile heap = Heap.in(all.getItem(i));
            if (heap != null) there.merge(heap.kind(), (long) heap.count(), Long::sum);
            final Pouched pouch = Pouch.in(all.getItem(i));
            if (pouch != null) pouch.kinds().forEach(p -> there.merge(p.kind(), (long) p.count(), Long::sum));
        }
        there.forEach((kind, count) -> {
            final Item item = Pile.item(kind).orElse(null);
            if (item == null) return;
            final int whole = Pile.whole(kind);
            for (long left = count; left >= whole && room(kind, item, whole); left -= whole) {
                remove(kind, whole);
                if (all.add(new ItemStack(item))) continue;
                // somebody else's rule for the bag: then they stay tiny, and fall if even the place they left is none for them
                if (!add(kind, whole)) all.player.drop(Heap.of(new Pile(kind, whole)), false);
                return;
            }
        });
    }

    private boolean room(final ResourceLocation kind, final Item item, final int whole) {
        if (all.getSlotWithRemainingSpace(new ItemStack(item)) >= 0 || all.getFreeSlot() >= 0) return true;
        // a heap that is used up leaves its slot, but for the one in the other hand, which nothing new is laid into
        final int heap = heap(kind);
        return heap >= 0 && heap < all.items.size() && Heap.in(all.getItem(heap)).count() <= whole;
    }
}
