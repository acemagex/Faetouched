package dev.acemagex.heddle.api;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/**
 * A claim by kind ({@link InputClaims#claimKinds}): every block whose block is in {@code blocks} and every entity whose
 * type is in {@code entities}, in every dimension, takes the player's input in this band for these buttons. One per
 * owner: a later one replaces the owner's earlier one; both sets empty clears it ({@code buttons} may then be anything).
 * Not saved: cleared when the server stops.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1). Documentation: suite/heddle/docs/claims.md.
 */
public record KindClaim(ResourceLocation owner, int band, Set<PickButton> buttons, Set<Block> blocks, Set<EntityType<?>> entities) {
    public KindClaim {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(buttons, "buttons");
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(entities, "entities");
        if (band < 0 || band > InputClaimRequest.MAX_BAND) throw new IllegalArgumentException("a claim's band is 0 to " + InputClaimRequest.MAX_BAND + ", not " + band);
        if (buttons.isEmpty() && !(blocks.isEmpty() && entities.isEmpty())) throw new IllegalArgumentException("a claim takes at least one button");
        buttons = buttons.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(buttons));
        blocks = Set.copyOf(blocks);
        entities = Set.copyOf(entities);
    }

    /** Whether this claim clears the owner's. */
    public boolean isEmpty() {
        return blocks.isEmpty() && entities.isEmpty();
    }
}
