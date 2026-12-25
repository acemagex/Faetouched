package net.faetouched.fixes.mixin.biomesoplenty;

import net.faetouched.fixes.fix.biomesoplenty.ChestBoatContents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code bop_chest_boat_contents}: Biomes O' Plenty's chest boat replaces the game's two save methods with ones that
 * keep only its wood, so everything in it is gone after a reload or a portal.
 */
@Mixin(targets = "biomesoplenty.entity.ChestBoatBOP", remap = false)
public abstract class ChestBoatContentsMixin {

    @Inject(method = "addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void faetouched_fixes$saveContents(CompoundTag saved, CallbackInfo ci) {
        ChestBoatContents.save((Entity) (Object) this, saved);
    }

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void faetouched_fixes$loadContents(CompoundTag saved, CallbackInfo ci) {
        ChestBoatContents.load((Entity) (Object) this, saved);
    }
}
