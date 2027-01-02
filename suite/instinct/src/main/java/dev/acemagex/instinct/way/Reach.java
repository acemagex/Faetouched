package dev.acemagex.instinct.way;

import java.util.List;

/**
 * Everywhere a body can come to from a place, as a search that found nothing leaves it behind ({@link Search#reach}): whoever is like
 * that body, stands on one of these places and wants to go where none of them is, need not look for a way, but only for the nearest
 * of them. It holds for as long as the land does that was read for it. Never changed once made.
 */
public final class Reach {
    /**
     * What decides where a body can come to: with all of this alike, two bodies come to the same places from the same one.
     *
     * @param tall the room that it needs to jump; 0 for one that does not
     * @param afloat how fast it swims, and {@code up} and {@code down} how fast it rises and sinks; 0 for one that never holds its breath
     */
    record Kind(double wide, int low, int step, int wade, int draft, int out, double breath, double afloat, double up, double down, int drop, int jump, int tall, boolean walks, List<Limb> limbs, Area area, int unread) {
        /** Not so with limbs: whether a foot finds hold hangs on the side it came from, and that on the goal. A few places more or fewer, and now and then a way. */
        boolean sure() {
            return limbs.isEmpty();
        }
    }

    final Kind kind;
    /** Why no way led on from it. */
    final Route.Why why;
    /** The land as it was read. */
    final Floors land;
    // the places, as the search had them: their numbers, which of them can be stood on, and where each number is found
    private final int[] at;
    private final byte[] mark;
    private final int[] table;
    final int count;
    /** What of a place's number, past where it lies, is its height. */
    private final int heights;
    private final int kx;
    private final int ky;
    private final int kz;
    /** From a column to the middle of a place, and whether the map cut it off: at the least and the greatest x, y and z. */
    private final double off;
    private final boolean[] cut = new boolean[6];

    /** @param fathomed whether it read all the way down through deep water, or up in it */
    Reach(final Kind kind, final Route.Why why, final Floors land, final int cells, final int[] at, final byte[] mark, final int[] table, final int count, final int heights, final boolean fathomed) {
        this.kind = kind;
        this.why = why;
        this.land = land.copy();
        this.at = at;
        this.mark = mark;
        this.table = table;
        this.count = count;
        this.heights = heights;
        kx = land.x0 * Floors.BLOCK;
        ky = land.y0 * Floors.CUBE;
        kz = land.z0 * Floors.BLOCK;
        off = cells % 2 == 0 ? 0 : 0.5;
        // what is read about a place, by the body and by its feet, to each side, down and up
        int feet = 0;
        int down = Math.max(kind.step, kind.drop) + kind.draft + Floors.BLOCK;
        if (kind.breath > 0) down = Math.max(down, (Here.DIPS + 1) * Floors.BLOCK);
        int up = Math.max(kind.step + kind.low, Math.max(kind.jump, kind.out) + kind.tall);
        for (final Limb l : kind.limbs) {
            feet = Math.max(feet, (int) Math.ceil(Math.hypot(l.ahead(), l.left()) + l.reach()));
            down = Math.max(down, Going.units(l.down()) + Floors.BLOCK);
            up = Math.max(up, Going.units(l.up()));
        }
        if (fathomed) {
            down += Body.DEEP * Floors.BLOCK;
            up += Body.DEEP * Floors.BLOCK + Floors.CUBE;
        }
        final int back = cells / 2 + 1 + feet;
        for (int i = 0; i < count; i++) { // also those where it could not stand: that may be because the land ended
            cut[0] |= x(i) - back < kx;
            cut[1] |= x(i) - cells / 2 + cells + feet >= kx + land.wide * Floors.BLOCK;
            cut[2] |= y(i) - down < ky;
            cut[3] |= y(i) + up >= ky + land.high * Floors.CUBE;
            cut[4] |= z(i) - back < kz;
            cut[5] |= z(i) - cells / 2 + cells + feet >= kz + land.deep * Floors.BLOCK;
        }
    }

    /** Whether that is a place it can stand or float on, and not only one that was looked at, or came by under water. */
    boolean is(final int i) {
        return (mark[i] & (Search.FIRM | Search.DIVED)) == Search.FIRM;
    }

    int x(final int i) {
        return (at[i] & Search.ALONG) + kx;
    }

    int y(final int i) {
        return (at[i] >>> 2 * Search.BITS & heights) + ky;
    }

    int z(final int i) {
        return (at[i] >> Search.BITS & Search.ALONG) + kz;
    }

    /** Whether a place is one of them. */
    boolean holds(final int px, final int py, final int pz) {
        if (px < kx || pz < kz || py < ky || px - kx > Search.ALONG || pz - kz > Search.ALONG) return false;
        final int i = Search.find(table, at, px - kx | pz - kz << Search.BITS | py - ky << 2 * Search.BITS);
        return i >= 0 && is(i);
    }

    /** Whether a body that stands there, anywhere on a column, is most likely on one of them: at any of the four about it, a stride up or down. */
    private boolean about(final double x, final double y, final double z) {
        final int px = (int) Math.floor(x - off);
        final int pz = (int) Math.floor(z - off);
        final int py = (int) Math.round(y * Floors.BLOCK);
        for (int i = 0; i < 4; i++) for (int h = py - kind.step; h <= py + kind.step; h++) if (holds(px + (i & 1), h, pz + (i >> 1))) return true;
        return false;
    }

    /** Whether a search from there over a map would find nothing else: it begins on this land, and its map goes on nowhere where the one before was cut off. */
    boolean serves(final double x, final double y, final double z, final Floors map) {
        return !(cut[0] && map.x0 < land.x0) && !(cut[1] && map.x0 + map.wide > land.x0 + land.wide)
                && !(cut[2] && map.y0 < land.y0) && !(cut[3] && map.y0 + map.high > land.y0 + land.high)
                && !(cut[4] && map.z0 < land.z0) && !(cut[5] && map.z0 + map.deep > land.z0 + land.deep)
                && map.fits(land) && about(x, y, z);
    }

    /** Whether the land is still what it was. */
    boolean lasts(final Reaches.Now now) {
        return land.all((x, y, z, cube) -> now.at(x, y, z) == cube);
    }

    /** Whether the other is the same land, and this knows no less of it: each holds the place where the other began. */
    boolean over(final Reach other) {
        return kind.equals(other.kind) && land.holds(other.land) && holds(other.x(0), other.y(0), other.z(0)) && other.holds(x(0), y(0), z(0));
    }

    /** Bytes that it holds, about. */
    long size() {
        return 200 + at.length * 5L + table.length * 4L + land.wide * land.high * land.deep * 4L;
    }
}
