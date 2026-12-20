package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.GemStack;
import dev.acemagex.cantrip.staff.StaffData;
import dev.acemagex.cantrip.staff.StaffEdits;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The workstation's own kinds of slot (the sketch of 0.5.0, section 2.2). Both sides have them; a client's stand on containers of
 *  its own, which the game's slot messages fill. */
public final class StationSlots {

    private StationSlots() {
    }

    /** Takes one staff. */
    static final class Staff extends Slot {
        Staff(final Container of, final int index) {
            super(of, index, 0, 0);
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return stack.getItem() instanceof StaffItem;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** Raw gems: whatever some gem type is uncut. */
    static final class Raw extends Slot {
        private final Predicate<ItemStack> isRaw;

        Raw(final Container of, final int index, final Predicate<ItemStack> isRaw) {
            super(of, index, 0, 0);
            this.isRaw = isRaw;
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return isRaw.test(stack);
        }
    }

    /**
     * A face of the staff on the bench: a window on the staff's own component, with nothing in it of its own.
     *
     * <p>{@link #mayPlace} is the whole of the rule. The game splits the stack in the hand before it calls {@link #set}, so a gem
     * refused that late would be lost: {@code set} writes what it is given.
     */
    static final class Face extends Slot {
        private final int face;

        Face(final Container of, final int bench, final int face) {
            super(of, bench, 0, 0);
            this.face = face;
        }

        private ItemStack staff() {
            return container.getItem(getContainerSlot());
        }

        private StaffData data() {
            return staff().getOrDefault(CantripItems.STAFF.get(), StaffData.BARE);
        }

        private boolean there() {
            return staff().getItem() instanceof StaffItem;
        }

        @Override
        public ItemStack getItem() {
            return there() ? data().faces().get(face).gem().stack() : ItemStack.EMPTY;
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return there() && StaffEdits.gem(data(), face, GemStack.of(stack), g -> CantripItems.spellOf(g.stack())).isSuccess();
        }

        @Override
        public boolean mayPickup(final Player player) {
            return there() && data().readable() && !data().faces().get(face).gem().unreadable();
        }

        @Override
        public void set(final ItemStack stack) {
            if (!there()) return;                                                         // its staff's own message is still to come
            final StaffData d = data();
            staff().set(CantripItems.STAFF.get(), d.withFace(face, d.faces().get(face).withGem(GemStack.of(stack))));
            setChanged();
        }

        /** None asked for, none given: a full bundle asks for that, and what it got would be lost. */
        @Override
        public ItemStack remove(final int amount) {
            if (amount < 1) return ItemStack.EMPTY;
            final ItemStack gem = getItem();
            if (!gem.isEmpty()) set(ItemStack.EMPTY);
            return gem;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /**
     * The gem being cut, as the server has it: worked out from the raw gems and the choice each time it is asked for, and never
     * kept, so two players at one station cannot both take it.
     *
     * <p>The game empties a slot by {@link #remove} (a click, a throw, a gather) or by {@code setByPlayer} with nothing (a number
     * key; LDLib2's shift-click), never by both while something is left here. So a raw gem is spent in each of the two, and not in
     * {@code onTake}, which follows the one and not the other.
     */
    static final class Cut extends Slot {
        final StationSession session;

        Cut(final StationSession session, final Container raw, final int index) {
            super(raw, index, 0, 0);
            this.session = session;
        }

        private void spend() {
            container.removeItem(getContainerSlot(), 1);
        }

        @Override
        public ItemStack getItem() {
            return session.cut();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return false;
        }

        @Override
        public void set(final ItemStack stack) {
            // Nothing is ever put here.
        }

        @Override
        public ItemStack remove(final int amount) {
            if (amount < 1) return ItemStack.EMPTY;
            final ItemStack gem = getItem();
            if (!gem.isEmpty()) spend();
            return gem;
        }

        @Override
        public void setByPlayer(final ItemStack next, final ItemStack before) {
            if (next.isEmpty() && !getItem().isEmpty()) spend();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** The same on a client: a plain slot the server fills, since nothing tells a client the server's choice. */
    static final class CutShown extends Slot {
        CutShown(final Container of) {
            super(of, 0, 0, 0);
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return false;
        }
    }

    /** For a client, which knows the raw gems from what it was sent. */
    static Predicate<ItemStack> rawAsSent(final Supplier<dev.acemagex.cantrip.staff.PartsValue> parts) {
        return s -> parts.get().gems().values().stream().anyMatch(g -> dev.acemagex.cantrip.staff.WornCurios.names(g.raw(), s));
    }
}
