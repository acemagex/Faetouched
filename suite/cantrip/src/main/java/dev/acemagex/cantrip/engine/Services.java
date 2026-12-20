package dev.acemagex.cantrip.engine;

import java.util.Optional;
import java.util.UUID;

/** The small injected services of sketch 5: clocks, the casters' charge books, and whose loadout a bearer has. */
public final class Services {

    private Services() {
    }

    @FunctionalInterface
    public interface Clock {
        long now();
    }

    /** A player's own Heddle clock (it stands still while the player is logged out); game time for everything else. */
    public interface Clocks {
        Clock of(UUID who);

        Clock game();
    }

    /**
     * The charge book of the staff a caster bears (its attuned staff), and the caster's own tempo. M2b keeps the book in
     * the staff's component, so charges travel with the staff (the author, 2026-12-12: "They are stored on the staff."),
     * and the tempo in the player's PlayerData.
     */
    public interface CasterStore {
        ChargeBook of(UUID caster);

        Tempo tempo(UUID caster);
    }

    /** A bearer's attuned staff and worn curios, if it has either. */
    @FunctionalInterface
    public interface Loadouts {
        Optional<Loadout> of(UUID bearer);
    }

    /**
     * The seams of the author's open choices that are code, not data (sketch 9): how a hit of several damage types is
     * dealt (choice 8.3) and what a ward stops (choice 8.5). One answer of each is built.
     */
    public record Policies(MultiType multiType, WardRule ward) {
        public static final Policies DEFAULTS = new Policies(MultiType.PER_TYPE, WardRule.HIT_COUNT);
    }

    /** Choice 8.3: a damage piece with no element of its own hits once per damage type for the full amount. SPLIT
     *  (the amount shared, the remainder to the first types) and CONVERT are the other answers, not built. */
    public enum MultiType { PER_TYPE }

    /** Choice 8.5: one ward stops one whole Cantrip hit of at least 1. POOL (wards as points) is the other, not built. */
    public enum WardRule { HIT_COUNT }
}
