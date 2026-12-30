package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Looks for a way through the free space of a map, for the whole box of one that flies: straight if it can go so, else from place to
 * place, a little at a time. A place is the middle of whole blocks, at a whole height. Where no way leads there it ends at the nearest
 * place that it found. It goes into nothing, water and what harms neither, and never out of its area; land that is missing is a wall.
 */
public final class AirSearch {
    /** The longest line it looks along at once, in blocks. A placeholder, as all numbers here are. */
    private static final double LINE = 64;
    /** Blocks that it looks down for the ground under a place that it is to settle over, and up for room there. */
    static final int DEEP = 32;
    private static final int LIFTS = 16;
    /** Blocks up and aside that one looks for a way out of water, or of what harms it. */
    private static final int OUT = 16;
    private static final int ASIDE = 2;
    /** From a place no farther than this it goes straight on to its goal. */
    private static final double LAST = 1.8;
    /** Blocks to every side that stay free about each corner of its way but the first line: nothing moves by less than a hair, and a body that cuts a corner by one would hang on it. */
    private static final double SPARE = 0.02;
    /** After so many places it tries whether it can go up, across and down again; and how far up. */
    private static final int TRIES = 100;
    private static final int HIGHEST = 32;
    /** What a block of its way costs beside its time, as a share of the time it takes at its pace: so of two ways as quick it takes the shorter. */
    private static final double SHORTER = 0.1;

    /**
     * What is asked for.
     *
     * @param near    blocks from the goal that count as there
     * @param over    blocks over ground or water at which the goal is to lie, as far as there is room; it is only raised
     * @param settles whether it is lowered to that too: for a goal that is only a spot on the map
     * @param pace    blocks a tick over the ground; {@code up} and {@code down}: upward and downward
     * @param weight  how many times what is left to go counts: 1 for the best way, more for one found sooner
     * @param most    places it looks at before it is content with the nearest
     * @param area    the area it keeps to, or null
     */
    public record Ask(double x0, double y0, double z0, double x1, double y1, double z1, double near, double over, boolean settles, double pace, double up, double down, double weight, int most, Area area) {
    }

    private enum Stage { GOAL, START, STRAIGHT, SEARCH, OVER, PULL, DONE }

    /** What a place is: no room, room for the box alone, or all its blocks empty. */
    private static final byte FULL = 1;
    private static final byte FITS = 2;
    private static final byte EMPTY = 3;

    private final Ask ask;
    /** For the box itself, for the box with room to spare, and whichever was asked last. */
    private final Air box;
    private final Air roomy;
    private Air air;
    private final Floors map;
    /** Whole blocks that the box takes, each way and up. */
    private final int wide;
    private final int high;
    private final Surface.Hint hint = new Surface.Hint();
    private Stage stage = Stage.GOAL;

    private double goalX;
    private double goalY;
    private double goalZ;
    private boolean goalFree;
    /** The goal lies outside its area: it goes as near as it may. */
    private boolean outside;
    /** Where the way begins: where the body is, or where it is out of what it is in. */
    private double startX;
    private double startY;
    private double startZ;
    private boolean out;
    private boolean held;
    /** What a way was cut off by, somewhere. */
    private boolean gone;
    private boolean edge;
    private boolean barred;
    private Route.Why why = Route.Why.LOOKING;

    // the places: a table of their numbers, and what is known of each
    private int[] table = new int[1024];
    private int[] key = new int[512];
    private byte[] is = new byte[512];
    private byte[] in = new byte[512];
    private float[] price = new float[512];
    private int[] from = new int[512];
    private boolean[] over = new boolean[512];
    private int places;
    /** The next ones to look at, the most promising first: what each will cost in the upper half, its number in the lower. */
    private long[] line = new long[256];
    private int waiting;
    /** The place it looks about from now, and how far it is with that; -1 for none. */
    private int now = -1;
    private int step;
    private int looked;
    /** How far over both ends it tries to cross next. */
    private int lift = 1;
    private int nearest = -1;
    private double least = Double.MAX_VALUE;

