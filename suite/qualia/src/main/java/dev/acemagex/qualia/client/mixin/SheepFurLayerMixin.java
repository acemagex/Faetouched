package dev.acemagex.qualia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.acemagex.qualia.client.ClientLook;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.renderer.entity.layers.SheepFurLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Sheep;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A sheep's wool with a look file's texture, and thicker if the file says so (suite/qualia/docs/look-overlays-and-items.md).
 * The layer reads its texture and its model for the wool and again for the outline of an invisible glowing sheep, and every
 * read is changed here. The game itself puts the model into the sheep's pose and multiplies the dye's colour in.
 */
@Mixin(SheepFurLayer.class)
abstract class SheepFurLayerMixin {

    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V",
            at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Lnet/minecraft/client/renderer/entity/layers/SheepFurLayer;SHEEP_FUR_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation qualia$fleece(final ResourceLocation original, @Local(argsOnly = true) final Sheep sheep) {
        return ClientLook.fleeceFor(sheep, original);
    }

    @ModifyExpressionValue(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V",
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/renderer/entity/layers/SheepFurLayer;model:Lnet/minecraft/client/model/SheepFurModel;"))
    private SheepFurModel<Sheep> qualia$fleeceModel(final SheepFurModel<Sheep> original, @Local(argsOnly = true) final Sheep sheep) {
        return ClientLook.fleeceModelFor(sheep, original);
    }
}
