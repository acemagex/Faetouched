package dev.acemagex.trellis.core.rules;

/** What a plant leaves when it is taken up after its garden: seeds of its species, and whether its species' {@code produce} too. */
public record Leaves(int seeds, boolean produce) {

    private static final Leaves YOUNG = new Leaves(1, false);
    private static final Leaves GROWN = new Leaves(2, true);

    public static Leaves of(final int stage) {
        return stage < 3 ? YOUNG : GROWN;
    }
}