    /** The way as found, from place to place; and as it is pulled straight. */
    private final List<double[]> found = new ArrayList<>();
    private final List<double[]> points = new ArrayList<>();
    private int anchor;
    private int far;

    /** @param wide the width of the body's box, @param high its height, in blocks */
    public AirSearch(final Floors map, final double wide, final double high, final Ask ask) {
        this.map = map;
        this.ask = ask;
        this.box = new Air(map, wide, high);
        this.roomy = new Air(map, wide, high, SPARE);
        this.air = box;
        this.wide = Math.max(1, (int) Math.ceil(wide + 2 * SPARE - 1e-3));
        this.high = Math.max(1, (int) Math.ceil(high + 2 * SPARE - 1e-3));
        Arrays.fill(table, -1);
    }

    /** Goes on looking, at so many more places at the most, or along so many lines once it has a way: so whoever asks can look at the clock between. */
    public Search.Now work(final int most) {
        final int until = looked + most;
        int lines = 0;
        while (stage != Stage.DONE) {
            if ((stage == Stage.OVER || stage == Stage.PULL) && lines++ >= most) return Search.Now.LOOKS;
            if (stage == Stage.SEARCH && now < 0 && looked >= until) return Search.Now.LOOKS;
            final boolean goesOn = switch (stage) {
                case GOAL -> goal();
                case START -> start();
                case STRAIGHT -> straight();
                case SEARCH -> looks();
                case OVER -> over();
                default -> pulls();
            };
            if (!goesOn) return Search.Now.WANTS;
        }
        return Search.Now.DONE;
    }

    /** The cube that is missing: x, y and z, in cubes. */
    public int[] wants() {
        return air.wants();
    }

    public int looked() {
        return looked;
    }

    /** What it found; null before it is done. */
    public AirRoute route() {
        return stage == Stage.DONE ? new AirRoute(points, out, why, looked, goalX, goalY, goalZ) : null;
    }

    // ---- where it goes, and from where; each says false where a cube is missing, and is asked again ----

    private boolean goal() {
        double x = ask.x1;
        double y = ask.y1;
        double z = ask.z1;
        final Area area = ask.area;
        if (area != null && !area.near(x, y, z)) { // the nearest point of its sphere, a block inside
            final double off = Math.sqrt((x - area.x()) * (x - area.x()) + (y - area.y()) * (y - area.y()) + (z - area.z()) * (z - area.z()));
            final double share = Math.max(0, area.radius() - 1) / off;
            x = area.x() + (x - area.x()) * share;
            y = area.y() + (y - area.y()) * share;
            z = area.z() + (z - area.z()) * share;
        }
        Air.Is room = air.room(x, y, z);
        double lift = 0;
        while (room == Air.Is.FULL && lift < (ask.settles ? LIFTS : ask.over)) {
            lift += 0.5;
            room = air.room(x, y + lift, z);
        }
        if (room == Air.Is.WANTS) return false;
        if (room == Air.Is.FREE) {
            y += lift;
            final Air.Is about = air.looks(x, y, z, ask.settles ? DEEP : ask.over, ask.over);
            if (about == Air.Is.WANTS) return false;
            final double down = y - (ask.settles ? DEEP : ask.over);
            if (about == Air.Is.FREE && air.under() > down) {
                final double to = Math.min(ask.settles ? air.under() + ask.over : Math.max(y, air.under() + ask.over), air.over());
                if (area == null || holds(x, to, z) || !holds(x, y, z)) y = to;
            }
        }
        goalFree = room == Air.Is.FREE;
        outside = area != null && (!area.near(ask.x1, ask.y1, ask.z1) || !holds(x, y, z));
        goalX = x;
        goalY = y;
        goalZ = z;
        stage = Stage.START;
        return true;
    }

