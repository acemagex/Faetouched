package net.faetouched.fixes.mixin.immersiveportals;

import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game's particles, and the ones that join them with the next tick. */
@Mixin(ParticleEngine.class)
public interface ParticleEngineAccess {

    @Accessor("particles")
    Map<ParticleRenderType, Queue<Particle>> faetouched_fixes$particles();

    @Accessor("particlesToAdd")
    Queue<Particle> faetouched_fixes$particlesToAdd();
}
