package net.faetouched.fixes.mixin.immersiveportals;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.faetouched.fixes.fix.immersiveportals.PortalBatchDuck;
import net.faetouched.fixes.fix.immersiveportals.ViewOwner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Keeps one view's cached draw commands from being drawn in another. Sodium 0.8 caches them per region and pass and
 * empties them only when a render list changes; Immersive Portals gives every portal layer a render list of its own,
 * so while nothing moves the view through a portal to the same world would find the outer view's commands.
 *
 * <p>The owner is kept on the batch, not the region: Iris swaps a region's batches for its shadow pass every frame,
 * and each keeps its own content.
 *
 * <p>Adapted from Immersive Portals (c) qouteall and contributors and its fork Immersive Portals CE, Apache License 2.0
 * (see META-INF/licenses/immersive_portals.txt); changed for Sodium 0.8.15 and MixinExtras.
 */
@Mixin(value = MultiDrawBatch.class, remap = false)
public abstract class MultiDrawBatchMixin implements PortalBatchDuck {

    @Unique
    private final ViewOwner faetouched_fixes$owner = new ViewOwner();

    @Shadow
    public abstract void clear();

    @Override
    public void faetouched_fixes$bindToView(Object renderList) {
        if (faetouched_fixes$owner.changed(renderList)) {
            clear();
        }
    }
}