    private boolean start() {
        double x = ask.x0;
        double y = ask.y0;
        double z = ask.z0;
        final Air.Is room = air.room(x, y, z);
        if (room == Air.Is.WANTS) return false;
        if (room == Air.Is.END || room == Air.Is.NOT_LOADED) return ends(Route.Why.NOT_LOADED);
        if (room == Air.Is.FULL) {
            double[] to = null;
            for (int side = 0; side < 10 && to == null; side++) { // straight up first, then to each side and up
                for (int a = side == 0 ? 0 : 1; a <= (side == 0 ? 0 : ASIDE) && to == null; a++) {
                    final double sx = x + ((side - 1) % 3 - 1) * a;
                    final double sz = z + ((side - 1) / 3 - 1) * a;
                    for (double up = side == 0 ? 0.5 : 0; up <= (side == 0 ? OUT : 1); up += 0.5) {
                        final Air.Is free = air.line(x, y, z, sx, y + up, sz, true);
                        if (free == Air.Is.WANTS) return false;
                        if (free != Air.Is.FREE) break;
                        final Air.Is there = air.room(sx, y + up, sz);
                        if (there == Air.Is.WANTS) return false;
                        if (there != Air.Is.FREE) continue;
                        to = new double[] {sx, y + up, sz};
                        break;
                    }
                }
            }
            if (to == null) return ends(Route.Why.ADRIFT);
            out = true;
            x = to[0];
            y = to[1];
            z = to[2];
        }
        startX = x;
        startY = y;
        startZ = z;
        held = holds(x, y, z);
        stage = Stage.STRAIGHT;
        return true;
    }

    private boolean straight() {
        final double off = off(startX, startY, startZ);
        if (goalFree && off <= LINE) {
            final Air.Is free = goes(box, startX, startY, startZ, goalX, goalY, goalZ);
            if (free == Air.Is.WANTS) return false;
            if (free == Air.Is.FREE) {
                points.clear();
                if (out) points.add(new double[] {startX, startY, startZ});
                if (off > ask.near) points.add(shortOf(startX, startY, startZ, off));
                return ends(outside ? Route.Why.KEPT_IN : Route.Why.NONE);
            }
        }
        if (!goalFree && off <= Math.max(ask.near, 1)) {
            points.clear();
            if (out) points.add(new double[] {startX, startY, startZ});
            return ends(outside ? Route.Why.KEPT_IN : Route.Why.NONE);
        }
        // the places about it that it can go straight to
        final int bx = (int) Math.floor(startX - wide / 2.0);
        final int by = (int) Math.floor(startY);
        final int bz = (int) Math.floor(startZ - wide / 2.0);
        air = box;
        for (int y = by - 1; y <= by + 2; y++) {
            for (int z = bz - 1; z <= bz + 2; z++) {
                for (int x = bx - 1; x <= bx + 2; x++) {
                    final int p = place(x, y, z);
                    if (p == WANTS) return false;
                    if (p < 0 || is[p] < FITS || !lets(startX, startY, startZ, held, p)) continue;
                    air = box;
                    final Air.Is free = box.line(startX, startY, startZ, x(p), y(p), z(p), false);
                    if (free == Air.Is.WANTS) return false;
                    if (free == Air.Is.FREE) offers(-1, p, ticks(x(p) - startX, y(p) - startY, z(p) - startZ));
                }
            }
        }
        stage = Stage.SEARCH;
        return true;
    }

    // ---- from place to place ----

    private static final int NONE = -1;
    private static final int WANTS = -2;

