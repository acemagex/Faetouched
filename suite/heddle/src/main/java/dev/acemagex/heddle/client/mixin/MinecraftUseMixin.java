package dev.acemagex.heddle.client.mixin;

import dev.acemagex.heddle.client.HeddleClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The unused right-click (suite/heddle/docs/zone-watches-and-input.md): Heddle's notes at the start and at the last instruction of the
 * game's own right-click, {@code Minecraft.startUseItem}. Every return inside its loop over the hands is an instruction
 * of its own, so only a click that fell through both hands reaches the tail with the press past the guards.
 */
@Mixin(Minecraft.class)
abstract class MinecraftUseMixin {

    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void heddle$useHead(final CallbackInfo ci) {
        HeddleClient.useHead((Minecraft) (Object) this);
    }

    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void heddle$useTail(final CallbackInfo ci) {
        HeddleClient.useTail((Minecraft) (Object) this);
    }
}
