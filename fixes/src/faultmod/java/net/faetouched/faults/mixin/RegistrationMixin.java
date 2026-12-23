package net.faetouched.faults.mixin;

import net.faetouched.faults.FaultMod;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes Registrate pass over an entry, as if its loop had missed it. For tests only. */
@Mixin(targets = "com.tterrag.registrate.AbstractRegistrate$Registration", remap = false)
public abstract class RegistrationMixin {

    @Shadow
    @Final
    private ResourceLocation name;

    @Shadow
    @Final
    private ResourceKey<?> type;

    @Inject(method = "register(Lnet/neoforged/neoforge/registries/RegisterEvent;)V", at = @At("HEAD"), cancellable = true)
    private void faetouched_faults$skip(RegisterEvent event, CallbackInfo ci) {
        if (event.getRegistryKey() == type && FaultMod.skip(type, name)) {
            ci.cancel();
        }
    }
}
