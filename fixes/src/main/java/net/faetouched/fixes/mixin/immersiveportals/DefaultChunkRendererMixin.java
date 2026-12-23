package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.faetouched.fixes.fix.immersiveportals.PortalBatchDuck;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tells a batch which render list is about to be drawn, for {@link MultiDrawBatchMixin}. Checked at each draw,
 * not when lists are built: the outer view's translucent blocks are drawn after the portal without a new search.
 *
 * <p>Adapted from Immersive Portals (c) qouteall and contributors and its fork Immersive Portals CE, Apache License 2.0
 * (see META-INF/licenses/immersive_portals.txt); changed for Sodium 0.8.15 and MixinExtras.
 */
@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class DefaultChunkRendererMixin {

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;getCachedBatch(Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)Lnet/caffeinemc/mods/sodium/client/gl/device/MultiDrawBatch;"))
    private MultiDrawBatch faetouched_fixes$bindBatchToView(MultiDrawBatch batch, @Local ChunkRenderList renderList) {
        ((PortalBatchDuck) (Object) batch).faetouched_fixes$bindToView(renderList); // through Object: the class is final
        return batch;
    }
}
