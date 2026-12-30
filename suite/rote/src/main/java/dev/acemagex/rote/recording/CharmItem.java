package dev.acemagex.rote.recording;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornStack;
import dev.acemagex.rote.RoteThings;
import dev.acemagex.stint.api.StintRecording;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Worn, or held in the other hand, it remembers the last piece its wearer finished; a blank recording keeps that. */
public final class CharmItem extends Item {

    public CharmItem(final Properties properties) {
        super(properties);
    }

    /** The charm this player wears, the stack itself; empty for none. */
    static ItemStack of(final Player player) {
        for (final WornStack w : HeddleApi.worn().of(player)) if (w.stack().is(RoteThings.CHARM)) return w.stack();
        return player.getOffhandItem().is(RoteThings.CHARM) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Asked by Stint as a player begins a stint. */
    public static boolean remembers(final ServerPlayer player) {
        return !of(player).isEmpty();
    }

    /** Told by Stint once that stint is done: the piece takes the place of the one before it, which nobody kept. */
    public static void made(final ServerPlayer player, final StintRecording rec) {
        final ItemStack charm = of(player);
        if (charm.isEmpty()) return;
        final Shelf shelf = Shelf.of(player.server);
        final Craft before = charm.get(RoteThings.CRAFT);
        if (before != null) shelf.forget(before.id());
        final UUID id = UUID.randomUUID();
        shelf.put(id, rec);
        final Craft craft = Craft.of(id, rec, player.getGameProfile().getName());
        charm.set(RoteThings.CRAFT, craft);
        player.displayClientMessage(Component.translatable("rote.charm.remembers", craft.name()), true);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Craft craft = stack.get(RoteThings.CRAFT);
        lines.add((craft == null ? Component.translatable("rote.charm.empty") : Component.translatable("rote.charm.holds", craft.name())).withStyle(ChatFormatting.GRAY));
    }
}
