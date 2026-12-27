package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Reading;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Standing;
import dev.acemagex.instinct.way.Trace;
import dev.acemagex.instinct.way.Way;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One look at a creature that changes nothing of it: only what is written down already is read. Much of what a {@link Life}
 * answers is worked out as it is asked and remembered, or draws chance, and none of that is asked here: no fact is read of
 * {@link Senses}, and {@code Life.info()} isn't asked either, whose words come from looks of its own. GlimpseTest holds this class to that.
 */
final class Glimpse {
    /** Points of a way that are sent: a way across a whole view distance has more. */
    private static final int POINTS = 64;
    /** Points sent of what it has gone already, where a way has too many. */
    private static final int BEHIND = 4;

    private Glimpse() {
    }

    /** Places of a search that go out with one look: a long one comes over piece by piece. */
    private static final int PIECE = 512;
    /** Blocks to each side, and up and down, in which it is told where it can stand; places at the most; and how far it goes before that is counted from elsewhere. */
    private static final int WIDE = 12;
    private static final int HIGH = 6;
    private static final int GROUND = 1024;
    private static final int MOVES = 4;
    /** How far a line may be from the ground that it goes over. */
    private static final double NEAR = 0.6;

    /** A crossing that was on offer, or that it took. */
    record Leap(String way, Vec3 from, Vec3 lands, boolean taken) {
    }

    /**
     * @param sheet its tree's, and the number it was sent under; null where the choices are not asked for
     * @param pack whether its group is told of with it
     * @param ground whether it is worked out anew where it can stand
     * @param before the look before, for what is only to change where it must
     */
    static Shot of(final Life life, final int layers, @Nullable final Sheet sheet, final int number, final boolean pack, @Nullable final Leap leap, final boolean ground, final Shot before) {
        final Mind mind = life.mind();
        final boolean choices = sheet != null && Layer.CHOICES.in(layers) && mind.at() != null;
        final List<Shot.Track> route = Layer.ROUTE.in(layers) ? route(life, leap) : List.of();
        return before.with(Shot.Part.NOW, Reading.now(mind, life.level().getGameTime(), life.rising != null ? Shot.RISES : life.still, before.now()))
                .with(Shot.Part.VALUES, choices ? Reading.values(mind, sheet, number) : null)
                .with(Shot.Part.CLOCKS, choices ? Reading.clocks(mind, sheet) : null)
                .with(Shot.Part.CHANGES, choices ? Reading.changes(mind) : null)
                .with(Shot.Part.SIGHT, Layer.SENSES.in(layers) ? sight(life) : null)
                .with(Shot.Part.PACK, pack && Layer.PACK.in(layers) && life.member != null ? life.member.mates() : null)
                .with(Shot.Part.ROUTE, route.isEmpty() ? null : route)
                .with(Shot.Part.SEARCH, Layer.SEARCH.in(layers) ? search(life.notes, before.search()) : null)
                .with(Shot.Part.GROUND, !Layer.GROUND.in(layers) ? null : ground ? ground(life, before.ground()) : before.ground());
    }

    private static Shot.Sight sight(final Life life) {
        final Mind mind = life.mind();
        final List<Shot.Eye> eyes = new ArrayList<>();
        for (final Json.Obj f : life.grown.tree().facts.values()) {
            if (!"player_near".equals(f.get("type"))) continue;
            final double crouches = mind.knownNumber(f.get("crouches"), 0);
            final Shot.Eye eye = new Shot.Eye(mind.knownNumber(f.get("stands"), 0), crouches, mind.knownNumber(f.get("behind"), crouches), mind.knownNumber(f.get("keeps_within"), 0));
            if (!eyes.contains(eye)) eyes.add(eye);
        }
        final Object hunts = life.held("hunts");
        final LivingEntity prey = hunts != null && mind.known(String.valueOf(hunts)) instanceof String id ? life.someone(id) : null;
        final Map<String, Double> area = life.grown.tree().area;
        final Shot.Point home = point(life.kept.home);
        final Shot.Land land = area == null || home == null ? null : new Shot.Land(home, area.get("radius"), area.getOrDefault("under", Double.NaN), area.getOrDefault("free", Double.NaN));
        return new Shot.Sight(eyes, prey == null ? -1 : prey.getId(), home, land);
    }

