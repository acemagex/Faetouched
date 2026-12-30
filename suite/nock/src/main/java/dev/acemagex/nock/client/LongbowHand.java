package dev.acemagex.nock.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Shot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * The longbow in the player's own hands while it is drawn. The game holds any bow back over 20 ticks and hides the other hand only beside its own bow; here the
 * hand goes back over this bow's own draw, so a heavy one is seen to come back slowly, and the other hand is gone as it is with the game's.
 */
final class LongbowHand implements IClientItemExtensions {

    /** The game's own way of holding a drawn bow ({@code ItemInHandRenderer}), but for how far back it is. */
    @Override
    public boolean applyForgeHandTransform(final PoseStack pose, final LocalPlayer player, final HumanoidArm arm, final ItemStack stack, final float partial, final float equip, final float swing) {
        final Shot shot = stack.get(NockItems.SHOT.get());
        final HumanoidArm draws = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        if (shot == null || arm != draws || !player.isUsingItem() || player.getUseItemRemainingTicks() <= 0) return false;
        final int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56F, -0.52F + equip * -0.6F, -0.72F);
        pose.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
        pose.mulPose(Axis.XP.rotationDegrees(-13.935F));
        pose.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
        pose.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
        final float ticks = stack.getUseDuration(player) - (player.getUseItemRemainingTicks() - partial + 1);
        final float back = (float) shot.back(ticks);
        // the arm trembles once the bow is somewhat drawn
        if (back > 0.1F) pose.translate(0, (float) Math.sin((ticks - 0.1F) * 1.3F) * (back - 0.1F) * 0.004F, 0);
        pose.translate(0, 0, back * 0.04F);
        pose.scale(1, 1, 1 + back * 0.2F);
        pose.mulPose(Axis.YN.rotationDegrees(side * 45));
        return true;
    }

    static void otherHand(final RenderHandEvent e) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.isUsingItem() && player.getUseItem().is(NockItems.LONGBOW) && e.getHand() != player.getUsedItemHand()) e.setCanceled(true);
    }
}
