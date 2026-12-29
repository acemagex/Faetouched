package net.faetouched.fixes.mixin.neoforge;

import java.util.List;
import java.util.Map;

import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fix {@code neoforge_edge_reactions}: which fluid types have a reaction, as mods have registered them. */
@Mixin(value = FluidInteractionRegistry.class, remap = false)
public interface FluidInteractionsAccessor {

    @Accessor(value = "INTERACTIONS", remap = false)
    static Map<FluidType, List<FluidInteractionRegistry.InteractionInformation>> faetouched_fixes$interactions() {
        throw new AssertionError("replaced by Mixin");
    }
}
