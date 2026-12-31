package dev.acemagex.trellis.core.rules;

import java.util.Locale;

/** The small closed sets the rules and the data share. Plain Java: nothing of the game. */
public final class Kinds {

    private Kinds() {
    }

    /** The gardening tool's modes. The trowel is a mode once bought; the fist spends nothing. */
    public enum Mode {
        MATTOCK, WATERING_CAN, SCYTHE, BRUSH, FIST, TROWEL;

        /** The three modes with charges, in this order everywhere (charges, the view, the checkpoint). */
        public static final Mode[] CHARGED = { MATTOCK, WATERING_CAN, SCYTHE };

        public boolean charged() {
            return this == MATTOCK || this == WATERING_CAN || this == SCYTHE;
        }

        public int chargeIndex() {
            return switch (this) {
                case MATTOCK -> 0;
                case WATERING_CAN -> 1;
                case SCYTHE -> 2;
                default -> -1;
            };
        }

        /** So many modes on, or back below nought, round and round. */
        public Mode turned(final int steps) {
            return values()[Math.floorMod(ordinal() + steps, values().length)];
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What a tier may introduce (each tier keeps those below it). Pests and weeds come with a tier's mixes instead. */
    public enum Mechanic {
        OBSTACLES, SMALL_ROCKS, RINGS, MEDIUM_ROCKS, SHORT_GRASS, TROWEL, SPARES, TALL_GRASS, LARGE_ROCKS;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Grade { EASY, MEDIUM, HARD }

    public enum Movement { WALKING, FLYING, BURROWING }

    public enum Pattern { PLAIN, FLEE, SWARM }

    /** How a session ended. */
    public enum EndKind { WON, FAILED }

    /** What mana buys. */
    public enum Purchase { SUMMON, RAISE, SPARE, TROWEL }

    /** Reads an enum from its lower-case key; null when none matches. */
    public static <E extends Enum<E>> E parse(final Class<E> type, final String key) {
        for (final E e : type.getEnumConstants()) {
            if (e.name().toLowerCase(Locale.ROOT).equals(key)) return e;
        }
        return null;
    }
}
