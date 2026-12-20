package dev.acemagex.heddle.api;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * What a mod claims for a player's input ({@link InputClaims#claim}): its owner (a name in the mod's own namespace, for
 * logs and answers), the level, the place, the band (0 to 29, activities.md's bands: a stint's 20, a spell asks from 10)
 * and the buttons it takes (not empty).
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1). Documentation: suite/heddle/docs/claims.md.
 */
public record InputClaimRequest(ResourceLocation owner, ServerLevel level, ClaimPlace place, int band, Set<PickButton> buttons) {
    /** The highest band (activities.md: 0 to 29). */
    public static final int MAX_BAND = 29;

    public InputClaimRequest {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(place, "place");
        Objects.requireNonNull(buttons, "buttons");
        if (band < 0 || band > MAX_BAND) throw new IllegalArgumentException("a claim's band is 0 to " + MAX_BAND + ", not " + band);
        if (buttons.isEmpty()) throw new IllegalArgumentException("a claim takes at least one button");
        buttons = Set.copyOf(EnumSet.copyOf(buttons));
    }
}
