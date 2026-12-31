package dev.acemagex.wicket.client.doorway.mixin;

import dev.acemagex.wicket.client.doorway.Sight;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What stands before the door over there would else be seen in the doorway without the land it stands on. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void wicket$beforeTheDoor(final Entity e, final Frustum f, final double x, final double y, final double z, final CallbackInfoReturnable<Boolean> ci) {
        if (Sight.leavesOut(e.getBoundingBoxForCulling())) ci.setReturnValue(false);
    }
}
