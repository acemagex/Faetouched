package wicketlook.mixin;

import net.minecraft.server.ReloadableServerResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wicketlook.Held;

/** Every reading of all the game's data: recipes, functions, loot and the rest. */
@Mixin(value = ReloadableServerResources.class, remap = false)
abstract class DataReadMixin {
    @Inject(method = "loadResources", at = @At("HEAD"), remap = false)
    private static void wicketlook$reads(CallbackInfoReturnable<?> ci) { Held.reads(); }
}