    private boolean looks() {
        if (now < 0) {
            do {
                if (waiting == 0) return stops(gone ? Route.Why.NOT_LOADED : edge ? Route.Why.TOO_FAR : barred || outside ? Route.Why.KEPT_IN : Route.Why.WALLED_IN);
                now = (int) takes();
            } while (over[now]);
            if (looked >= ask.most) return stops(gone ? Route.Why.NOT_LOADED : Route.Why.TOO_FAR);
            step = -1;
        }
        if (step < 0) {
            final double off = off(x(now), y(now), z(now));
            if (off < least) {
                least = off;
                nearest = now;
            }
            if (off <= Math.max(ask.near, goalFree ? LAST : 1)) {
                final Air.Is free = goalFree ? goes(box, x(now), y(now), z(now), goalX, goalY, goalZ) : Air.Is.FREE;
                if (free == Air.Is.WANTS) return false;
                if (free == Air.Is.FREE) {
                    nearest = now;
                    return found(outside ? Route.Why.KEPT_IN : Route.Why.NONE, goalFree && off > ask.near ? shortOf(x(now), y(now), z(now), off) : null);
                }
            }
            over[now] = true;
            looked++;
            step = 0;
        }
        final int x = blockX(now);
        final int y = blockY(now);
        final int z = blockZ(now);
        for (; step < 27; step++) {
            final int dx = step % 3 - 1;
            final int dy = step / 9 - 1;
            final int dz = step / 3 % 3 - 1;
            if (step == 13) continue;
            final int to = place(x + dx, y + dy, z + dz);
            if (to == WANTS) return false;
            if (to < 0 || is[to] < FITS || over[to]) continue;
            final double costs = price[now] + ticks(dx, dy, dz);
            if (costs >= price[to] || !lets(x(now), y(now), z(now), in[now] == 1, to)) continue;
            final int free = clear(x, y, z, dx, dy, dz, to);
            if (free == WANTS) return false;
            if (free == NONE) continue;
            offers(now, to, costs);
        }
        now = -1;
        if (looked == TRIES && goalFree) stage = Stage.OVER;
        return true;
    }

    /**
     * Up, across and down again: what is as wide as a hill or a house keeps a search busy for thousands of places, since to every side
     * there is as much air. What it finds is pulled straight as any other way.
     */
    private boolean over() {
        final double top = Math.max(startY, goalY) + lift;
        Air.Is free = lift > HIGHEST ? Air.Is.FULL : goes(box, startX, startY, startZ, startX, top, startZ);
        if (free == Air.Is.FREE) free = goes(roomy, goalX, top, goalZ, goalX, goalY + SPARE, goalZ);
        if (free == Air.Is.WANTS) return false;
        if (free != Air.Is.FREE) {
            stage = Stage.SEARCH;
            return true;
        }
        free = goes(roomy, startX, top, startZ, goalX, top, goalZ);
        if (free == Air.Is.WANTS) return false;
        if (free != Air.Is.FREE) {
            lift++;
            return true;
        }
        found.clear();
        found.add(new double[] {startX, startY, startZ});
        bits(startX, top, startZ);
        bits(goalX, top, goalZ);
        final double down = top - goalY;
        bits(goalX, down > ask.near ? goalY + ask.near * 0.9 : top, goalZ);
        return pulled(outside ? Route.Why.KEPT_IN : Route.Why.NONE);
    }

    /** From the last point of what it found on to another, a block at a time: so there are corners enough to pull it straight between. */
    private void bits(final double x, final double y, final double z) {
        final double[] a = found.get(found.size() - 1);
        final int n = (int) Math.ceil(Math.max(Math.abs(y - a[1]), Math.hypot(x - a[0], z - a[2])));
        for (int i = 1; i <= n; i++) found.add(new double[] {a[0] + (x - a[0]) * i / n, a[1] + (y - a[1]) * i / n, a[2] + (z - a[2]) * i / n});
    }

    /** Whether the box can go from the place it is at to one beside it: at once where all the blocks about are empty, else by the line. */
    private int clear(final int x, final int y, final int z, final int dx, final int dy, final int dz, final int to) {
        boolean empty = is[now] == EMPTY && is[to] == EMPTY;
        for (int part = 1; part < 7 && empty; part++) {
            final int px = (part & 1) * dx;
            final int py = (part >> 1 & 1) * dy;
            final int pz = (part >> 2) * dz;
            if (px == 0 && py == 0 && pz == 0 || px == dx && py == dy && pz == dz) continue;
            final int p = place(x + px, y + py, z + pz);
            if (p == WANTS) return WANTS;
            empty = p >= 0 && is[p] == EMPTY;
        }
        if (empty) return 0;
        air = roomy;
        final Air.Is free = roomy.line(x(now), y(now), z(now), x(to), y(to), z(to), false);
        return free == Air.Is.WANTS ? WANTS : free == Air.Is.FREE ? 0 : NONE;
    }

