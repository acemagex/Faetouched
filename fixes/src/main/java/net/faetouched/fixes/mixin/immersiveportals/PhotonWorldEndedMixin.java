package net.faetouched.fixes.mixin.immersiveportals;

import net.faetouched.fixes.fix.immersiveportals.PhotonWorlds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.ClientWorldLoader;

/** Immersive Portals lets a dimension go while the game runs on, and leaves its particles in the engine. */
@Mixin(value = ClientWorldLoader.class, remap = false)
public abstract class PhotonWorldEndedMixin {

    @Inject(method = "disposeDimensionDynamically", at = @At("TAIL"))
    private static void faetouched_fixes$dropItsEffects(ResourceKey<Level> dimension, CallbackInfo ci) {
        PhotonWorlds.worldEnded(dimension);
    }
}
