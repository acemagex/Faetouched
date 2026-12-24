package net.faetouched.fixes.mixin.create;

import net.faetouched.fixes.fix.create.UnboundRecord;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code create_item_rescue}: where a holder is about to say its value is unbound, what is known of a Create entry is
 * logged first (see {@link UnboundRecord}). The error goes on as it was.
 */
@Mixin(value = DeferredHolder.class, remap = false)
public abstract class DeferredHolderMixin<R, T extends R> {

    @Shadow
    @Final
    protected ResourceKey<R> key;

    @Shadow
    private Holder<R> holder;

    @Shadow
    protected abstract Registry<R> getRegistry();

    @Inject(method = "value()Ljava/lang/Object;", at = @At(value = "NEW", target = "java/lang/NullPointerException"))
    private void faetouched_fixes$record(CallbackInfoReturnable<Object> cir) {
        UnboundRecord.write(this.key, this.getRegistry(), this.holder);
    }
}
