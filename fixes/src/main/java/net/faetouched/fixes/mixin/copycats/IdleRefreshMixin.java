package net.faetouched.fixes.mixin.copycats;

import java.util.Map;
import java.util.Set;
import net.faetouched.fixes.fix.copycats.RefreshGate;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code copycats_idle_refresh}: whenever a world's settings arrive, Copycats+ has every creative tab built anew, and
 * takes its blocks out of EMI and puts them in again. EMI takes out at the end of its loading, so they stay out. Both are
 * left away while no block of Copycats+ is switched off and none was the last time. The hook is in the task that the
 * client thread runs, since the settings themselves may be read on another thread.
 */
@Mixin(targets = "com.copycatsplus.copycats.config.FeatureToggle", remap = false)
public abstract class IdleRefreshMixin {

    @Shadow
    @Final
    public static Set<ResourceLocation> TOGGLEABLE_FEATURES;

    @Shadow
    @Final
    public static Map<ResourceLocation, ?> FEATURE_CATEGORIES;

    @Shadow
    public static boolean isEnabled(ResourceLocation feature) {
        throw new AssertionError();
    }

    @Inject(method = "lambda$refreshItemVisibility$8", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$onlyWhenSwitched(CallbackInfo ci) {
        if (!RefreshGate.INSTANCE.needed(faetouched_fixes$someOff())) {
            ci.cancel();
        }
    }

    /** A block that hangs on another one has no switch of its own, and that other one is asked. */
    @Unique
    private static boolean faetouched_fixes$someOff() {
        for (ResourceLocation feature : TOGGLEABLE_FEATURES) {
            if (!isEnabled(feature)) {
                return true;
            }
        }
        for (ResourceLocation feature : FEATURE_CATEGORIES.keySet()) {
            if (!isEnabled(feature)) {
                return true;
            }
        }
        return false;
    }
}
