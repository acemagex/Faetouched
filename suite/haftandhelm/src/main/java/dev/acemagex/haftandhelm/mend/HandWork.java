package dev.acemagex.haftandhelm.mend;

import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.wear.Wear;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Mending in the field: the tool in the main hand, what mends it in the other or nothing at all, and use held until it is done.
 * A machine does not mend: one uses an item to its end at once, whatever time the mend takes.
 */
public final class HandWork {

    /** How often a stroke is heard. */
    private static final int STROKE_TICKS = 8;

    private final Wearing wearing;
    /** What each player began last: a stone swapped on the way stops it. The server's thread only. */
    private final Map<UUID, Mending.Offer> begun = new HashMap<>();
    private final HeldUse uses = new HeldUse();
    /** The same, as a client tells it for itself: else it would show a mend that the server does not begin. */
    private final HeldUse seen = new HeldUse();

    public HandWork(final Wearing wearing) {
        this.wearing = wearing;
    }

    private Optional<Mending.Offer> offer(final ItemStack stack, final LivingEntity who, final Predicate<Mend> has) {
        return wearing.toolOf(stack, who.level()).flatMap(tool -> Mending.best(wearing.catalog(who.level()), tool, wearing.wearOf(stack), Mend.Where.HAND, has));
    }

    /** What the hands would do now. A mend that needs nothing does not mind what the other hand holds. */
    private Optional<Mending.Offer> offer(final ItemStack stack, final LivingEntity who) {
        final ItemStack other = who.getOffhandItem();
        return offer(stack, who, m -> m.with().isEmpty() || m.with().get().test(other) && Spend.enough(m, other, who));
    }

    /** @return a pass where the hands have nothing to do, so a garment may be put on; a failure where they were meant to and cannot */
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isFakePlayer()) return InteractionResultHolder.pass(stack);
        if (player.isUsingItem()) return InteractionResultHolder.consume(stack);           // what is begun keeps its own time
        final HeldUse uses = level.isClientSide() ? seen : this.uses;
        if (uses.goesOn(player)) return uses.whole(player) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
        final Optional<Mending.Offer> offer = offer(stack, player);
        if (offer.isEmpty()) {
            final ItemStack other = player.getOffhandItem();
            final Predicate<Mend> with = m -> m.with().isPresent() && m.with().get().test(other);
            final Optional<Mending.Offer> few = offer(stack, player, with);                 // it would mend, were there more of it
            final Component why = few.isPresent() ? Component.translatable("haftandhelm.mend.too_few", few.get().mend().uses()) : nothing(other, player, with);
            if (why == null) return InteractionResultHolder.pass(stack);
            if (!level.isClientSide()) player.displayClientMessage(why, true);
            uses.told(player);
            return few.isPresent() ? InteractionResultHolder.fail(stack) : InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) begun.put(player.getUUID(), offer.get());
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    /** That what is in the other hand mends nothing now; null when it is nothing that mends. */
    @Nullable
    private Component nothing(final ItemStack other, final Player player, final Predicate<Mend> with) {
        final boolean mends = wearing.catalog(player.level()).mends().values().stream().anyMatch(m -> m.where() == Mend.Where.HAND && with.test(m));
        return mends ? Component.translatable("haftandhelm.mend.nothing", other.getHoverName()) : null;
    }

    /** How long the mend that fits now takes; 0 when none does. */
    public int ticks(final ItemStack stack, final LivingEntity who) {
        return offer(stack, who).map(o -> o.mend().takes()).orElse(0);
    }

    public void tick(final ItemStack stack, final LivingEntity who, final int left) {
        if (who.level().isClientSide()) return;
        final Mending.Offer began = begun.get(who.getUUID());
        if (!still(began, stack, who)) {
            who.stopUsingItem();
        } else if ((began.mend().takes() - left) % STROKE_TICKS == 0) {
            began.mend().sound().ifPresent(s -> who.level().playSound(null, who.getX(), who.getY(), who.getZ(), Wearing.sound(s), SoundSource.PLAYERS, 0.5F, 0.9F + who.getRandom().nextFloat() * 0.2F));
        }
    }

    /** Whether the hands would do now what they began. */
    private boolean still(@Nullable final Mending.Offer began, final ItemStack stack, final LivingEntity who) {
        return began != null && offer(stack, who).equals(Optional.of(began));
    }

    public void done(final ItemStack stack, final LivingEntity who) {
        if (who.level().isClientSide()) {
            if (who instanceof Player player) seen.done(player);
            return;
        }
        final Mending.Offer began = begun.remove(who.getUUID());
        if (!still(began, stack, who)) return;
        final Tool tool = wearing.toolOf(stack, who.level()).orElseThrow();
        final Wear after = Mending.after(tool, wearing.wearOf(stack), began);
        wearing.setWear(stack, after);
        if (began.mend().with().isPresent()) Spend.on(began.mend(), who.getOffhandItem(), who, InteractionHand.OFF_HAND);
        if (who instanceof Player player) {
            player.displayClientMessage(wearing.line(tool, after, began.place()), true);
            uses.done(player);
        }
    }
}
