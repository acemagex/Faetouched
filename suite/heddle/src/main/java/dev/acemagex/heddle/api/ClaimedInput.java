package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * An answer of {@link InputClaims}: whose claim it is (for logs; never to name the claiming mod), its band, and whether
 * it came from a claimed place, a claimed kind, or a scene's pick volume under this client's crosshair (band
 * {@link Integer#MAX_VALUE}: the picker consumes that press whatever asks).
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1). Documentation: suite/heddle/docs/claims.md.
 */
public record ClaimedInput(ResourceLocation owner, int band, ClaimSource source) {
    public ClaimedInput {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(source, "source");
    }

    /** True when this claim stands above the asker's band (a stint's 20 over a spell's 10); an equal band does not. */
    public boolean outranks(final int askerBand) {
        return band > askerBand;
    }
}
