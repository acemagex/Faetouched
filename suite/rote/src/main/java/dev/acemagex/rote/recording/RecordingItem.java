package dev.acemagex.rote.recording;

import dev.acemagex.rote.RoteThings;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A piece of handwork, to be laid in a golem. */
public final class RecordingItem extends Item {

    public RecordingItem(final Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Craft craft = stack.get(RoteThings.CRAFT);
        if (craft == null) return;
        lines.add(Component.translatable("rote.recording.of", craft.name(), craft.maker()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("rote.recording.takes", Math.max(1, craft.ticks() / 20), Math.round(craft.score() * 100)).withStyle(ChatFormatting.GRAY));
        for (final Craft.Use use : craft.uses()) lines.add(use.words().copy().withStyle(ChatFormatting.DARK_GRAY));
    }
}
