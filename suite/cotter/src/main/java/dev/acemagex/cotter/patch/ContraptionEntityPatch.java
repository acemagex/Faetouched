package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import dev.acemagex.cotter.contraption.Cargo;
import dev.acemagex.cotter.contraption.Riding;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A contraption sets its blocks down: each has its own again. */
@Mixin(AbstractContraptionEntity.class)
abstract class ContraptionEntityPatch {

    @WrapOperation(method = "disassemble", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/Contraption;addBlocksToWorld(Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/contraptions/StructureTransform;)V"))
    private void cotter$setDown(final Contraption contraption, final Level world, final StructureTransform transform, final Operation<Void> create) {
        final Cargo cargo = Riding.unload(contraption);
        create.call(contraption, world, transform);
        Riding.setDown(contraption, cargo, world, transform);
    }
}
