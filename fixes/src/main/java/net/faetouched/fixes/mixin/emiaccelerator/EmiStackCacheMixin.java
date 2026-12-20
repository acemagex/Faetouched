package net.faetouched.fixes.mixin.emiaccelerator;

import java.util.ArrayList;
import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.emiaccelerator.RegistryDigest;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code emi_accelerator_registry_key}: adds the item and block registries to the text
 * {@code EmiStackCache.computeModHashBytes()} hashes (see {@link RegistryDigest}). That method runs
 * when EMI reloads and when the cache is saved, both after the registries are frozen.
 */
@Mixin(targets = "org.chatterjay.emi_accelerator.util.EmiStackCache", remap = false)
public abstract class EmiStackCacheMixin {

    @ModifyExpressionValue(
            method = "computeModHashBytes()[B",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;getBytes()[B"))
    private static byte[] faetouched_fixes$addRegistries(byte[] original) {
        return RegistryDigest.append(original, "items", faetouched_fixes$ids(BuiltInRegistries.ITEM), "blocks",
                faetouched_fixes$ids(BuiltInRegistries.BLOCK));
    }

    private static List<String> faetouched_fixes$ids(Registry<?> registry) {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation key : registry.keySet()) {
            ids.add(key.toString());
        }
        return ids;
    }
}
