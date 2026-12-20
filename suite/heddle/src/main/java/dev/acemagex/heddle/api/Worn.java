package dev.acemagex.heddle.api;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;

/**
 * What a living entity wears (H-C5): its armour, and its Curios slots when Curios is installed (read through a hook
 * loaded only with Curios, so no mod names Curios to ask), with {@link WornChangeEvent} when either changes. Either side:
 * a client answers from what it was sent (armour of every entity it sees; Curios syncs a player's curios to the players
 * tracking them). Implemented by Heddle only; reached through {@link HeddleApi#worn()}.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 5). Documentation: suite/heddle/docs/actions.md.
 */
public interface Worn {
    /** The non-empty stacks it wears: its armour slots (head, chest, legs, feet, body), then its Curios slots, cosmetic ones left out. */
    List<WornStack> of(LivingEntity entity);

    /** True when Curios is installed and its hook loaded. */
    boolean curios();
}
