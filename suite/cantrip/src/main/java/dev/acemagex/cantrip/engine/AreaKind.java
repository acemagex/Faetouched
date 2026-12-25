package dev.acemagex.cantrip.engine;

import java.util.Locale;

/**
 * What an area that stays is. The two are laid by pieces of their own and differ in where they lie (the author, 2026-12-24):
 * "A zone can be any area, touching the ground or not. A pool always lays on the ground."
 */
public enum AreaKind {
    /** Lies where it was laid, in the air or not, and reaches everyone near. */
    ZONE,
    /** Lies on the ground at or under where it was laid; where there is none near, there is no pool. It reaches those who stand
     *  on the ground, and nobody in the air over it (the author, 2026-12-25: "Only on the ground"). */
    POOL;

    /** Its word in a file, and in the keys of its hits. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
