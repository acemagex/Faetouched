package dev.acemagex.heddle.api;

/**
 * The answer to {@link PlayerActions#charge}. The cases are frozen: a new one comes only with a new major version.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public sealed interface Charge {

    /** Taken (or, for a simulation, it would be taken). {@code amount}: what was asked, before enchantments lowered it. */
    record Taken(int amount) implements Charge { }

    /**
     * Not taken, because it would break the tool: {@code amount + wear} is not below {@code remaining}. {@code wear}: the
     * points counted for the game's own wear of the coming break.
     */
    record WouldBreak(int amount, int wear, int remaining) implements Charge { }

    /** The stack takes no damage (unbreakable, not damageable, or a creative player): a cost of zero. */
    record Free() implements Charge { }
}
