package dev.acemagex.effluvia.engine;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.Reaction;

/**
 * A reaction with what the engine works out once: its gases as numbers and its vibration.
 *
 * @param partners each partner's gas, in the order of {@link Reaction#with()}, or -1 for a block or a fluid
 * @param product  the gas it makes, or -1
 * @param event    the game event of a firing, or {@link Reaction#SILENT}
 */
record Rule(Reaction def, int gas, int[] partners, int product, String event) {

    static final String FLUID_PLACED = "minecraft:fluid_place";
    private static final String GAS_USED_UP = "minecraft:fluid_pickup";
    private static final String GAS_CHANGED = "minecraft:block_change";
    private static final String BLOCK_CHANGED = "minecraft:block_activate";

    static Rule of(final Reaction r, final Definitions d) {
        return new Rule(r, d.gasIndex(r.gas()),
                r.with().stream().mapToInt(p -> p instanceof final Reaction.OfGas g ? d.gasIndex(g.gas()) : -1).toArray(),
                r.result() instanceof final Reaction.MakeGas g ? d.gasIndex(g.gas()) : -1, event(r));
    }

    private static String event(final Reaction r) {
        if (r.vibration() != null) {
            return r.vibration();
        }
        // The explosion itself is heard.
        if (r.burst() instanceof Reaction.Explosion) {
            return Reaction.SILENT;
        }
        return switch (r.result()) {
            case null -> GAS_USED_UP;
            case final Reaction.MakeGas g -> GAS_CHANGED;
            case final Reaction.PutFluid f when !f.atPartner() -> FLUID_PLACED;
            default -> BLOCK_CHANGED;
        };
    }

    boolean explodes() {
        return def.burst() instanceof Reaction.Explosion;
    }

    /** The layers used up of a reacting cell. */
    int taken(final int layers) {
        return def.consume() == Reaction.ALL ? layers : Math.min(def.consume(), layers);
    }

    /** The layers of gas made from so many used up. */
    int made(final int taken) {
        if (!(def.result() instanceof final Reaction.MakeGas g)) {
            return 0;
        }
        if (g.ratio() > 0) {
            return (int) Math.floor(taken * g.ratio());
        }
        return g.layers() == 0 ? taken : Math.min(g.layers(), taken);
    }
}
