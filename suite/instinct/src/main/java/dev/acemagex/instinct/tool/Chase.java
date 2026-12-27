package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Budget;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Reaches;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Scout;
import dev.acemagex.instinct.way.Search;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.IntFunction;

/**
 * The trial of a goal that moves: a player who runs over made-up land, turns, jumps down ledges and goes round houses, along a track
 * that is laid beforehand, and one or many who hunt them, with one sum of time in a tick for all their looks as on a server. It says
 * what a second of the chase costs and how far behind they are ({@code node tools/instinct.js chase}).
 */
public final class Chase {
    /** The sum of a tick and a turn in it, in nanoseconds, as the server has them; and places looked at between two looks at the clock. */
    private static final long MOMENT = 1_000_000;
    private static final long TURN = 30_000;
    private static final int BIT = 10;
    private static final int HIGH = 112;
    private static final int MARGIN = 2;
    /** Ticks that a chase lasts, and those of its beginning in which nobody asks how far behind they are. */
    private static final int LASTS = 1200;
    private static final int BEGINS = 200;
    private static final double WITHIN = 2;
    /** The player goes so much slower than whoever hunts them. */
    private static final double SLOWER = 0.9;

    private Chase() {
    }

    /** One kind of chase, over several lands. */
    static final class Sum {
        long ticks;
        long looks;
        long places;
        long looking;
        long going;
        final List<Double> spent = new ArrayList<>();
        double behind;
        long counted;
        long stood;
        long far;
        long noWay;
        long inside;

        static final String HEAD = String.format("%-26s %9s %9s %9s %9s %9s %9s %9s %9s %9s %9s", "", "ms/s", "looking", "going", "worst", "at 99%", "looks/s", "places/s", "behind", "stands %", "no way %");

        String line(final String name) {
            final double seconds = ticks / 20.0;
            final double[] all = spent.stream().mapToDouble(d -> d).sorted().toArray();
            return String.format(Locale.ROOT, "%-26s %9.3f %9.3f %9.3f %9.2f %9.2f %9.2f %9.0f %9.2f %9.2f %9.2f", name, (looking + going) / 1e6 / seconds, looking / 1e6 / seconds, going / 1e6 / seconds, all[all.length - 1], all[(int) (all.length * 0.99)],
                    looks / seconds, places / seconds, behind / Math.max(1, counted), 100.0 * stood / Math.max(1, counted), 100.0 * noWay / Math.max(1, counted)) + (inside > 0 ? "  WRONG: inside something for " + inside + " ticks" : "");
        }
    }

    /** A look as the server's: over a map of its own that gets each cube as it asks for it. */
    private static final class Look implements Budget.Looks, Journey.Look {
        final Floors real;
        final Floors map;
        final Budget budget;
        final Sum sum;
        final Scout scout;
        Search.Now now = Search.Now.LOOKS;
        boolean asked;
        Route soFar;

        Look(final Floors real, final Body body, final Search.Ask ask, final double x, final double y, final double z, final Budget budget, final Reaches reaches, final Sum sum) {
            this.real = real;
            this.budget = budget;
            this.sum = sum;
            final int[] sx = span(real.x0, real.wide, x, ask.x0(), ask.x1());
            final int[] sy = span(real.y0, real.high, y, ask.y0(), ask.y1());
            final int[] sz = span(real.z0, real.deep, z, ask.z0(), ask.z1());
            map = new Floors(sx[0], sy[0], sz[0], sx[1], sy[1], sz[1]);
            scout = new Scout(reaches, map, body, ask);
            sum.looks++;
            budget.add(this);
        }

        private static int[] span(final int first, final int many, final double a, final double b, final double c) {
            final int least = Math.max(first, ((int) Math.floor(Math.min(a, Math.min(b, c))) >> 4) - MARGIN);
            final int greatest = Math.min(first + many - 1, ((int) Math.floor(Math.max(a, Math.max(b, c))) >> 4) + MARGIN);
            return new int[] {least, Math.max(1, greatest - least + 1)};
        }

