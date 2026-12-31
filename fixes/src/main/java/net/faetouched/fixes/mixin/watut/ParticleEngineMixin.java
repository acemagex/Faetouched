package net.faetouched.fixes.mixin.watut;

import net.faetouched.fixes.fix.watut.ParticleWorld;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code watut_closed_worlds}: the engine that {@link WorldChangeMixin} tells of a new world. */
@Mixin(targets = "com.corosus.watut.client.CustomParticleEngine", remap = false)
public abstract class ParticleEngineMixin implements ParticleWorld {

    @Shadow
    public abstract void setLevel(ClientLevel level);

    @Inject(method = "<init>", at = @At("TAIL"))
    private void faetouched_fixes$known(CallbackInfo ci) {
        Engine.made(this);
    }

    @Unique
    @Override
    public void faetouched_fixes$world(ClientLevel level) {
        setLevel(level);
    }
}
