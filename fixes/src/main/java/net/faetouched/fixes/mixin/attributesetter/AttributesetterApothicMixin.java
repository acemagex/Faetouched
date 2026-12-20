package net.faetouched.fixes.mixin.attributesetter;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.attributesetter.ApothicCheck;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code attributesetter_apothic_id}: extends AttributeSetter's Apothic check in
 * {@code commonSetup} to also recognize {@code apothic_attributes} (see {@link ApothicCheck}).
 * The target is named as a string, so AttributeSetter isn't needed at compile time.
 */
@Mixin(targets = "com.httpedro.attributesetter.Attributesetter", remap = false)
public abstract class AttributesetterApothicMixin {

    @ModifyExpressionValue(
            method = "commonSetup(Lnet/neoforged/fml/event/lifecycle/FMLCommonSetupEvent;)V",
            at = @At(value = "INVOKE", target = "Lnet/neoforged/fml/ModList;isLoaded(Ljava/lang/String;)Z"))
    private boolean faetouched_fixes$checkApothicAttributes(boolean original) {
        return ApothicCheck.apothicPresent(original, ModList.get()::isLoaded);
    }
}
