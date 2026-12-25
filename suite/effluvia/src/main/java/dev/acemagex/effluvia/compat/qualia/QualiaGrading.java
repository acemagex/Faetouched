package dev.acemagex.effluvia.compat.qualia;

import com.mojang.serialization.Codec;
import dev.acemagex.effluvia.world.StackGrading;
import dev.acemagex.qualia.api.GasGrade;
import dev.acemagex.qualia.api.QualiaApi;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;

/** Qualia's values as the grades of gas. Loaded only with Qualia. */
public final class QualiaGrading implements StackGrading {

    private static final ResourceLocation VALUES = ResourceLocation.fromNamespaceAndPath("qualia", "values");

    @Override
    public Object merge(final Object there, final int layers, final Object comes, final int more) {
        return QualiaApi.gas().merge((GasGrade) there, layers, (GasGrade) comes, more);
    }

    @Override
    public Codec<Object> codec() {
        return QualiaApi.gas().codec().xmap(g -> g, o -> (GasGrade) o);
    }

    @Override
    public Map<DataComponentType<?>, Tag> intoTank(final Object grade, final FluidStack stack) {
        final Tag left = QualiaApi.gas().intoTank((GasGrade) grade, stack);
        return left == null ? Map.of() : Map.of(BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(VALUES).orElseThrow(), left);
    }

    @Override
    public Object fromStack(final FluidStack stack) {
        return QualiaApi.gas().fromTank(stack, null);
    }
}
