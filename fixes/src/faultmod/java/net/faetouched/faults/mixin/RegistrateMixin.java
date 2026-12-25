package net.faetouched.faults.mixin;

import net.faetouched.faults.FaultMod;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.sugar.Local;

/** Stands right before Registrate's unlocked write to its table, and leaves the write as it is. For tests only. */
@Mixin(targets = "com.tterrag.registrate.AbstractRegistrate", remap = false)
public abstract class RegistrateMixin {

    @Shadow
    @Final
    private String modid;

    @Inject(method = "accept", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Table;put(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private void faetouched_faults$beforeWrite(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) String name,
            @Local(argsOnly = true) ResourceKey<?> type) {
        FaultMod.beforeWrite(this.modid, type, name);
    }
}
