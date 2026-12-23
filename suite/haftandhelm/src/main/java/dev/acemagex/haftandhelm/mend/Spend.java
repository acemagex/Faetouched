package dev.acemagex.haftandhelm.mend;

import dev.acemagex.haftandhelm.data.Mend;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** What a finished mend costs of the thing it was done with. */
final class Spend {

    private Spend() {
    }

    /** Whether there are as many as the mend uses up. */
    static boolean enough(final Mend mend, final ItemStack with, final LivingEntity who) {
        return with.getCount() >= mend.uses() || who.hasInfiniteMaterials();
    }

    static void on(final Mend mend, final ItemStack with, final LivingEntity who, final InteractionHand hand) {
        if (mend.uses() > 0) with.consume(mend.uses(), who);
        if (mend.dulls() > 0 && !with.isEmpty()) with.hurtAndBreak(mend.dulls(), who, LivingEntity.getSlotForHand(hand));
    }
}
