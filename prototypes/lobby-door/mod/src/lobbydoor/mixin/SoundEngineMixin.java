package lobbydoor.mixin;

import lobbydoor.Sessions;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The save beside the lobby is silent: the ear is in the lobby, and the save's places mean nothing there. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$play(SoundInstance s, CallbackInfo ci) { if (Sessions.isSilent()) ci.cancel(); }

    @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$later(SoundInstance s, int ticks, CallbackInfo ci) { if (Sessions.isSilent()) ci.cancel(); }

    @Inject(method = "queueTickingSound", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$ticking(TickableSoundInstance s, CallbackInfo ci) { if (Sessions.isSilent()) ci.cancel(); }
}
