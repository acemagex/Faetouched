package net.faetouched.fixes.mixin.biomesoplenty;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Leashable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code bop_boat_leash}: Biomes O' Plenty's boats replace the game's two save methods with ones that keep only
 * their wood, so a leashed boat is loose after a reload and its lead is gone. Adds the two calls the game's own boat
 * makes there.
 */
@Mixin(targets = {"biomesoplenty.entity.BoatBOP", "biomesoplenty.entity.ChestBoatBOP"}, remap = false)
public abstract class BoatLeashMixin {

    @Inject(method = "addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void faetouched_fixes$saveLeash(CompoundTag saved, CallbackInfo ci) {
        Leashable boat = (Leashable) this;
        boat.writeLeashData(saved, boat.getLeashData());
    }

    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void faetouched_fixes$loadLeash(CompoundTag saved, CallbackInfo ci) {
        Leashable boat = (Leashable) this;
        boat.setLeashData(boat.readLeashData(saved));
    }
}
