package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The long trial of way-finding: some hundred lands of each kind, and a piece of the pack's own land, each searched and then gone
 * by the test bodies. It says what was found, what it cost, and what went wrong on the way. The tests hold the rules; this holds
 * the figures ({@code node tools/instinct.js way}).
 */
public final class WayTrial {
    /** Places looked at in one call, as a tick would. */
    private static final int SLICE = 100;
    /** How often a body may ask for another route before it is given up. */
    private static final int AGAIN = 5;
    /** Blocks high that the made-up lands are mapped. */
    private static final int HIGH = 112;

    private WayTrial() {
    }

    /** What came of one kind of land for one body. */
    static final class Sum {
        int lands;
        int found;
        int there;
        int again;
        int legs;
        int crossings;
        int bumps;
        int wrong;
        double ticks;
        double turned;
        long places;
        int most;
        final List<Double> times = new ArrayList<>();
        final List<Double> slices = new ArrayList<>();
        long held;
        long map;
        /** What went wrong, and other things worth a line. */
        final List<String> faults = new ArrayList<>();
        final List<String> notes = new ArrayList<>();

        static final String HEAD = String.format("%-26s %11s %11s %6s %6s %7s %7s %8s %8s %7s %7s %8s %6s %6s %6s %6s %6s", "", "way found", "came there", "again", "legs", "s", "moves", "bumps", "turned", "places", "most", "ms", "ms95", "slice", "worst", "KB", "map KB");

        /** Whether too few ways were found: on the made-up hills whoever climbs and leaps finds nearly all. */
        boolean few() {
            return found < 0.9 * lands;
        }

        String line(final String name) {
            final double n = Math.max(1, found);
            return String.format(Locale.ROOT, "%-26s %5d / %-3d %5d / %-3d %6d %6.1f %7.1f %7.2f %8.2f %8.0f %7d %7d %8.2f %6.1f %6.2f %6.2f %6d %6d", name, found, lands, there, found, again, legs / n, ticks / n / 20, crossings / n, bumps / n, turned / n, places / Math.max(1, lands), most, mean(times), at(times, 0.95), at(slices, 0.99), at(slices, 1), held / 1024, map / 1024);
        }

        private static double mean(final List<Double> of) {
            return of.stream().mapToDouble(d -> d).average().orElse(0);
        }

        private static double at(final List<Double> of, final double share) {
            final double[] all = of.stream().mapToDouble(d -> d).sorted().toArray();
            return all.length == 0 ? 0 : all[(int) Math.min(all.length - 1, all.length * share)];
        }
    }

    /** One land, one body, from here to there: looked for, then gone. */
    static void one(final Lands.Drawn land, final Floors map, final Body body, final Search.Ask ask, final String name, final Sum sum) {
        sum.lands++;
        Search s = null;
        double least = Double.MAX_VALUE;
        final List<Double> slices = new ArrayList<>();
        for (int k = 0; k < 2; k++) { // twice, for the first often pays for what is not its own
            s = new Search(map, body, ask);
            double all = 0;
            int slice = 0;
            Search.Now now = Search.Now.LOOKS;
            while (now == Search.Now.LOOKS) {
                final long t0 = System.nanoTime();
                now = s.work(SLICE);
                final double ms = (System.nanoTime() - t0) / 1e6;
                all += ms;
                if (k == 0) slices.add(ms);
                else slices.set(slice, Math.min(slices.get(slice), ms)); // it does the same each time, so what is over is the computer's
                slice++;
            }
            if (now == Search.Now.WANTS) throw new IllegalStateException("a cube is missing: " + Arrays.toString(s.wants()));
            least = Math.min(least, all);
        }
        sum.times.add(least);
        sum.slices.addAll(slices);
        sum.places += s.looked();
        sum.most = Math.max(sum.most, s.looked());
        sum.held = Math.max(sum.held, s.size());
        sum.map = Math.max(sum.map, map.size());
        Route route = s.route();
        if (!route.found()) {
            sum.notes.add(name + ": no way, " + route.why());
            return;
        }
        sum.found++;
        sum.legs += route.legs().size();
        final Leg first = route.legs().isEmpty() ? null : route.legs().get(0);
        final Trip trip = new Trip(land, body, ask.x0(), ask.y0(), ask.z0(), first == null ? 0 : Math.toDegrees(Math.atan2(-(first.x1() - first.x0()), first.z1() - first.z0())));
        Search.Ask asked = ask;
        for (int i = 0; ; i++) {
            final Follower.Now now = trip.follow(map, asked, route);
            if (now == Follower.Now.THERE) {
                sum.there++;
                break;
            }
            final String at = String.format(Locale.ROOT, "%s: %s %s at %.2f %.2f %.2f", name, now, trip.why, trip.x, trip.y, trip.z);
            if (now != Follower.Now.ASKS || i == AGAIN) {
                sum.faults.add(at + ", given up");
                break;
            }
            sum.again++;
            asked = new Search.Ask(trip.x, trip.y, trip.z, ask.x1(), ask.y1(), ask.z1(), ask.near(), ask.ways(), ask.pace(), ask.most(), ask.precision());
            final Search next = new Search(map, body, asked);
            next.work(Integer.MAX_VALUE);
            route = next.route();
            (route.found() ? sum.notes : sum.faults).add(at + (route.found() ? ", found another way" : ", then no way, " + route.why()));
            if (!route.found()) break;
        }
        sum.ticks += trip.ticks;
        sum.crossings += trip.crossings;
        sum.bumps += trip.bumps;
        sum.turned += trip.turned;
        if (trip.inside + trip.harmed + trip.dry > 0) {
            sum.wrong++;
            sum.faults.add(name + ": " + trip.inside + " ticks inside something, " + trip.harmed + " where it must not stand and " + trip.dry + " afloat in no water");
        }
    }