    private void offers(final int by, final int to, final double costs) {
        if (costs >= price[to]) return;
        price[to] = (float) costs;
        from[to] = by;
        puts((long) Float.floatToIntBits((float) (costs + ask.weight * ticks(goalX - x(to), goalY - y(to), goalZ - z(to)))) << 32 | to);
    }

    /** Ticks that it takes: up and down it has a pace of its own, and it goes no faster than the slower of the two lets it. */
    private double ticks(final double dx, final double dy, final double dz) {
        final double flat = Math.hypot(dx, dz);
        return Math.max(flat / ask.pace, Math.abs(dy) / (dy > 0 ? ask.up : ask.down)) + SHORTER * Math.sqrt(flat * flat + dy * dy) / ask.pace;
    }

    /** The number of the place whose blocks begin there; NONE beyond the map, WANTS where a cube is missing. */
    private int place(final int x, final int y, final int z) {
        final int rx = x - (map.x0 << 4);
        final int ry = y - (map.y0 << 4);
        final int rz = z - (map.z0 << 4);
        if (rx < 0 || ry < 0 || rz < 0 || rx >= map.wide << 4 || ry >= map.high << 4 || rz >= map.deep << 4) {
            edge = true;
            return NONE;
        }
        final int k = ry << 18 | rz << 9 | rx;
        int at = slot(k);
        while (table[at] >= 0) {
            if (key[table[at]] == k) return table[at];
            at = at + 1 & table.length - 1;
        }
        air = roomy;
        Air.Is free = roomy.empty(x, y, z, wide, high);
        byte what = EMPTY;
        if (free == Air.Is.FULL) {
            free = roomy.room(x + wide / 2.0, y + SPARE, z + wide / 2.0);
            what = FITS;
        }
        if (free == Air.Is.WANTS) return WANTS;
        gone |= free == Air.Is.NOT_LOADED;
        edge |= free == Air.Is.END;
        if (places == key.length) grows();
        key[places] = k;
        is[places] = free == Air.Is.FREE ? what : FULL;
        price[places] = Float.MAX_VALUE;
        table[at] = places++;
        if (places * 2 > table.length) spreads();
        return places - 1;
    }

    private int slot(final int k) {
        final int h = k * 0x9E3779B9;
        return (h ^ h >>> 15) & table.length - 1;
    }

    private void grows() {
        final int n = places * 2;
        key = Arrays.copyOf(key, n);
        is = Arrays.copyOf(is, n);
        in = Arrays.copyOf(in, n);
        price = Arrays.copyOf(price, n);
        from = Arrays.copyOf(from, n);
        over = Arrays.copyOf(over, n);
    }

    private void spreads() {
        table = new int[table.length * 2];
        Arrays.fill(table, -1);
        for (int p = 0; p < places; p++) {
            int at = slot(key[p]);
            while (table[at] >= 0) at = at + 1 & table.length - 1;
            table[at] = p;
        }
    }

    private int blockX(final int p) {
        return (key[p] & 511) + (map.x0 << 4);
    }

    private int blockY(final int p) {
        return (key[p] >> 18) + (map.y0 << 4);
    }

    private int blockZ(final int p) {
        return (key[p] >> 9 & 511) + (map.z0 << 4);
    }

    private double x(final int p) {
        return blockX(p) + wide / 2.0;
    }

    private double y(final int p) {
        return blockY(p) + SPARE;
    }

    private double z(final int p) {
        return blockZ(p) + wide / 2.0;
    }

    private void puts(final long what) {
        if (waiting == line.length) line = Arrays.copyOf(line, waiting * 2);
        int i = waiting++;
        for (; i > 0 && line[i - 1 >> 1] > what; i = i - 1 >> 1) line[i] = line[i - 1 >> 1];
        line[i] = what;
    }

    private long takes() {
        final long first = line[0];
        final long last = line[--waiting];
        int i = 0;
        for (int next = 1; next < waiting; next = i * 2 + 1) {
            if (next + 1 < waiting && line[next + 1] < line[next]) next++;
            if (line[next] >= last) break;
            line[i] = line[next];
            i = next;
        }
        line[i] = last;
        return first;
    }

    // ---- its area ----

