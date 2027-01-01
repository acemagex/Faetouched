package net.faetouched.fixes.mixin.worldpreview;

import net.faetouched.fixes.fix.worldpreview.RunningWorld;
import net.minecraft.server.WorldLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code world_preview_running_world}: counts how often all data is read, for a world, for the page for a new one or for a
 * map. What was noted before a map's reading is not put back over what a newer one has left.
 */
@Mixin(value = WorldLoader.class, remap = false)
public abstract class AnyReadingMixin {

    @Inject(method = "load", at = @At("HEAD"))
    private static void faetouched_fixes$count(CallbackInfoReturnable<?> cir) {
        RunningWorld.aReadingBegins();
    }
}
