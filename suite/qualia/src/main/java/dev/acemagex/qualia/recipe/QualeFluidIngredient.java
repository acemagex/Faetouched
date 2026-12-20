package dev.acemagex.qualia.recipe;

import com.mojang.serialization.MapCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.qualia.Qualia;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.FluidIngredientType;

/**
 * {@code qualia:fluid_quale} (0.8.0): a fluid ingredient that takes the fluids it names and requires a grade of each,
 * used inside NeoForge's sized form (Create writes {@code amount} beside the fields, Multiblocked2 the same).
 *
 * <pre>{"type": "qualia:fluid_quale", "fluids": "minecraft:water", "require": [{"quale": "mypack:purity", "at_least": 80}], "amount": 250}</pre>
 *
 * Not simple. Its example stacks are 1000 mB of each fluid named, with no marker (no recipe viewer draws a fluid's
 * components); Create's basin index needs them.
 */
public final class QualeFluidIngredient extends FluidIngredient {

    public static final MapCodec<QualeFluidIngredient> CODEC = StrictMap.of(RecordCodecBuilder.mapCodec(i -> i.group(
            Members.codec(BuiltInRegistries.FLUID).fieldOf("fluids").forGetter(QualeFluidIngredient::fluids),
            Demands.CODEC.fieldOf("require").forGetter(QualeFluidIngredient::require)
    ).apply(i, QualeFluidIngredient::new)), Set.of("type", "fluids", "require", "amount"), "a qualia:fluid_quale ingredient");

    /** On the network: the fluids as written and the requirements, each as JSON text (no NBT, which has no booleans). */
    public static final StreamCodec<ByteBuf, QualeFluidIngredient> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), i -> i.fluids().written(),
            Demands.STREAM_CODEC, QualeFluidIngredient::require,
            (fluids, require) -> new QualeFluidIngredient(Members.read(BuiltInRegistries.FLUID, fluids).getOrThrow(IllegalStateException::new), require));

    private final Members<Fluid> fluids;
    private final Demands require;
    private final DemandCheck check;

    public QualeFluidIngredient(final Members<Fluid> fluids, final Demands require) {
        this.fluids = Objects.requireNonNull(fluids, "fluids");
        this.require = Objects.requireNonNull(require, "require");
        this.check = new DemandCheck(require);
    }

    public Members<Fluid> fluids() {
        return fluids;
    }

    public Demands require() {
        return require;
    }

    @Override
    public boolean test(final FluidStack stack) {
        if (stack == null || stack.isEmpty() || !fluids.contains(stack.getFluidHolder())) return false;
        return check.passes(Qualia.core(), stack);
    }

    @Override
    protected Stream<FluidStack> generateStacks() {
        return fluids.now().stream().map(h -> new FluidStack(h, 1000));
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public FluidIngredientType<?> getType() {
        return QualiaRecipes.FLUID_QUALE.get();
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof QualeFluidIngredient q && q.fluids.equals(fluids) && q.require.equals(require);
    }

    @Override
    public int hashCode() {
        return Objects.hash(fluids, require);
    }
}
