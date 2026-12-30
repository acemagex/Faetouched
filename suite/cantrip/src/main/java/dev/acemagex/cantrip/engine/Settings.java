package dev.acemagex.cantrip.engine;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The engine's settings (sketch 10), a plain record: the server config refreshes one on load and reload, the tests build
 * one directly. The defaults are the contract's and the author's answers (2026-12-12).
 *
 * <p>The resistance clamp's ends are settings (the author: "A weakness or resistance is percentage based. It can go over
 * 100% (doubling)", and a resistance past 100 heals): {@code resistanceFloor} -10000 and {@code resistanceCeiling} 10000
 * are, in effect, no clamp; {@code playerResistanceCeiling} holds a player, and a player's summon, at 100 (immune, never
 * healed by an element; the author, 2026-12-12: "A player can't pass 100% resistance").
 *
 * <p>{@code rounding} is how a hit's amount rounds (the {@link Rounding} rule): up by default, the reference game's rule
 * (the author, 2026-12-12: "I'd like to mimic that choice"); toward zero is an optional mode.
 *
 * @param creatureTickBudget at most this many actions a tick of one creature's own reactions [contract 2.9]
 * @param breaks             the break meter's numbers for the pack; a Species may have its own share, window and pause
 * @param physicalCeiling    the highest a creature's resistance to {@code physicalElements} counts as before a break, so a
 *                           weapon always gets through (the author, 2026-12-14: "cannot go above 99%")
 * @param boltCap            the most bolts of one volley, whatever its spell asks for; the default is the author's (2026-12-24)
 */
public record Settings(int maxDepth, int rootBudget, int playerTickBudget, int hitsPerTargetTick, int queueCap, int rootExpiry,
        int combatLinger, int assistWindow, int hurtLinkWindow, int resistanceFloor, int summonCap, boolean creativeFree,
        int resistanceCeiling, int playerResistanceCeiling, Rounding rounding, int creatureTickBudget, Breaks breaks, int physicalCeiling,
        Set<ResourceLocation> physicalElements, int boltCap) {

    /**
     * The break meter [contract 2.13].
     *
     * @param share        the meter's size, a percentage of a creature's maximum health
     * @param weaknessFill how much more a hit on a weakness fills, a percentage of what it lands
     * @param window       how long a creature stays broken, in ticks
     * @param decay        ticks with no fill after which a meter empties; 0 for never
     * @param lockout      ticks after a window during which the meter does not fill
     */
    public record Breaks(int share, int weaknessFill, int window, int decay, int lockout) {
        public static final Breaks DEFAULTS = new Breaks(25, 100, 100, 0, 100);
    }

    public static final Set<ResourceLocation> PHYSICAL = Set.of(ResourceLocation.fromNamespaceAndPath("cantrip", "physical"));

    /** A placeholder: the most bolts of a volley is the author's to choose. */
    public static final int BOLT_CAP = 64;
    public static final int NO_FLOOR = -10000;
    public static final int NO_CEILING = 10000;

    public static final Settings DEFAULTS = new Settings(4, 48, 24, 8, 64, 600, 100, 60, 20, NO_FLOOR, 8, true, NO_CEILING, 100, Rounding.UP);

    public Settings {
        physicalElements = Set.copyOf(physicalElements);
    }

    /** The fifteen settings before the enemy rules; those at their defaults. */
    public Settings(final int maxDepth, final int rootBudget, final int playerTickBudget, final int hitsPerTargetTick, final int queueCap,
            final int rootExpiry, final int combatLinger, final int assistWindow, final int hurtLinkWindow, final int resistanceFloor,
            final int summonCap, final boolean creativeFree, final int resistanceCeiling, final int playerResistanceCeiling, final Rounding rounding) {
        this(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow, hurtLinkWindow,
                resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, 8, Breaks.DEFAULTS, 99, PHYSICAL,
                BOLT_CAP);
    }

    /** The twelve settings of the first version; the clamp's ceilings at their defaults. */
    public Settings(final int maxDepth, final int rootBudget, final int playerTickBudget, final int hitsPerTargetTick, final int queueCap,
            final int rootExpiry, final int combatLinger, final int assistWindow, final int hurtLinkWindow, final int resistanceFloor,
            final int summonCap, final boolean creativeFree) {
        this(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow, hurtLinkWindow,
                resistanceFloor, summonCap, creativeFree, NO_CEILING, 100, Rounding.UP);
    }

    /** The fourteen settings before the rounding rule; rounding up, the default. */
    public Settings(final int maxDepth, final int rootBudget, final int playerTickBudget, final int hitsPerTargetTick, final int queueCap,
            final int rootExpiry, final int combatLinger, final int assistWindow, final int hurtLinkWindow, final int resistanceFloor,
            final int summonCap, final boolean creativeFree, final int resistanceCeiling, final int playerResistanceCeiling) {
        this(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow, hurtLinkWindow,
                resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, Rounding.UP);
    }

    public Settings withMaxDepth(final int depth) {
        return new Settings(depth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, creatureTickBudget, breaks,
                physicalCeiling, physicalElements, boltCap);
    }

    public Settings withRounding(final Rounding r) {
        return new Settings(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, r, creatureTickBudget, breaks,
                physicalCeiling, physicalElements, boltCap);
    }

    public Settings withBreaks(final Breaks b) {
        return new Settings(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, creatureTickBudget, b,
                physicalCeiling, physicalElements, boltCap);
    }

    public Settings withCreatureTickBudget(final int budget) {
        return new Settings(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, budget, breaks,
                physicalCeiling, physicalElements, boltCap);
    }

    public Settings withPhysical(final int ceiling, final Set<ResourceLocation> elements) {
        return new Settings(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, creatureTickBudget, breaks,
                ceiling, elements, boltCap);
    }

    public Settings withBoltCap(final int most) {
        return new Settings(maxDepth, rootBudget, playerTickBudget, hitsPerTargetTick, queueCap, rootExpiry, combatLinger, assistWindow,
                hurtLinkWindow, resistanceFloor, summonCap, creativeFree, resistanceCeiling, playerResistanceCeiling, rounding, creatureTickBudget, breaks,
                physicalCeiling, physicalElements, most);
    }

    /** The ceiling a combatant's resistance is held to: a player's own, else the creatures'. */
    public int ceilingFor(final boolean player) {
        return player ? Math.min(resistanceCeiling, playerResistanceCeiling) : resistanceCeiling;
    }
}
