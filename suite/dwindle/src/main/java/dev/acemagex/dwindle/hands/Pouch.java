package dev.acemagex.dwindle.hands;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

/** The pouch for tiny blocks (docs/tiny-hands.md): while it lies in the bag, what is tiny of every kind goes into it, all in its one slot. */
public final class Pouch extends Item {

    static final DeferredHolder<DataComponentType<?>, DataComponentType<Pouched>> INSIDE = Heap.COMPONENTS.registerComponentType("pouch", b -> b.persistent(Pouched.SAVED).networkSynchronized(Pouched.SENT));
    public static final DeferredItem<Pouch> ITEM = Heap.ITEMS.registerItem("pouch", as -> new Pouch(as.component(INSIDE, Pouched.EMPTY)), new Properties().stacksTo(1));

    /** So many kinds are named on it. */
    private static final int NAMED = 8;

    Pouch(final Properties as) {
        super(as);
    }

    /** Loads the class, and with it what it registers. */
    static void begin() {
    }

    /** What is in it; null for anything that is no pouch, and for a stack of several, which only a command makes. */
    @Nullable
    public static Pouched in(final ItemStack stack) {
        return stack.is(ITEM) && stack.getCount() == 1 ? stack.getOrDefault(INSIDE.get(), Pouched.EMPTY) : null;
    }

    static void put(final ItemStack pouch, final Pouched inside) {
        pouch.set(INSIDE.get(), inside);
    }

    /** What the hand sets down from it; null when it is empty. */
    @Nullable
    public static Pile chosen(final ItemStack stack) {
        final Pouched in = in(stack);
        return in == null || in.kinds().isEmpty() ? null : in.kinds().get(in.chosen());
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        final Pouched in = in(stack);
        if (in == null) return;
        if (in.kinds().isEmpty()) {
            lines.add(Component.translatable("dwindle.pouch.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        // from the chosen one on, as the wheel goes
        for (int i = 0; i < Math.min(NAMED, in.kinds().size()); i++) {
            final Pile p = in.kinds().get((in.chosen() + i) % in.kinds().size());
            lines.add(says(p, context.level()).withStyle(i == 0 ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        }
        if (in.kinds().size() > NAMED) lines.add(Component.translatable("container.shulkerBox.more", in.kinds().size() - NAMED).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
    }

    /** "Tiny Stone: 12", and for one that is no plain one what sets it apart: two kinds of the same name may lie in it. */
    static MutableComponent says(final Pile of, @Nullable final Level level) {
        final List<Component> own = of.kind().lines(level);
        final Component name = own.isEmpty() ? of.kind().name() : Component.translatable("dwindle.pouch.own", of.kind().name(), ComponentUtils.formatList(own, Component.literal(", ")));
        return Component.translatable("dwindle.pouch.kind", name, of.count());
    }

    /** In the bag: a heap laid on it goes in, and the right button takes the chosen kind out into an empty hand. */
    @Override
    public boolean overrideOtherStackedOnMe(final ItemStack me, final ItemStack other, final Slot slot, final ClickAction click, final Player player, final SlotAccess hand) {
        final Pouched in = in(me);
        if (in == null || !slot.allowModification(player)) return false;
        if (other.isEmpty()) {
            final Pile out = chosen(me);
            if (click != ClickAction.SECONDARY || out == null) return false;
            put(me, in.with(out.kind(), -out.count()));
            hand.set(Heap.of(out));
            sounds(player, SoundEvents.BUNDLE_REMOVE_ONE);
            return true;
        }
        if (!goesIn(me, other)) return false;
        hand.set(ItemStack.EMPTY);
        sounds(player, SoundEvents.BUNDLE_INSERT);
        return true;
    }

    /** The pouch in the hand, and the right button on a heap. */
    @Override
    public boolean overrideStackedOnOther(final ItemStack me, final Slot slot, final ClickAction click, final Player player) {
        if (click != ClickAction.SECONDARY || in(me) == null || !slot.allowModification(player) || !goesIn(me, slot.getItem())) return false;
        slot.set(ItemStack.EMPTY);
        sounds(player, SoundEvents.BUNDLE_INSERT);
        return true;
    }

    private static boolean goesIn(final ItemStack pouch, final ItemStack heap) {
        final Pile pile = Heap.in(heap);
        final Pouched in = in(pouch);
        if (pile == null || in == null || !in.takes(pile.kind(), pile.count())) return false;
        put(pouch, in.with(pile.kind(), pile.count()));
        return true;
    }

    private static void sounds(final Player player, final SoundEvent sound) {
        player.playSound(sound, 0.8f, 0.8f + player.level().getRandom().nextFloat() * 0.4f);
    }
}
