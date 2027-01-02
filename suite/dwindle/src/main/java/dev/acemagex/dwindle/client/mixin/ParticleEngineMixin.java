package dev.acemagex.dwindle.client.mixin;

import dev.acemagex.dwindle.client.Specks;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every speck that the game or another mod asks for by its kind is made here. */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void dwindle$born(final ParticleOptions kind, final double x, final double y, final double z, final double dx, final double dy, final double dz,
            final CallbackInfoReturnable<Particle> made) {
        if (made.getReturnValue() instanceof Specks.Speck speck) Specks.born(speck, x, y, z, new Vec3(dx, dy, dz));
    }

    /** The crumbs of a blow are made without a word to the method above. Only what the player here strikes comes this way. */
    @Inject(method = "addBlockHitEffects", at = @At("HEAD"), cancellable = true)
    private void dwindle$struck(final BlockPos pos, final BlockHitResult at, final CallbackInfo info) {
        if (Specks.struck((ParticleEngine) (Object) this, at)) info.cancel();
    }

    @Inject(method = "tickParticle", at = @At("HEAD"))
    private void dwindle$ticks(final Particle one, final CallbackInfo info) {
        Specks.ticks(one instanceof Specks.Speck speck ? speck : null);
    }

    @Inject(method = "tickParticle", at = @At("RETURN"))
    private void dwindle$ticked(final Particle one, final CallbackInfo info) {
        Specks.ticks(null);
    }
}