        @Override
        public boolean go(final long nanos) {
            final long until = System.nanoTime() + nanos;
            if (setsOut()) {
                soFar = scout.route();
                return false;
            }
            final int before = scout.looked();
            do {
                if (now == Search.Now.WANTS) give(scout.wants());
                now = scout.work(BIT);
            } while (now != Search.Now.DONE && System.nanoTime() < until);
            sum.places += scout.looked() - before;
            return done();
        }

        private boolean setsOut() {
            return asked && soFar == null && scout.looked() >= 20;
        }

        @Override
        public boolean waits() {
            return scout.waits() && !setsOut();
        }

        @Override
        public Floors land() {
            return map;
        }

        @Override
        public void give(final int... cube) {
            map.set(cube[0], cube[1], cube[2], real.get(cube[0], cube[1], cube[2]));
        }

        @Override
        public void renew() {
            // the land stays as it is
        }

        @Override
        public boolean done() {
            return now == Search.Now.DONE;
        }

        @Override
        public Route route() {
            return scout.route();
        }

        @Override
        public Route soFar() {
            asked = true;
            return soFar;
        }

        @Override
        public void stop() {
            scout.stop();
            budget.remove(l -> l == this);
        }
    }

    /** Where the player is in each tick: from one place to another and on, by ways of their own. Null where they come nowhere. */
    static List<double[]> track(final Lands.Drawn land, final Floors map, final int seed, final double speed) {
        final Body player = Body.walker("player", 0.6).pace("run", speed, 1.8).turn(30).precision(1).done();
        final Random random = new Random(seed * 7919L);
        double[] from = null;
        for (int i = 0; i < 20 && from == null; i++) from = WayTrial.fits(land, map, player, 30 + random.nextInt(36), 30 + random.nextInt(36), 0);
        if (from == null) return null;
        final Trip trip = new Trip(land, player, from[0], from[1], from[2], 0);
        final List<double[]> out = new ArrayList<>();
        for (int tries = 0; out.size() < LASTS && tries < 300; tries++) {
            final double[] to = WayTrial.fits(land, map, player, 10 + random.nextInt(76), 10 + random.nextInt(76), 0);
            if (to == null) continue;
            final Search.Ask ask = new Search.Ask(trip.x, trip.y, trip.z, to[0], to[1], to[2]);
            final Search s = new Search(map, player, ask);
            s.work(Integer.MAX_VALUE);
            if (!s.route().found()) continue;
            final Follower f = new Follower(map, player, ask, s.route());
            final int turns = 60 + random.nextInt(200); // then they turn, wherever they are
            for (int k = 0; k < turns && out.size() < LASTS; k++) {
                final Follower.Now now = f.tick(trip.x, trip.y, trip.z, trip.yaw);
                if (now != Follower.Now.GOES) break;
                trip.tick(f);
                out.add(new double[] {trip.x, trip.y, trip.z});
            }
        }
        return out.size() < LASTS ? null : out;
    }

