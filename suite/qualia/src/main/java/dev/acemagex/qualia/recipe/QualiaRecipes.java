package dev.acemagex.qualia.recipe;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The two ingredient types (0.8.0), registered with NeoForge; both registries are synced, so a client needs Qualia. */
public final class QualiaRecipes {

    private static final DeferredRegister<IngredientType<?>> INGREDIENTS = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, "qualia");
    private static final DeferredRegister<FluidIngredientType<?>> FLUID_INGREDIENTS = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_INGREDIENT_TYPES, "qualia");

    /**
     * {@code qualia:quale}. Its network form is explicit: the members as written and the requirements as JSON text. The
     * default (the codec through NBT) would turn {@code "stored": true} into a byte.
     */
    public static final DeferredHolder<IngredientType<?>, IngredientType<QualeIngredient>> QUALE = INGREDIENTS.register("quale",
            () -> new IngredientType<>(QualeIngredient.CODEC, QualeIngredient.STREAM_CODEC));
    /** {@code qualia:fluid_quale}, with an explicit network form as {@link #QUALE}. */
    public static final DeferredHolder<FluidIngredientType<?>, FluidIngredientType<QualeFluidIngredient>> FLUID_QUALE = FLUID_INGREDIENTS.register("fluid_quale",
            () -> new FluidIngredientType<>(QualeFluidIngredient.CODEC, QualeFluidIngredient.STREAM_CODEC));

    private QualiaRecipes() {
    }

    public static void register(final IEventBus modBus) {
        INGREDIENTS.register(modBus);
        FLUID_INGREDIENTS.register(modBus);
    }
}
