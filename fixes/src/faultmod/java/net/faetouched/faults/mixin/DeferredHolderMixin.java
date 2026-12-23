package net.faetouched.faults.mixin;

import net.faetouched.faults.FaultMod;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Empties a holder right after it looked its entry up, as another thread's late write would. For tests only. */
@Mixin(value = DeferredHolder.class, remap = false)
public abstract class DeferredHolderMixin<R> {

    @Shadow
    @Final
    protected ResourceKey<R> key;

    @Shadow
    private Holder<R> holder;

    @Inject(method = "bind(Z)V", at = @At("RETURN"))
    private void faetouched_faults$forget(boolean strict, CallbackInfo ci) {
        if (FaultMod.forget(this.key)) {
            this.holder = null;
        }
    }
}
