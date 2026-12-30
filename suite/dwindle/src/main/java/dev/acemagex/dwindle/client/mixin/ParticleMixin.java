package dev.acemagex.dwindle.client.mixin;

import dev.acemagex.dwindle.client.Specks;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** A speck can be made smaller, slower and lighter. */
@Mixin(Particle.class)
abstract class ParticleMixin implements Specks.Speck {

    @Shadow
    protected double xd;
    @Shadow
    protected double yd;
    @Shadow
    protected double zd;
    @Shadow
    protected float gravity;

    @Shadow
    public abstract Particle scale(float by);

    @Override
    public void dwindle$fit(final float size, final float toss, final float gravity) {
        scale(size);
        xd *= toss;
        yd *= toss;
        zd *= toss;
        this.gravity *= gravity;
    }
}