    /** The height of open ground over a column corner: the highest of the columns that a body two wide would stand on. */
    static int top(final Lands.Heights h, final int x, final int z) {
        return Math.max(Math.max(h.at(x - 1, z - 1), h.at(x, z - 1)), Math.max(h.at(x - 1, z), h.at(x, z)));
    }

    /** From where to where on a land of heights: as prototypes/way-finding/compare.js has it. */
    public static Search.Ask across(final Lands.Heights h, final int seed) {
        final int az = 12 + seed * 37 % 70;
        final int bz = 12 + seed * 53 % 70;
        return new Search.Ask(10, top(h, 10, az), az, 82, top(h, 82, bz), bz, 0.75, null, null, 20000);
    }

    /** As that body asks for it, or with another precision than its own; not a number for its own. */
    private static Search.Ask as(final Search.Ask a, final Body body, final double precision) {
        final Search.Ask b = a.as(body);
        return Double.isNaN(precision) ? b : new Search.Ask(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1(), b.near(), b.ways(), b.pace(), b.most(), precision);
    }

    /** From where to where on a land of floors: two places far apart that the body fits in, on whichever floors they have. */
    public static Search.Ask between(final Lands.Drawn land, final Floors map, final Body body, final int seed) {
        final double[] a = fits(land, map, body, 8, 8 + seed * 37 % 78, seed);
        final double[] b = fits(land, map, body, 86, 8 + seed * 53 % 78, seed / 3 + 1);
        return a == null || b == null ? null : new Search.Ask(a[0], a[1], a[2], b[0], b[1], b[2], 0.75, null, null, 20000);
    }

    /** The ground nearest to a column where that body has room, on dry land or under at least four blocks of water; null for none near. */
    public static double[] ground(final Lands.Drawn land, final Body body, final int x, final int z, final boolean wet) {
        final double off = Math.ceil(body.wide) % 2 == 0 ? 0 : 0.5;
        for (int i = 0; i < 400; i++) {
            final int px = Math.max(3, Math.min(x + i % 20 - 10, Lands.WIDE - 4));
            final int pz = Math.max(3, Math.min(z + i / 20 - 10, Lands.WIDE - 4));
            int y = HIGH - 2;
            while (y > 0 && land.at(px, y - 1, pz) != Floors.SOLID) y--;
            if (Lands.water(land.at(px, wet ? y + 3 : y, pz)) != wet) continue;
            final Trip t = new Trip(land, body, px + off, y, pz + off, 0);
            if (!t.hits(t.x, y, t.z)) return new double[] {t.x, y, t.z};
        }
        return null;
    }