    private boolean holds(final double x, final double y, final double z) {
        return ask.area == null || ask.area.holds(x, y, z, hint);
    }

    /** Whether it may go to a place: inside its area, or outside it only from outside, and toward home. */
    private boolean lets(final double fx, final double fy, final double fz, final boolean inside, final int to) {
        if (ask.area == null) return true;
        if (in[to] == 0) in[to] = (byte) (holds(x(to), y(to), z(to)) ? 1 : 2);
        if (in[to] == 1 || !inside && home(x(to), y(to), z(to)) < home(fx, fy, fz)) return true;
        barred = true;
        return false;
    }

    private double home(final double x, final double y, final double z) {
        final Area a = ask.area;
        return (x - a.x()) * (x - a.x()) + (y - a.y()) * (y - a.y()) + (z - a.z()) * (z - a.z());
    }

    /** Whether the box can go a line, and stays in its area on it, or comes into it and stays. */
    private Air.Is goes(final Air by, final double x0, final double y0, final double z0, final double x1, final double y1, final double z1) {
        air = by;
        final Air.Is free = by.line(x0, y0, z0, x1, y1, z1, false);
        return free == Air.Is.FREE && !stays(ask.area, x0, y0, z0, x1, y1, z1, hint) ? Air.Is.FULL : free;
    }

    private static boolean stays(final Area area, final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final Surface.Hint hint) {
        if (area == null) return true;
        final int n = Math.max(1, (int) Math.ceil(Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0))));
        boolean inside = false;
        for (int i = 0; i <= n; i++) {
            final double t = (double) i / n;
            final boolean is = area.holds(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, hint);
            if (inside && !is) return false;
            inside = is;
        }
        return inside;
    }

    // ---- its end ----

    private double off(final double x, final double y, final double z) {
        return Math.sqrt((goalX - x) * (goalX - x) + (goalY - y) * (goalY - y) + (goalZ - z) * (goalZ - z));
    }

    /** The point on a line to the goal that is just near enough to it. */
    private double[] shortOf(final double x, final double y, final double z, final double off) {
        final double t = 1 - ask.near * 0.9 / off;
        return new double[] {x + (goalX - x) * t, y + (goalY - y) * t, z + (goalZ - z) * t};
    }

    /** No way leads there: it goes to the nearest place, if that is a block nearer than where it is. */
    private boolean stops(final Route.Why reason) {
        if (nearest < 0 || least > off(startX, startY, startZ) - 1) {
            if (out) points.add(new double[] {startX, startY, startZ});
            return ends(reason);
        }
        return found(reason, null);
    }

    private boolean found(final Route.Why reason, final double[] last) {
        found.clear();
        if (last != null) found.add(last);
        for (int p = nearest; p >= 0; p = from[p]) found.add(new double[] {x(p), y(p), z(p)});
        found.add(new double[] {startX, startY, startZ});
        Collections.reverse(found);
        return pulled(reason);
    }

    private boolean pulled(final Route.Why reason) {
        why = reason;
        if (out) points.add(found.get(0));
        anchor = 0;
        far = 1;
        stage = Stage.PULL;
        return true;
    }

    /** From each corner straight on to the farthest place that the box can go to so: one line further. */
    private boolean pulls() {
        if (anchor >= found.size() - 1) return ends(why);
        if (far + 1 < found.size()) {
            final double[] a = found.get(anchor);
            final double[] b = found.get(far + 1);
            if (Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]) + Math.abs(b[2] - a[2]) <= LINE) {
                final Air.Is free = goes(anchor == 0 || far + 2 == found.size() ? box : roomy, a[0], a[1], a[2], b[0], b[1], b[2]);
                if (free == Air.Is.WANTS) return false;
                if (free == Air.Is.FREE) {
                    far++;
                    return true;
                }
            }
        }
        points.add(found.get(far));
        anchor = far++;
        return true;
    }

    private boolean ends(final Route.Why reason) {
        why = reason;
        stage = Stage.DONE;
        // all that is as large as the land it saw
        table = null;
        key = null;
        is = null;
        in = null;
        price = null;
        from = null;
        over = null;
        line = null;
        return true;
    }
}
