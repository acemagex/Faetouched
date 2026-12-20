package dev.acemagex.trellis.core.rules;

/**
 * The pests' damage filter as a pure verdict (the contract's "Pests", "The damage filter"): only a player's own attack
 * made with the gardening tool in its fist mode, by a holder of the pest's plot, hits, wherever the pest stands; /kill
 * and falling out of the world remove it; everything else (other weapons, arrows, fire, lava, falling, drowning,
 * explosions, other mobs, other mods' area attacks) does nothing. The world side reads the damage source into these.
 */
public final class DamageRule {

    private DamageRule() {
    }

    public enum Verdict { NOTHING, HIT, REMOVE }

    /** The damage types that remove a pest outright. */
    public static final String KILL = "minecraft:generic_kill";
    /** Falling out of the world: {@code DamageTypes.FELL_OUT_OF_WORLD}, whose ID is {@code out_of_world} in 1.21.1. */
    public static final String VOID = "minecraft:out_of_world";
    /** A player's melee attack (sweeps included). */
    public static final String PLAYER_ATTACK = "minecraft:player_attack";

    /**
     * @param damageType     the damage type's ID
     * @param byPlayer       the source's direct entity is a player (not an arrow or another mob)
     * @param toolInFistMode that player's main hand holds the gardening tool in its fist mode
     * @param holder         that player holds the pest's plot
     */
    public static Verdict of(final String damageType, final boolean byPlayer, final boolean toolInFistMode, final boolean holder) {
        if (KILL.equals(damageType) || VOID.equals(damageType)) return Verdict.REMOVE;
        if (PLAYER_ATTACK.equals(damageType) && byPlayer && toolInFistMode && holder) return Verdict.HIT;
        return Verdict.NOTHING;
    }
}
