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
     *  on the ground or are at most {@link #JUMP} above it, and nobody higher (the author, 2026-12-25: "Only on the ground", and
     *  "a pool reaches as high as a jump, so hopping doesn't help"). */
    POOL;

    /** How high above the ground under them a pool still reaches someone, in blocks: a plain jump, which goes 1.2522 up, and a
     *  little over it. */
    public static final double JUMP = 1.3;

    /** Its word in a file, and in the keys of its hits. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
