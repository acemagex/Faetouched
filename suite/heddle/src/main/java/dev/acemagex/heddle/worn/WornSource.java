package dev.acemagex.heddle.worn;

import dev.acemagex.heddle.api.WornStack;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;

/**
 * Worn stacks beyond armour, from an optional mod (suite/heddle/docs/zone-watches-and-input.md): implemented only by
 * {@code dev.acemagex.heddle.compat.curios.CuriosWorn}, loaded when Curios is present from
 * {@code META-INF/heddle/common-hooks.properties}; the hook posts its own changes as {@code WornChangeEvent}s. Internal.
 */
public interface WornSource {
    /** The entity's non-empty stacks in this source's slots, cosmetic ones left out. */
    List<WornStack> stacks(LivingEntity entity);
}
