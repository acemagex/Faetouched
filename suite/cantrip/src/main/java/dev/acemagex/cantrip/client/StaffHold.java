package dev.acemagex.cantrip.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** The staff in the first person just after it was used: swung as any item is, without the drop the game gives a hand whose item was
 *  used ({@code ItemInHandRenderer.itemUsed}), or it would sink and climb back at every cast. */
final class StaffHold implements IClientItemExtensions {

    private static final int FOR = 10;

    @Override
    public boolean applyForgeHandTransform(final PoseStack pose, final LocalPlayer player, final HumanoidArm arm, final ItemStack item, final float partialTick,
            final float equip, final float swing) {
        if (CastClient.sinceUse() > FOR) return false;
        final int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // The game's own three steps for an item that is swung and not being used, with the hand all the way up.
        final float root = Mth.sqrt(swing);
        pose.translate(side * -0.4F * Mth.sin(root * Mth.PI), 0.2F * Mth.sin(root * Mth.TWO_PI), -0.2F * Mth.sin(swing * Mth.PI));
        pose.translate(side * 0.56F, -0.52F, -0.72F);
        final float turn = Mth.sin(swing * swing * Mth.PI);
        final float over = Mth.sin(root * Mth.PI);
        pose.mulPose(Axis.YP.rotationDegrees(side * (45 + turn * -20)));
        pose.mulPose(Axis.ZP.rotationDegrees(side * over * -20));
        pose.mulPose(Axis.XP.rotationDegrees(over * -80));
        pose.mulPose(Axis.YP.rotationDegrees(side * -45));
        return true;
    }
}
