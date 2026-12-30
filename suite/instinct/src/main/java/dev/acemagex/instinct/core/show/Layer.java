package dev.acemagex.instinct.core.show;

import java.util.Locale;

/** What one who looks on may switch on and off (docs/debug-view.md). A new one goes last: its place is its bit. */
public enum Layer {
    MIND, CHOICES, SENSES, PACK, ROUTE, SEARCH, GROUND;

    public static final int ALL = (1 << values().length) - 1;
    /** What somebody sees who has never chosen. */
    public static final int FIRST = MIND.bit() | CHOICES.bit() | ROUTE.bit();

    public int bit() {
        return 1 << ordinal();
    }

    public boolean in(final int layers) {
        return (layers & bit()) != 0;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }
}
