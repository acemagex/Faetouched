package dev.acemagex.nock.item;

import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Grade;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A bow without its string, roughed out or part-way through its tillering. It never says where it is stiff: the bend shows that. */
public final class RoughBowItem extends Item {

    public RoughBowItem(final Properties properties) {
        super(properties);
    }

    /** Whether it holds a full draw: by its limbs alone, so it is tillered or not again as they change. */
    public static boolean tillered(final ItemStack stack) {
        final Bow bow = stack.get(NockItems.BOW.get());
        return bow != null && bow.tillered(Figures.PLACEHOLDER);
    }

    @Override
    public Component getName(final ItemStack stack) {
        return tillered(stack) ? Component.translatable("item.nock.rough_bow.tillered") : super.getName(stack);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Bow bow = stack.get(NockItems.BOW.get());
        if (bow == null || bow.strokes() == 0) lines.add(Component.translatable("nock.bow.untouched").withStyle(ChatFormatting.GRAY));
        else lines.add(Component.translatable("nock.bow.strokes", bow.strokes()).withStyle(ChatFormatting.GRAY));
        // only once it holds a full draw: before that it would tell what the eye is to find
        if (tillered(stack)) lines.add(Component.translatable(Grade.of(bow.trueness(Figures.PLACEHOLDER)).key()).withStyle(ChatFormatting.GRAY));
    }
}
