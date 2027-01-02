package dev.acemagex.dwindle.hands;

import dev.acemagex.dwindle.Dwindle;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/** A heap of tiny blocks in the bag (docs/tiny-hands.md): one slot for a kind, however many they are. */
public final class Heap extends Item {

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Dwindle.MOD_ID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Dwindle.MOD_ID);
    public static final DeferredItem<Heap> ITEM = ITEMS.registerItem("heap", Heap::new, new Properties().stacksTo(1));
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Pile>> PILE = COMPONENTS.registerComponentType("pile", b -> b.persistent(Pile.SAVED).networkSynchronized(Pile.SENT));

    Heap(final Properties as) {
        super(as);
    }

    public static ItemStack of(final Pile pile) {
        final ItemStack out = new ItemStack(ITEM.get());
        out.set(PILE.get(), pile);
        return out;
    }

    /** What lies on it; null for anything that is no heap, and for a stack of several, which only a command makes. */
    @Nullable
    public static Pile in(final ItemStack stack) {
        return stack.is(ITEM) && stack.getCount() == 1 ? stack.get(PILE.get()) : null;
    }

    @Override
    public Component getName(final ItemStack stack) {
        final Pile pile = in(stack);
        return pile == null ? super.getName(stack) : pile.kind().name();
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        final Pile pile = in(stack);
        if (pile == null) return;
        lines.addAll(pile.kind().lines(context.level()));
        lines.add(Component.translatable("dwindle.heap.count", pile.count(), pile.kind().whole()).withStyle(ChatFormatting.GRAY));
    }

    /** In the bag: one heap laid on another of its kind, or a single one with the right button; and with it, half of a heap into an empty hand. */
    @Override
    public boolean overrideOtherStackedOnMe(final ItemStack me, final ItemStack other, final Slot slot, final ClickAction click, final Player player, final SlotAccess hand) {
        final Pile mine = in(me);
        if (mine == null || !slot.allowModification(player)) return false;
        if (other.isEmpty()) {
            if (click != ClickAction.SECONDARY || mine.count() < 2) return false;
            final int stays = mine.count() / 2;
            hand.set(of(new Pile(mine.kind(), mine.count() - stays)));
            me.set(PILE.get(), new Pile(mine.kind(), stays));
            return true;
        }
        final Pile theirs = in(other);
        if (theirs == null || !theirs.kind().equals(mine.kind())) return false;
        final int some = click == ClickAction.PRIMARY ? theirs.count() : 1;
        if (!mine.fits(some)) return false;
        me.set(PILE.get(), mine.plus(some));
        hand.set(some == theirs.count() ? ItemStack.EMPTY : of(theirs.plus(-some)));
        return true;
    }
}