    /** The nearest place to a column where the body stands free, on the floor of that number. */
    static double[] fits(final Lands.Drawn land, final Floors map, final Body body, final int x, final int z, final int floor) {
        final double off = Math.ceil(body.wide) % 2 == 0 ? 0 : 0.5;
        for (int far = 0; far < 12; far++) {
            for (int dz = -far; dz <= far; dz++) {
                for (int dx = -far; dx <= far; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != far || x + dx < 3 || z + dz < 3 || x + dx > Lands.WIDE - 3 || z + dz > Lands.WIDE - 3) continue;
                    final int[][] floors = map.of(x + dx, z + dz);
                    if (floors.length == 0) continue;
                    final double y = floors[floor % floors.length][0] / 16.0;
                    final Trip t = new Trip(land, body, x + dx + off, y, z + dz + off, 0);
                    if (y > 1 && !t.hits(t.x, y, t.z) && t.stands()) return new double[] {t.x, y, t.z};
                }
            }
        }
        return null;
    }

    /** Runs it all: so many lands of each kind for each body, and the real land if its folder is given. 0 if everyone with a way came there unhurt. */
    public static int run(final int lands, final Path real, final double precision, final PrintStream out) throws IOException {
        int wrong = 0;
        int lost = 0;
        int few = 0;
        final Body[] bodies = {Bodies.trial(), Bodies.leshy(), Bodies.humanoid(), Bodies.swimmer(), Bodies.hound()};
        for (int round = 0; round < 2; round++) for (final Body b : bodies) for (final IntFunction<Lands.Heights> k : Lands.trial().values()) { // so that the machine knows the code before it is timed
            final Lands.Heights h = k.apply(1000 + round);
            one(Lands.drawn(h), Lands.floors(h, HIGH), b, across(h, 7), "", new Sum());
        }
        for (final Body body : bodies) {
            out.println(body.name + "\n" + Sum.HEAD);
            final List<String> notes = new ArrayList<>();
            final List<String> faults = new ArrayList<>();
            for (final Map.Entry<String, IntFunction<Lands.Heights>> kind : Lands.trial().entrySet()) {
                final Sum sum = new Sum();
                for (int seed = 1; seed <= lands; seed++) {
                    final Lands.Heights h = kind.getValue().apply(seed);
                    one(Lands.drawn(h), Lands.floors(h, HIGH), body, as(across(h, seed), body, precision), kind.getKey() + " " + seed, sum);
                }
                out.println(sum.line(kind.getKey()));
                if (body == bodies[0] && sum.few()) few++;
                notes.addAll(sum.notes);
                faults.addAll(sum.faults);
                wrong += sum.wrong;
                lost += sum.found - sum.there;
            }
            final Map<String, IntFunction<Lands.Drawn>> more = Lands.deep();
            more.put("fences, posts and slabs", Lands::fences);
            for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : more.entrySet()) {
                final Sum sum = new Sum();
                for (int seed = 1; seed <= lands; seed++) {
                    final Lands.Drawn land = kind.getValue().apply(seed);
                    final Floors map = Lands.floors(land, Lands.WIDE, HIGH, Lands.WIDE);
                    final Search.Ask ask = between(land, map, body, seed);
                    if (ask != null) one(land, map, body, as(ask, body, precision), kind.getKey() + " " + seed, sum);
                }
                out.println(sum.line(kind.getKey()));
                notes.addAll(sum.notes);
                faults.addAll(sum.faults);
                wrong += sum.wrong;
                lost += sum.found - sum.there;
            }
            for (final boolean down : body.swim == null ? new boolean[] {false} : new boolean[] {false, true}) {
                final Sum sum = new Sum();
                for (int seed = 1; seed <= lands; seed++) {
                    final Lands.Drawn land = Lands.lakes(seed);
                    final double[] a = ground(land, body, 10 + seed * 7 % 20, 12 + seed * 37 % 70, false);
                    final double[] b = ground(land, body, 82 - seed * 5 % 20, 12 + seed * 53 % 70, down);
                    if (a != null && b != null) one(land, Lands.floors(land, Lands.WIDE, HIGH, Lands.WIDE), body, as(new Search.Ask(a[0], a[1], a[2], b[0], b[1], b[2], 1, null, null, 20000), body, precision), (down ? "bed " : "lakes ") + seed, sum);
                }
                out.println(sum.line(down ? "to the bed of a lake" : "lakes among hills"));
                notes.addAll(sum.notes);
                faults.addAll(sum.faults);
                wrong += sum.wrong;
                lost += sum.found - sum.there;
            }
            if (real != null) {
                final Real land = Real.read(real);
                final Sum sum = new Sum();
                for (final double[] c : land.cases) one(land, land.map, body, as(new Search.Ask(c[0], c[1], c[2], c[3], c[4], c[5], 3, null, null, 20000), body, precision), String.format(Locale.ROOT, "real land to %.0f %.0f %.0f", c[3], c[4], c[5]), sum);
                out.println(sum.line("the pack's own land"));
                notes.addAll(sum.notes);
                faults.addAll(sum.faults);
                wrong += sum.wrong;
                lost += sum.found - sum.there;
            }
            faults.forEach(n -> out.println("  WRONG " + n)); // all of them, and of the others a few
            notes.stream().filter(n -> !n.contains("WALLED_IN") && !n.contains("TOO_HIGH")).limit(12).forEach(n -> out.println("  " + n));
            out.println();
        }
        if (few > 0) out.println("WRONG: too few ways found on " + few + " kinds of hills");
        out.println(wrong + lost == 0 ? "good: everyone with a way came there, and was never inside anything or stood where it must not" : "WRONG: " + lost + " did not come there, and " + wrong + " went through something");
        return wrong + lost + few == 0 ? 0 : 1;
    }

    /** The land the author's test of the leap was made on (prototypes/way-finding/real-land), with its goals. */
    static final class Real implements Lands.Drawn {
        private final int x0;
        private final int y0;
        private final int z0;
        private final String[][] columns;
        final Floors map;
        /** From and to, three numbers each, for each goal with a start. */
        final List<double[]> cases = new ArrayList<>();

        private Real(final List<String> lines, final String goals) {
            final int[] head = Arrays.stream(lines.get(0).trim().split(" ")).mapToInt(Integer::parseInt).toArray();
            x0 = head[0];
            y0 = head[2];
            z0 = head[4];
            columns = new String[lines.size() - 1][];
            final Pattern run = Pattern.compile("(\\D)(\\d+)");
            for (int i = 1; i < lines.size(); i++) {
                final List<String> row = new ArrayList<>();
                for (final String c : lines.get(i).trim().split(" ")) {
                    if (c.charAt(0) == '=') {
                        for (int k = Integer.parseInt(c.substring(1)); k > 0; k--) row.add(row.get(row.size() - 1));
                    } else row.add(run.matcher(c).replaceAll(m -> Matcher.quoteReplacement(m.group(1).repeat(Integer.parseInt(m.group(2))))));
                }
                columns[i - 1] = row.toArray(String[]::new);
            }
            final int wide = columns[0].length;
            map = new Floors(Math.floorDiv(x0, 16), Math.floorDiv(y0, 16), Math.floorDiv(z0, 16), Math.floorDiv(x0 + wide - 1, 16) - Math.floorDiv(x0, 16) + 1, Math.floorDiv(head[3], 16) - Math.floorDiv(y0, 16) + 1, Math.floorDiv(z0 + columns.length - 1, 16) - Math.floorDiv(z0, 16) + 1);
            for (int y = 0; y < map.high; y++) for (int z = 0; z < map.deep; z++) for (int x = 0; x < map.wide; x++) map.set(map.x0 + x, map.y0 + y, map.z0 + z, Lands.cube(this, map.x0 + x, map.y0 + y, map.z0 + z));
            final Matcher m = Pattern.compile("\"goal\":\\[([^]]*)],.*?\"from\":(null|\\[([^]]*)])").matcher(goals);
            while (m.find()) {
                if (m.group(3) == null) continue;
                final double[] from = Arrays.stream(m.group(3).split(",")).mapToDouble(Double::parseDouble).toArray();
                final double[] to = Arrays.stream(m.group(1).split(",")).mapToDouble(Double::parseDouble).toArray();
                cases.add(new double[] {from[0], from[1], from[2], to[0] + 0.5, to[1], to[2] + 0.5});
            }
        }

        static Real read(final Path folder) throws IOException {
            return new Real(Files.readAllLines(folder.resolve("land.txt")), Files.readString(folder.resolve("cases.json")));
        }

        /** Beyond what was saved there is rock. Leaves and thin posts are taken as whole blocks. */
        @Override
        public int at(final int x, final int y, final int z) {
            if (z < z0 || z >= z0 + columns.length || x < x0 || x >= x0 + columns[0].length || y < y0) return Floors.SOLID;
            final String c = columns[z - z0][x - x0];
            if (y >= y0 + c.length()) return Lands.AIR;
            return switch (c.charAt(y - y0)) {
                case '#', 't', 'l' -> Floors.SOLID;
                case '~' -> Floors.WATER;
                case '!' -> Floors.HARM;
                default -> Lands.AIR;
            };
        }
    }
}
