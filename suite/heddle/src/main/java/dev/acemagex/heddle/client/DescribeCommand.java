package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.HeddleApi;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * {@code /heddle describe} (0.9.0, H4; a client command): prints the described lines of the stack in the main hand, as a
 * tooltip or a Jade line would show them, through {@code HeddleApi.describers()}. The path a real client runs for H4 in
 * 0.9.0 (knowledge/archive/suite-api-sketches/heddle/api-sketch-0.9.md, section 12, point 7). Client thread. Internal.
 */
final class DescribeCommand {

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, Commands.literal("describe").executes(this::describe));
    }

    private int describe(final CommandContext<CommandSourceStack> c) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return 0;
        final ItemStack held = player.getMainHandItem();
        final List<Component> lines = HeddleApi.describers().describe(held, Item.TooltipContext.of(player.level()), TooltipFlag.Default.NORMAL, player);
        player.displayClientMessage(Component.translatable("heddle.describe.head", held.getHoverName(), lines.size()), false);
        for (final Component line : lines) player.displayClientMessage(line, false);
        return lines.size();
    }
}
