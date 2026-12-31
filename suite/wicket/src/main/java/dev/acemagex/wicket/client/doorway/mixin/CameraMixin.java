package dev.acemagex.wicket.client.doorway.mixin;

import dev.acemagex.wicket.client.doorway.Crossing;
import dev.acemagex.wicket.client.doorway.Sight;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where the game's camera stands while the world beyond the doorway is drawn, and for a moment after the step through it. Late, so that no other mod moves it afterwards. */
@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {

    @Shadow
    private Vec3 position;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 p);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch, float roll);

    @Shadow
    public abstract FogType getFluidInCamera();

    @Inject(method = "setup", at = @At("RETURN"))
    private void wicket$place(final BlockGetter level, final Entity of, final boolean third, final boolean mirrored, final float part, final CallbackInfo ci) {
        if (Sight.isDrawing()) {
            detached = false;
            setRotation(Sight.yaw(), Sight.pitch(), Sight.roll());
            setPosition(Sight.eye());
            return;
        }
        final Vec3 rest = Crossing.rest();
        if (rest != Vec3.ZERO) setPosition(position.add(rest));
    }

    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void wicket$water(final CallbackInfoReturnable<FogType> ci) {
        if (!Sight.asksForWater()) return;
        final Vec3 was = position;
        Sight.askingForWater(true);
        setPosition(Sight.behindTheDoor());
        try {
            ci.setReturnValue(getFluidInCamera());
        } finally {
            setPosition(was);
            Sight.askingForWater(false);
        }
    }
}