    /** So many hunt whoever goes along that track. */
    static void hunt(final Lands.Drawn land, final Floors map, final Body body, final List<double[]> track, final int many, final int seed, final Sum sum) {
        final Budget budget = new Budget(System::nanoTime, TURN);
        final int[] tick = new int[1];
        final Reaches reaches = new Reaches(map::get, () -> tick[0]);
        final Random random = new Random(seed * 104729L);
        final List<Trip> bodies = new ArrayList<>();
        final List<Journey> journeys = new ArrayList<>();
        final double[] begins = track.get(0);
        for (int tries = 0; tries < many * 50 && bodies.size() < many; tries++) {
            final double way = random.nextDouble() * 2 * Math.PI;
            final double far = 12 + random.nextDouble() * 18;
            final int x = (int) (begins[0] + far * Math.cos(way));
            final int z = (int) (begins[2] + far * Math.sin(way));
            if (x < 4 || z < 4 || x > Lands.WIDE - 5 || z > Lands.WIDE - 5) continue;
            final double[] at = WayTrial.fits(land, map, body, x, z, 0);
            if (at == null) continue;
            bodies.add(new Trip(land, body, at[0], at[1], at[2], 0));
            journeys.add(new Journey(body, (ask, bx, by, bz) -> new Look(map, body, ask, bx, by, bz, budget, reaches, sum)));
        }
        for (int t = 0; t < track.size(); t++) {
            tick[0] = t;
            final double[] p = track.get(t);
            final Journey.Goal goal = new Journey.Goal(p[0], p[1], p[2], WITHIN, null);
            long going = 0;
            for (int i = 0; i < bodies.size(); i++) {
                final Trip b = bodies.get(i);
                final Journey j = journeys.get(i);
                final boolean stands = b.stands();
                final long t0 = System.nanoTime();
                j.tick(b.x, b.y, b.z, b.yaw, 9, stands, goal);
                going += System.nanoTime() - t0;
                b.tick(j.yaw(), j.course(), j.pace(), body.paces.get(0).high());
                if (t < BEGINS) continue;
                sum.counted++;
                final double off = Math.hypot(b.x - p[0], b.z - p[2]);
                sum.behind += off;
                if (j.now() == Journey.Now.NO_WAY) sum.noWay++;
                else if (off > WITHIN + 1.5 && j.pace() == 0) sum.stood++;
            }
            final long looking = budget.waiting() > 0 ? budget.tick(MOMENT) : 0;
            sum.looking += looking;
            sum.going += going;
            sum.spent.add((looking + going) / 1e6);
            sum.ticks++;
        }
        for (final Trip b : bodies) sum.inside += b.inside;
    }

    /** The lands it is run on. */
    static Map<String, IntFunction<Lands.Drawn>> lands() {
        final Map<String, IntFunction<Lands.Drawn>> out = new LinkedHashMap<>();
        for (final String name : List.of("open rolling hills", "steep hills", "wooded hills", "terraces 3 high")) out.put(name, seed -> Lands.drawn(Lands.trial().get(name).apply(seed)));
        out.put("fences, posts and slabs", Lands::fences);
        out.put("houses", Lands::houses);
        out.put("overhangs and a stream", Lands.deep().get("overhangs and a stream"));
        return out;
    }

    /** Runs it all: one hunter over so many lands of each kind, then forty over a few of them. */
    public static void run(final int lands, final PrintStream out) {
        final Body[] bodies = {Bodies.leshy(), Bodies.humanoid(), Bodies.hound()};
        for (final int many : new int[] {0, 1, 40}) { // the first round is so that the machine knows the code before it is timed
            for (final Body body : bodies) {
                if (many > 0) out.println(body.name + ", " + many + " at once\n" + Sum.HEAD);
                final Body walks = plain(body);
                for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : lands().entrySet()) {
                    final Sum sum = new Sum();
                    final int n = many == 0 ? 1 : many == 1 ? lands : Math.max(1, lands / 5);
                    for (int seed = 1; seed <= n; seed++) {
                        final Lands.Drawn land = kind.getValue().apply(seed);
                        final Floors map = Lands.floors(land, Lands.WIDE, HIGH, Lands.WIDE);
                        final List<double[]> track = track(land, map, seed, SLOWER * walks.paces.get(walks.paces.size() - 1).speed());
                        if (track != null) hunt(land, map, walks, track, Math.max(1, many), seed, sum);
                    }
                    if (many > 0) out.println(sum.ticks == 0 ? kind.getKey() + ": no track" : sum.line(kind.getKey()));
                }
                if (many > 0) out.println();
            }
        }
    }

    /** The same body with no moves: nobody plays those here. */
    private static Body plain(final Body b) {
        final Body.Maker m = Body.walker(b.name, b.wide).length(b.length).turn(b.turn).steep(b.steep, b.steepPace).precision(b.precision).search(b.search).eager(b.eager);
        b.paces.forEach(p -> m.pace(p.name(), p.speed(), p.high()));
        b.limbs.forEach(l -> m.limb(l.ahead(), l.left(), l.reach(), l.up(), l.down()));
        return m.done();
    }
}
