package dev.acemagex.heddle.api;

import net.minecraft.resources.ResourceLocation;

/**
 * Names of what an activity may claim ({@link ActivityRules#claims()}). Two running activities that claim the same name
 * conflict, and the arbiter settles it by priority. A mod may make its own names, in its own namespace.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 5).
 */
public final class Claims {

    /** The attack button on the blocks the claimant applies to: ordinary mining there is the claimant's. */
    public static final ResourceLocation ATTACK = ResourceLocation.fromNamespaceAndPath("heddle", "attack");
    /** The player's one beat: two beats at once cannot be played. */
    public static final ResourceLocation BEAT = ResourceLocation.fromNamespaceAndPath("heddle", "beat");
    /**
     * The use button, held for something that lasts: a stint's session and a spell's channel both claim it, so a stint
     * begun mid-channel ends the channel (it sits in a lower band and ends when outranked), never the other way. Since
     * 0.11.0 (api-sketch-0.11.md, section 2.1; Cantrip's contract, H-C6 (b)).
     */
    public static final ResourceLocation USE = ResourceLocation.fromNamespaceAndPath("heddle", "use");

    private Claims() {
    }
}
