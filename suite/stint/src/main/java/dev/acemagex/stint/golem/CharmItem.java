package dev.acemagex.stint.golem;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornStack;
import dev.acemagex.stint.api.StintRecording;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Worn, or held in the other hand, it remembers its wearer's last finished pieces. Used, it turns to the next of them; a blank recording takes the one it shows. */
public final class CharmItem extends Item {

    public CharmItem(final Properties properties) {
        super(properties);
    }

    static Remembered in(final ItemStack charm) {
        return charm.getOrDefault(GolemThings.REMEMBERED, Remembered.NONE);
    }

    /** The charm this player wears, the stack itself; empty for none. */
    static ItemStack of(final Player player) {
        for (final WornStack w : HeddleApi.worn().of(player)) if (w.stack().is(GolemThings.CHARM)) return w.stack();
        return player.getOffhandItem().is(GolemThings.CHARM) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Asked by Stint as a player begins a stint. */
    static boolean remembers(final ServerPlayer player) {
        return Switch.on(player.level()) && !of(player).isEmpty();
    }

    /** Told by Stint once that stint is done. */
    public static void made(final ServerPlayer player, final StintRecording rec) {
        final ItemStack charm = of(player);
        if (charm.isEmpty()) return;
        final Shelf shelf = Shelf.of(player.server);
        final Remembered before = in(charm);
        before.lost().ifPresent(old -> shelf.forget(old.id()));
        final UUID id = UUID.randomUUID();
        shelf.put(id, rec);
        final Craft craft = Craft.of(id, rec, player.getGameProfile().getName());
        charm.set(GolemThings.REMEMBERED, before.with(craft));
        player.displayClientMessage(Component.translatable("stint.golem.charm.remembers", craft.name()), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack charm = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !Switch.on(level)) return InteractionResultHolder.pass(charm);
        if (level.isClientSide) return InteractionResultHolder.consume(charm);
        final Remembered now = in(charm).turned(player.isSecondaryUseActive() ? -1 : 1);
        if (now.pieces().isEmpty()) {
            player.displayClientMessage(Component.translatable("stint.golem.charm.empty"), true);
            return InteractionResultHolder.fail(charm);
        }
        charm.set(GolemThings.REMEMBERED, now);
        player.displayClientMessage(Component.translatable("stint.golem.charm.chosen", now.chosen() + 1, now.pieces().size(), line(now.pieces().get(now.chosen()).craft())), true);
        return InteractionResultHolder.consume(charm);
    }

    private static Component line(final Craft craft) {
        return Component.translatable("stint.golem.charm.piece", craft.name(), Math.round(craft.score() * 100), Math.max(1, craft.ticks() / 20));
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Remembered all = in(stack);
        if (all.pieces().isEmpty()) lines.add(Component.translatable("stint.golem.charm.empty").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < all.pieces().size(); i++) lines.add(line(all.pieces().get(i).craft()).copy().withStyle(i == all.chosen() ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
    }
}
