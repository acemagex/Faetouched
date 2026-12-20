package dev.acemagex.heddle.api;

/**
 * What kind of thing the portions in a merge sit on, as the asker says: a fluid stack carrying a gas is marked
 * {@link #GAS} by the asker so a merger can tell it from a liquid. Since 0.6.0.
 */
public enum MergeKind {
    ITEM,
    FLUID,
    GAS,
    OTHER
}
