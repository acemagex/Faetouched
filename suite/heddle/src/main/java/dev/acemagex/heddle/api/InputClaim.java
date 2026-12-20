package dev.acemagex.heddle.api;

/**
 * A live claim on a place ({@link InputClaims#claim}). Live until stopped, until its level unloads, or until the server
 * stops: claims are never saved, so a mod claims again when its server starts. Implemented by Heddle only. Server thread.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1). Documentation: suite/heddle/docs/claims.md.
 */
public interface InputClaim {
    InputClaimRequest request();

    boolean live();

    /** Moves the claim to another place in the same level (a vein shrinking as it is mined), sent as one change. */
    void move(ClaimPlace place);

    void stop();
}
