package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import dev.acemagex.cotter.grade.Machines;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The spout: one item and so much of its fluid go in. */
@Mixin(FillingBySpout.class)
abstract class FillingBySpoutPatch {

    @WrapOperation(method = "fillItem", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/transfer/FillingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private static List<ItemStack> cotter$filled(final FillingRecipe recipe, final RandomSource random, final Operation<List<ItemStack>> create, final Level level, final int amount, final ItemStack in, final FluidStack fluid) {
        Machines.pours(level, fluid, amount);
        try {
            return Machines.filled(create.call(recipe, random), level, in, recipe);
        } finally {
            Machines.done();
        }
    }
}
