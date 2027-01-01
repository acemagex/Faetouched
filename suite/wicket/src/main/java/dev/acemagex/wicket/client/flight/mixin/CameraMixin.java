package dev.acemagex.wicket.client.flight.mixin;

import dev.acemagex.wicket.client.flight.View;
import dev.acemagex.wicket.flight.Way;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The camera on its way into the castle. Late, so that no other mod moves it afterwards. The name of what it puts in is not one
 * of the door's: without it there is no flight, and the door is as sound as before.
 */
@Mixin(value = Camera.class, priority = 1600)
public abstract class CameraMixin {

    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 p);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch, float roll);

    @Inject(method = "setup", at = @At("RETURN"))
    private void wicketFlight$place(final BlockGetter level, final Entity of, final boolean third, final boolean mirrored, final float part, final CallbackInfo ci) {
        final Way.Eye e = View.eye();
        if (e == null) return;
        // the player who waits in the hall isn't drawn: the eye ends in theirs
        detached = false;
        setRotation((float) e.yaw(), (float) e.pitch(), 0);
        setPosition(new Vec3(e.x(), e.y(), e.z()));
    }
}
