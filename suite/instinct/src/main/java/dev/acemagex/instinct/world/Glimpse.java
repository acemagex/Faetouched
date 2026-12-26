package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Mind;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.show.Layer;
import dev.acemagex.instinct.core.show.Reading;
import dev.acemagex.instinct.core.show.Sheet;
import dev.acemagex.instinct.core.show.Shot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One look at a creature that changes nothing of it: only what is written down already is read. Much of what a {@link Life}
 * answers is worked out as it is asked and remembered, or draws chance, and none of that is asked here: no fact is read of
 * {@link Senses}, and {@code Life.info()} isn't asked either, whose words come from looks of its own. ShowTest holds this class to that.
 */
final class Glimpse {
    /** Points of a way that are sent: a way across a whole view distance has more. */
    private static final int POINTS = 64;
    /** Points sent of what it has gone already, where a way has too many. */
    private static final int BEHIND = 4;

    private Glimpse() {
    }

    /** A crossing that was on offer, or that it took. */
    record Leap(String way, Vec3 from, Vec3 lands, boolean taken) {
    }

    /**
     * @param sheet its tree's, and the number it was sent under; null where the choices are not asked for
     * @param pack whether its group is told of with it
     * @param before the look before, for what is only to change where it must
     */
    static Shot of(final Life life, final int layers, @Nullable final Sheet sheet, final int number, final boolean pack, @Nullable final Leap leap, final Shot before) {
        final Mind mind = life.mind();
        final boolean choices = sheet != null && Layer.CHOICES.in(layers) && mind.at() != null;
        final List<Shot.Track> route = Layer.ROUTE.in(layers) ? route(life, leap) : List.of();
        return before.with(Shot.Part.NOW, Reading.now(mind, life.level().getGameTime(), life.rising != null ? Shot.RISES : life.still, before.now()))
                .with(Shot.Part.VALUES, choices ? Reading.values(mind, sheet, number) : null)
                .with(Shot.Part.CLOCKS, choices ? Reading.clocks(mind, sheet) : null)
                .with(Shot.Part.CHANGES, choices ? Reading.changes(mind) : null)
                .with(Shot.Part.SIGHT, Layer.SENSES.in(layers) ? sight(life) : null)
                .with(Shot.Part.PACK, pack && Layer.PACK.in(layers) && life.member != null ? life.member.mates() : null)
                .with(Shot.Part.ROUTE, route.isEmpty() ? null : route);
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

    /** By the game's way-finding alone: one that finds its own has nothing there, and its ways are to come. */
    private static List<Shot.Track> route(final Life life, @Nullable final Leap leap) {
        final List<Shot.Track> out = new ArrayList<>();
        if (leap != null) {
            final String stage = life.crossing == null ? "" : " " + life.crossing.stage();
            out.add(new Shot.Track(Shot.CROSSING, List.of(point(leap.from), point(leap.lands)), 1, point(leap.lands), leap.taken, leap.way + stage));
        }
        final Mob mob = life.mob;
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

    @Nullable
    private static Shot.Point point(@Nullable final Vec3 at) {
        return at == null ? null : new Shot.Point(at.x, at.y, at.z);
    }
}
