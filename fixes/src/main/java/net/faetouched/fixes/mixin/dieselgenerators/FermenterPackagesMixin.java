package net.faetouched.fixes.mixin.dieselgenerators;

import com.jesz.createdieselgenerators.content.bulk_fermenter.BulkFermenterUnpackingHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.dieselgenerators.FermenterPart;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code fermenter_packages}: while a package is unpacked, the handler sets {@code packagerMode} on the block the
 * packager faces, but the shared inventory asks its controller. Without it, the inventory takes no more of an item once
 * it has one full stack, and Create throws away what is left. The handler gets the controller instead, or nothing if
 * a block of the fermenter is gone: then it refuses the package. Where the package goes in doesn't change.
 */
@Mixin(value = BulkFermenterUnpackingHandler.class, remap = false)
public abstract class FermenterPackagesMixin {

    @ModifyExpressionValue(method = "unpack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity faetouched_fixes$setItOnTheController(BlockEntity faced) {
        return FermenterPart.controllerOf(faced);
    }
}
