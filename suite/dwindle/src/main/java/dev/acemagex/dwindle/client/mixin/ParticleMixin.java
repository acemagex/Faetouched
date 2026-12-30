package dev.acemagex.dwindle.client.mixin;

import dev.acemagex.dwindle.client.Specks;
import javax.annotation.Nullable;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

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

    @Unique
    @Nullable
    private Specks.Fit dwindle$fitted;

    @Override
    public void dwindle$fit(final Specks.Fit fit, final Vec3 given) {
        dwindle$fitted = fit;
        scale(fit.size());
        xd = given.x + (xd - given.x) * fit.toss();
        yd = given.y + (yd - given.y) * fit.toss();
        zd = given.z + (zd - given.z) * fit.toss();
        gravity *= fit.gravity();
    }

    @Override
    @Nullable
    public Specks.Fit dwindle$fitted() {
        return dwindle$fitted;
    }
}
