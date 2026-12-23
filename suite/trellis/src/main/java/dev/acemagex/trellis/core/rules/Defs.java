package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Kinds.Grade;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Kinds.Movement;
import dev.acemagex.trellis.core.rules.Kinds.Pattern;
import java.util.Map;
import java.util.Set;

/** The data the rules read, as records: one per data kind (suite/trellis/docs/data-formats.md). Times in seconds. */
public final class Defs {

    private Defs() {
    }

    /** {@code produce}: the item a grown plant leaves when it is harvested by hand after the garden, by its ID; empty for none. */
    public record Species(String id, int tier, int difficulty, int plot, double water, double growth, double hardiness,
                          double fertility, int mana, double wilt, String model, String produce) {

        /** The same species leaving nothing but seeds. */
        public Species withoutProduce() {
            return new Species(id, tier, difficulty, plot, water, growth, hardiness, fertility, mana, wilt, model, "");
        }
    }

    public record PestType(String id, Grade grade, Movement movement, double speed, int health, double strength,
                           Pattern pattern, int group, String model) {
    }

    public record WeedType(String id, Grade grade, double fertility, int health, int damage, String model) {
    }

    /** A tier's own data; {@code weeds} and {@code pests} map type IDs to weights (empty: none at this tier). */
    public record TierDef(int tier, Set<Mechanic> introduces, double timer, int rounds, Map<String, Integer> weeds,
                          double weedInterval, Map<String, Integer> pests, double pestInterval, int pestCap,
                          double defenceMultiplier, BoardShares board) {
    }

    /** The generator's shares of the interior. A tier's {@code board} is merged over the settings' key by key. */
    public record BoardShares(double smallRocks, double mediumRocks, double largeRocks, double grass, double tallGrassPart,
                              double obstacles, int ringsPer, double weedsPer100, int weedsMax, double tilled) {

        public static final BoardShares DEFAULT = new BoardShares(0.08, 0.04, 0.02, 0.20, 0.333, 0.04, 50, 2, 4, 0.10);
    }

    public record Prices(int summon, int raise, int spare, int trowel, int trowelUses, int brushPerDifficulty) {

        public static final Prices DEFAULT = new Prices(8, 10, 4, 12, 3, 6);
    }

    /** The settings, every field with the contract's starting value by default. {@code caps}: mattock, can, scythe. */
    public record Settings(int startMana, int startSeeds, int party, int[] caps, double refill, int maxCap, double waterBoost,
                           Prices prices, double harvestStep, double harvestMax, double eatSeconds, int weedTilesCap,
                           BoardShares board) {

        public static final Settings DEFAULT = new Settings(10, 2, 4, new int[] { 3, 4, 3 }, 15, 8, 5, Prices.DEFAULT,
                0.25, 3, 8, 196, BoardShares.DEFAULT);

        public int cap(final int chargeIndex) {
            return caps[chargeIndex];
        }
    }
}