    private static List<Shot.Track> route(final Life life, @Nullable final Leap leap) {
        final List<Shot.Track> out = new ArrayList<>();
        if (leap != null) {
            final String stage = life.crossing == null ? "" : " " + life.crossing.stage();
            out.add(new Shot.Track(Shot.CROSSING, List.of(point(leap.from), point(leap.lands)), 1, point(leap.lands), leap.taken, leap.way + stage));
        }
        final Mob mob = life.mob;
        final Walks walks = life.walker();
        if (walks != null && walks.journey() != null) {
            own(mob, walks.journey(), out);
            return out;
        }
        final Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) return out;
        final int all = path.getNodeCount();
        final int next = path.getNextNodeIndex();
        final int first = all <= POINTS ? 0 : Math.max(0, next - BEHIND);
        final int last = Math.min(all, first + POINTS);
        final List<Shot.Point> points = new ArrayList<>(last - first);
        for (int i = first; i < last; i++) points.add(point(path.getEntityPosAtNode(mob, i)));
        // go_to lays a straight line as a way of a single point
        final boolean straight = all == 1 && life.grown.tree().body.way == null;
        final BlockPos goal = path.getTarget();
        out.add(new Shot.Track(straight ? Shot.STRAIGHT : Shot.BY_GAME, points, next - first, straight ? points.get(0) : new Shot.Point(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5), path.canReach(), ""));
        return out;
    }

    /** A way that it found itself, a track for each stretch that it goes in the same way; what lies behind the leg before this one is left out. */
    private static void own(final Mob mob, final Journey its, final List<Shot.Track> out) {
        final Search.Ask aim = its.aim();
        if (aim == null) return;
        final Shot.Point goal = new Shot.Point(aim.x1(), aim.y1(), aim.z1());
        final List<Leg> legs = its.legs();
        if (legs.isEmpty()) {
            if (its.now() == Journey.Now.NO_WAY) out.add(new Shot.Track(Shot.OWN, List.of(), 0, goal, false, ""));
            return;
        }
        final int kind = its.guesses() ? Shot.GUESS : Shot.OWN;
        final int on = Math.max(0, its.at());
        int all = 0;
        for (int i = Math.max(0, on - 1); i < legs.size() && all < POINTS;) {
            final Way way = legs.get(i).way();
            final List<Shot.Point> points = new ArrayList<>();
            int next = 0;
            for (; i < legs.size() && legs.get(i).way() == way && all + points.size() < POINTS; i++) {
                final Leg leg = legs.get(i);
                final double along = i < on ? Double.MAX_VALUE : i > on ? -1 : leg.along(mob.getX(), mob.getZ());
                final List<double[]> of = leg.points(NEAR);
                for (int k = points.isEmpty() ? 0 : 1; k < of.size() && all + points.size() < POINTS; k++) {
                    final double[] p = of.get(k);
                    if (i == on && k == 0 || Math.hypot(p[0] - leg.x0(), p[2] - leg.z0()) <= along && !(i == on && k == of.size() - 1)) next = points.size() + 1;
                    points.add(new Shot.Point(p[0], p[1], p[2]));
                }
            }
            all += points.size();
            final boolean last = i >= legs.size() || all >= POINTS;
            out.add(new Shot.Track(kind, points, next, last ? goal : null, its.leads(), way.name));
        }
    }

    /** What it noted of its last search. A little more of it goes out with each look. */
    @Nullable
    private static Shot.Search search(@Nullable final Notes notes, @Nullable final Shot.Search before) {
        if (notes == null || notes.look == null || notes.look.trace == null) return null;
        final Finder.Seek look = notes.look;
        final Trace t = look.trace;
        final Shot.Places was = before != null && before.number() == notes.number ? before.at() : null;
        final int had = was == null ? 0 : Math.ceilDiv(was.at().length, t.step() / was.step());
        final int many = Math.min(t.count(), had + PIECE);
        final Shot.Places at = was != null && many == was.at().length && t.step() == was.step() ? was : new Shot.Places(t.x, t.y, t.z, t.middle, t.step(), t.first(many));
        return new Shot.Search(notes.number, at, look.looked(), (int) (t.nanos() / 1000), look.ticks(), look.said(), t.isTold());
    }

    /** Where it can stand about it, by the land that it knows: worked out on that map, which nobody asks for more. */
    @Nullable
    private static Shot.Ground ground(final Life life, @Nullable final Shot.Ground before) {
        final Notes notes = life.notes;
        if (notes == null) return null;
        notes.goes(life.walker());
        if (notes.map == null || notes.body == null) return null;
        int x = Mth.floor(life.mob.getX());
        int y = (int) Math.round(life.mob.getY() * 16);
        int z = Mth.floor(life.mob.getZ());
        if (before != null) { // from where it was before, as long as that is near: then what stayed is no news
            final Shot.Places was = before.stands();
            if (Math.abs(was.x() - x) <= MOVES && Math.abs(was.z() - z) <= MOVES && Math.abs(was.y() - y) <= MOVES * 16) {
                x = was.x();
                y = was.y();
                z = was.z();
            }
        }
        final Standing is = Standing.about(notes.map, notes.body, notes.area, x, y, z, WIDE, HIGH, GROUND);
        return new Shot.Ground(new Shot.Places(x, y, z, is.middle(), 1, is.stands()), new Shot.Places(x, y, z, is.middle(), 1, is.out()));
    }

    @Nullable
    private static Shot.Point point(@Nullable final Vec3 at) {
        return at == null ? null : new Shot.Point(at.x, at.y, at.z);
    }
}
