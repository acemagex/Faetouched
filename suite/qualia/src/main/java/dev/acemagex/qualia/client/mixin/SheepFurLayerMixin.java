package dev.acemagex.qualia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.acemagex.qualia.client.ClientLook;
import net.minecraft.client.renderer.entity.layers.SheepFurLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Sheep;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A sheep's wool with a look file's texture (suite/qualia/docs/look-overlays-and-items.md). The layer reads its texture in
 * two places, for the wool and for the outline of an invisible glowing sheep, and both are changed here. The dye's colour
 * is multiplied in afterwards, by the game.
 */
@Mixin(SheepFurLayer.class)
abstract class SheepFurLayerMixin {

    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V",
            at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Lnet/minecraft/client/renderer/entity/layers/SheepFurLayer;SHEEP_FUR_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation qualia$fleece(final ResourceLocation original, @Local(argsOnly = true) final Sheep sheep) {
        return ClientLook.fleeceFor(sheep, original);
    }
}
