package dev.acemagex.effluvia.api;

import java.util.Objects;

/**
 * What a cell is to gas.
 *
 * @param gas    the id of the gas in it, null for any kind but {@link Kind#GAS}
 * @param layers the layers of that gas, 1 to {@link #FULL}; 0 without gas
 */
public record GasCell(Kind kind, String gas, int layers) {

    public enum Kind {
        /** Air. */
        OPEN,
        /** A gas Effluvia runs. */
        GAS,
        /** It holds no gas, but gas passes straight through it: a block of the tag {@code effluvia:permeable}. */
        THROUGH,
        /** Gas neither enters nor passes. A chunk that does not tick is blocked too, whatever is there. */
        BLOCKED
    }

    /** The layers of a full cell. */
    public static final int FULL = 8;

    public static final GasCell OPEN = new GasCell(Kind.OPEN, null, 0);
    public static final GasCell THROUGH = new GasCell(Kind.THROUGH, null, 0);
    public static final GasCell BLOCKED = new GasCell(Kind.BLOCKED, null, 0);

    public GasCell {
        Objects.requireNonNull(kind, "kind");
        if (kind == Kind.GAS ? gas == null || layers < 1 || layers > FULL : gas != null || layers != 0) {
            throw new IllegalArgumentException("no such cell: " + kind + ", gas " + gas + ", layers " + layers);
        }
    }

    public static GasCell of(final String gas, final int layers) {
        return new GasCell(Kind.GAS, gas, layers);
    }

    /** The layers of a gas that would still go in here. */
    public int roomFor(final String id) {
        return kind == Kind.OPEN ? FULL : id.equals(gas) ? FULL - layers : 0;
    }
}
