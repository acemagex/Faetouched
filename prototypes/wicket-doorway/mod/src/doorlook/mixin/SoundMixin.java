package doorlook.mixin;

import doorlook.Scene;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts the menu's click where it is asked for: this client is muted, and may have nothing to play it on. */
@Mixin(SoundManager.class)
abstract class SoundMixin {
    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"))
    private void doorlook$heard(SoundInstance sound, CallbackInfo ci) { if (sound != null && sound.getLocation().getPath().equals("ui.button.click")) Scene.clicks++; }
}
