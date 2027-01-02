package dev.acemagex.wicket.client.flight.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.wicket.client.doorway.Doorstep;
import dev.acemagex.wicket.client.flight.Air;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where the plate behind a name lies, just before the game draws it: the castle's sky or a door's mist is painted over it, and it is laid on again. */
@Mixin(EntityRenderer.class)
public abstract class NameMixin {

    @Shadow
    public abstract Font getFont();

    @Inject(method = "renderNameTag", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/gui/Font;drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I"))
    private void wicketFlight$plate(final Entity of, final Component name, final PoseStack pose, final MultiBufferSource to, final int light, final float part, final CallbackInfo ci) {
        if (Air.keepsPlates(of.level())) Air.plate(of.level(), pose.last().pose(), getFont().width(name));
        if (Doorstep.keepsPlates(of.level())) Doorstep.plate(pose.last().pose(), getFont().width(name));
    }
}
