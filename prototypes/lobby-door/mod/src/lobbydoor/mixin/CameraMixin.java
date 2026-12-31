package lobbydoor.mixin;

import lobbydoor.Door;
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

@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {
    @Shadow private Vec3 position;
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 p);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);
    @Shadow public abstract FogType getFluidInCamera();

    @Inject(method = "setup", at = @At("RETURN"))
    private void lobbydoor$place(BlockGetter l, Entity e, boolean third, boolean mirrored, float part, CallbackInfo ci) {
        if (Door.isDrawing()) {
            detached = false;
            setRotation(Door.yaw(), Door.pitch(), Door.roll());
            setPosition(Door.eye());
        } else {
            Vec3 rest = Door.rest();
            if (rest != Vec3.ZERO) setPosition(position.add(rest));
        }
    }

    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$water(CallbackInfoReturnable<FogType> ci) {
        if (!Door.asksForWater()) return;
        Vec3 was = position;
        Door.askingForWater(true);
        setPosition(Door.behindTheDoor());
        try { ci.setReturnValue(getFluidInCamera()); } finally {
            setPosition(was);
            Door.askingForWater(false);
        }
    }
}
