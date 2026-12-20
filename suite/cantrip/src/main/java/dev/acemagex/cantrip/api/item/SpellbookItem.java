package dev.acemagex.cantrip.api.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The spellbook: used, it opens the codex, which lists the cuts its reader knows and what each glyph does with them. It is for
 *  reading and needed for nothing. A pack registers it under its own ID. */
public class SpellbookItem extends Item {

    public SpellbookItem(final Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        if (level.isClientSide()) ItemHooks.get().read(player);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}
