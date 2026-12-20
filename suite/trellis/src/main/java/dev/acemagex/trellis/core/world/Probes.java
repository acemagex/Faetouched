package dev.acemagex.trellis.core.world;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The speed probe (test switch only; B-163, the plan session's calibration of a pest's speed): a pest entity bound to no
 * board, so none of Trellis's goals moves it, sent once by vanilla's own navigation along a straight run at a given
 * modifier. Every server tick it records the position; at the end it logs one line: the steady speed in blocks a second
 * (the first 20 ticks of acceleration left out), each second's own speed (the spread), the wall time a tick took (a
 * server running behind would show), and whether the path finished or stopped early.
 */
public final class Probes {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Probe> RUNNING = new ArrayList<>();
    /** Ticks left out at the start: acceleration and the first path. */
    static final int SETTLE = 20;

    private Probes() {
    }

    private static final class Probe {
        final PestEntity pest;
        final String label;
        final double modifier;
        final int length;
        int tick;
        long startNanos;
        final List<Vec3> path = new ArrayList<>();
        BlockPos target;
        int grounded;
        String under = "";
        /** Ticks spent asking for a path before it was given (sent once the entity has ticked; vanilla refuses a path on its first tick). */
        int asked;
        boolean sent;

        Probe(final PestEntity pest, final String label, final double modifier, final int length) {
            this.pest = pest;
            this.label = label;
            this.modifier = modifier;
            this.length = length;
        }
    }

    /** Spawns a probe entity of the movement's kind at {@code from} and sends it to {@code to}. */
    public static String start(final ServerLevel level, final String movement, final BlockPos from, final BlockPos to,
                               final double modifier, final int ticks) {
        final EntityType<? extends PestEntity> type = switch (movement) {
            case "flying" -> TrellisRegistry.FLYING_PEST.get();
            case "burrowing" -> TrellisRegistry.BURROWING_PEST.get();
            case "walking" -> TrellisRegistry.WALKING_PEST.get();
            default -> null;
        };
        if (type == null) return "no movement " + movement;
        final PestEntity e = type.create(level);
        if (e == null) return "could not make the entity";
        e.probe = true;
        e.moveTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5, 0, 0);
        level.addFreshEntity(e);
        final Probe p = new Probe(e, movement + " modifier " + modifier, modifier, ticks);
        p.target = to;
        RUNNING.add(p);
        return "probing " + p.label;
    }

    public static void tickAll() {
        for (final Probe p : List.copyOf(RUNNING)) {
            if (!p.sent) {
                // the path is asked for once the entity is in the world and has ticked, again each tick for a second
                p.sent = p.pest.getNavigation().moveTo(p.target.getX() + 0.5, p.target.getY(), p.target.getZ() + 0.5, p.modifier);
                if (!p.sent) {
                    if (++p.asked < 20) continue;
                    RUNNING.remove(p);
                    LOG.info("trellis: probe {}: no path to {} after {} ticks", p.label, p.target.toShortString(), p.asked);
                    p.pest.discard();
                    continue;
                }
                p.startNanos = System.nanoTime();
            }
            p.path.add(p.pest.position());
            if (p.pest.onGround()) p.grounded++;
            if (p.tick == 0) p.under = p.pest.level().getBlockState(p.pest.blockPosition().below()).getBlock().getDescriptionId()
                    + " under, " + p.pest.level().getBlockState(p.pest.blockPosition()).getBlock().getDescriptionId() + " at its feet";
            if (++p.tick < p.length && p.pest.isAlive()) continue;
            RUNNING.remove(p);
            LOG.info("trellis: probe {}", report(p));
            p.pest.discard();
        }
    }

    public static void forgetAll() {
        for (final Probe p : RUNNING) p.pest.discard();
        RUNNING.clear();
    }

    private static String report(final Probe p) {
        final double msPerTick = (System.nanoTime() - p.startNanos) / 1e6 / Math.max(1, p.tick);
        if (p.path.size() <= SETTLE + 20) return p.label + ": too short a run (" + p.path.size() + " ticks)";
        final Vec3 a = p.path.get(SETTLE);
        final Vec3 b = p.path.get(p.path.size() - 1);
        final int span = p.path.size() - 1 - SETTLE;
        final double steady = Math.hypot(b.x - a.x, b.z - a.z) / span * 20;
        final StringBuilder seconds = new StringBuilder();
        double lo = Double.MAX_VALUE;
        double hi = 0;
        for (int s = SETTLE; s + 20 < p.path.size(); s += 20) {
            final Vec3 x = p.path.get(s);
            final Vec3 y = p.path.get(s + 20);
            final double v = Math.hypot(y.x - x.x, y.z - x.z);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
            seconds.append(String.format(Locale.ROOT, "%s%.2f", seconds.length() == 0 ? "" : " ", v));
        }
        final boolean done = p.pest.getNavigation().isDone();
        final StringBuilder xs = new StringBuilder();
        for (int s = 0; s < p.path.size(); s += 20) xs.append(String.format(Locale.ROOT, "%s%.1f/%.2f", xs.length() == 0 ? "" : " ", p.path.get(s).x, p.path.get(s).y));
        return String.format(Locale.ROOT, "%s: steady %.3f blocks a second over %d ticks; each second [%s] (spread %.2f to %.2f); "
                + "%.1f ms a tick; path %s; on the ground %d of %d ticks; x/y each second [%s]; at the start %s", p.label, steady, span, seconds, lo, hi,
                msPerTick, done ? "finished or stopped" : "still going", p.grounded, p.path.size(), xs, p.under);
    }
}
