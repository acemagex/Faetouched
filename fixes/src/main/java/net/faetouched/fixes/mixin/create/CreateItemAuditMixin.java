package net.faetouched.fixes.mixin.create;

import net.faetouched.fixes.fix.create.CreateItems;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code create_item_audit}: runs the comparison once, just before {@code AllAdvancements} is built,
 * which is where the unbound-item launch crash happens (see {@link CreateItems}).
 */
@Mixin(targets = "com.simibubi.create.Create", remap = false)
public abstract class CreateItemAuditMixin {

    @Inject(
            method = "onRegister(Lnet/neoforged/neoforge/registries/RegisterEvent;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/advancement/AllAdvancements;register()V"))
    private static void faetouched_fixes$auditItems(RegisterEvent event, CallbackInfo ci) {
        CreateItems.audit();
    }
}
