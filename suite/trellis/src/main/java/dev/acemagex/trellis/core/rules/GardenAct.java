package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import java.util.UUID;

/** An act a holder makes on the board: a tile click in a mode, the brush on a pair, a planting, a purchase, a fist hit. */
public sealed interface GardenAct {

    /** A right-click on a tile in a mode: mattock, watering can, scythe, or the fist's harvest. */
    record Use(Mode mode, Tile tile) implements GardenAct {
    }

    record Brush(Tile a, Tile b) implements GardenAct {
    }

    record Trowel(Tile from, Tile to) implements GardenAct {
    }

    /** Plants a seed from the hand: {@code bred} picks a seed bred in this session over a brought or summoned one. */
    record Plant(Tile tile, String species, boolean bred) implements GardenAct {
    }

    /** A purchase with the garden's mana; {@code mode} for a raise or a spare (else ignored). */
    record Buy(Purchase what, Mode mode) implements GardenAct {
    }

    /** The fist's attack on a pest, after the world side's damage filter let it through. */
    record HitPest(UUID pest) implements GardenAct {
    }

    /** What a pest's entity reports: the world side's alone, no player's act ({@link GardenSession#pestReport} takes it). */
    record PestReport(UUID pest, PestState.Report report) implements GardenAct {
    }

    /** Applied, or refused with a reason key (nothing spent). */
    record Outcome(boolean applied, String reason) {

        public static final Outcome OK = new Outcome(true, null);

        public static Outcome no(final String key) {
            return new Outcome(false, key);
        }
    }
}
