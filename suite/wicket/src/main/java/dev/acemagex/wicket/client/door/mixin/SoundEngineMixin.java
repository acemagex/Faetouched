package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world beside the castle is silent: the ear is in the castle, and the world's places mean nothing there. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void wicket$plays(final SoundInstance s, final CallbackInfo ci) {
        if (Sessions.inBack()) ci.cancel();
    }

    @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
    private void wicket$later(final SoundInstance s, final int ticks, final CallbackInfo ci) {
        if (Sessions.inBack()) ci.cancel();
    }

    @Inject(method = "queueTickingSound", at = @At("HEAD"), cancellable = true)
    private void wicket$goesOn(final TickableSoundInstance s, final CallbackInfo ci) {
        if (Sessions.inBack()) ci.cancel();
    }
}
