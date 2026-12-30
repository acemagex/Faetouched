package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.client.Eyes;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The camera of a small player. */
@Mixin(Camera.class)
abstract class CameraMixin {

    /** Where the picture begins, by which the game tells whether the eyes are under water. */
    @ModifyExpressionValue(method = "getNearPlane", at = @At(value = "CONSTANT", args = "doubleValue=0.05000000074505806"))
    private double dwindle$near(final double own) {
        return Eyes.near(Minecraft.getInstance().options.fov().get(), own);
    }

    /** In third person the game feels for walls at the corners of a box this far from the eyes. */
    @ModifyExpressionValue(method = "getMaxZoom", at = @At(value = "CONSTANT", args = "floatValue=0.1"))
    private float dwindle$feelers(final float own) {
        return (float) (own * Eyes.length());
    }
}
