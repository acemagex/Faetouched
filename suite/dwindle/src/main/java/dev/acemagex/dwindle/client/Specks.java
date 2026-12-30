package dev.acemagex.dwindle.client;

import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.rules.Numbers;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Dust, splashes, crumbs and sparks that come from a small player are as small as they are. The game and other mods make them in dozens
 * of places, but all of them beside the body, so a speck is known by where it is born.
 */
public final class Specks {

    /** What a speck can be told. The game's particle is one ({@code ParticleMixin}). */
    public interface Speck {

        /**
         * @param size what its size is multiplied by
         * @param toss the same for its speed
         * @param gravity the same for what pulls it down
         */
        void dwindle$fit(float size, float toss, float gravity);
    }

    /** What a server sends comes some ticks late, and in one tick a sprint carries a tiny player farther than they are wide. */
    private static final int REMEMBERED = 10;
    /** Farther than this in one tick is no way that was walked. */
    private static final double LEAP = 4;

    /** How far above the feet other mods let specks begin for everybody. */
    private static final double FIXED = 0.3;

    /** Where each small player was at the end of the last ticks, the newest first. */
    private static final Map<Player, Deque<Vec3>> TRAILS = new HashMap<>();

    private Specks() {
    }

    /** Once a tick. */
    public static void follow(@Nullable final ClientLevel level) {
        TRAILS.keySet().removeIf(p -> p.level() != level || p.isRemoved() || p.getScale() >= 1);
        if (level == null) return;
        for (final Player p : level.players()) {
            if (p.getScale() >= 1) continue;
            final Deque<Vec3> trail = TRAILS.computeIfAbsent(p, q -> new ArrayDeque<>());
            trail.addFirst(p.position());
            if (trail.size() > REMEMBERED) trail.removeLast();
        }
    }

    /** A speck was made here. */
    public static void born(final Speck speck, final double x, final double y, final double z) {
        for (final Map.Entry<Player, Deque<Vec3>> e : TRAILS.entrySet()) {
            final Player p = e.getKey();
            if (!along(p, e.getValue(), x, y, z)) continue;
            final Numbers n = Settings.of(true);
            final float size = p.getScale();
            speck.dwindle$fit(size, (float) n.toss(size), (float) n.gravity(size));
            return;
        }
    }

    private static boolean along(final Player p, final Deque<Vec3> trail, final double x, final double y, final double z) {
        final double side = p.getBbWidth() * 1.5;
        final double body = p.getBbHeight();
        Vec3 later = p.position();
        for (final Vec3 was : trail) {
            if (later.distanceToSqr(was) > LEAP * LEAP) return false;
            // others add up to a few tenths of a block to where they stand
            if (between(x, later.x, was.x, side, side) && between(z, later.z, was.z, side, side) && between(y, later.y, was.y, body, Math.max(body, FIXED))) return true;
            later = was;
        }
        return false;
    }

    private static boolean between(final double v, final double a, final double b, final double below, final double above) {
        return v >= Math.min(a, b) - below && v <= Math.max(a, b) + above;
    }
}
