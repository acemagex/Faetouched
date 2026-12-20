package dev.acemagex.trellis.core.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.Kinds.Movement;
import dev.acemagex.trellis.core.rules.Kinds.Pattern;
import dev.acemagex.trellis.core.rules.PestState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The test host's watch rows (the author's rule of 2026-12-13, B-169: each data key acted on in the world has a server
 * row that watches its behaviour over ticks). A watch looks at one board every server tick for its length, then logs one
 * line, {@code trellis: watch <key> (<ticks> ticks) ok ...} or {@code ... FAIL ...}, which a server run's command script
 * waits for. Test switch only. The keys, by B-169's names ({@code <kind>.<entry>}): {@code trellis_pest.pattern=swarm},
 * {@code trellis_pest.pattern=flee}, {@code trellis_pest.movement=burrowing}, {@code trellis_pest.movement=flying}, {@code trellis_pest.speed}.
 */
public final class Watches {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Watch> RUNNING = new ArrayList<>();

    private Watches() {
    }

    /** Starts a watch of a key on a board for so many server ticks; false when the key is unknown. */
    public static boolean start(final WorldHost h, final String key, final int ticks) {
        final Watch w = switch (key) {
            case "trellis_pest.pattern=swarm" -> new Swarm(h, ticks);
            case "trellis_pest.pattern=flee" -> new OnBoard(h, ticks, key);
            case "trellis_pest.movement=flying" -> new Flying(h, ticks);
            case "trellis_pest.movement=burrowing" -> new Burrowing(h, ticks);
            case "trellis_pest.speed" -> new Speed(h, ticks);
            default -> null;
        };
        if (w == null) return false;
        RUNNING.add(w);
        return true;
    }

    /** Each server tick, after the boards' own. */
    public static void tickAll() {
        for (final Watch w : List.copyOf(RUNNING)) {
            if (w.host.session() == null || w.host.session().over()) {
                RUNNING.remove(w);
                LOG.info("trellis: watch {} ({} ticks) FAIL the board ended during the watch", w.key, w.length);
                continue;
            }
            w.tick();
            if (--w.left <= 0) {
                RUNNING.remove(w);
                final String verdict = w.verdict();
                LOG.info("trellis: watch {} ({} ticks) {}", w.key, w.length, verdict);
            }
        }
    }

    public static void forgetAll() {
        RUNNING.clear();
    }

    private abstract static class Watch {
        final WorldHost host;
        final String key;
        final int length;
        int left;

        Watch(final WorldHost host, final int ticks, final String key) {
            this.host = host;
            this.left = ticks;
            this.length = ticks;
            this.key = key;
        }

        int elapsed() {
            return length - left;
        }

        abstract void tick();

        /** "ok ..." or "FAIL ...". */
        abstract String verdict();

        Map<UUID, Entity> entities() {
            final Map<UUID, Entity> out = new HashMap<>();
            for (final PestState p : host.session().pests()) {
                final Entity e = host.level.getEntity(p.id());
                if (e != null) out.put(p.id(), e);
            }
            return out;
        }

        boolean onBoard(final Entity e) {
            return e.getX() >= host.origin.getX() && e.getX() < host.origin.getX() + host.width
                    && e.getZ() >= host.origin.getZ() && e.getZ() < host.origin.getZ() + host.depth;
        }

        PestType type(final PestState p) {
            return TrellisData.get().pests().get(p.type());
        }
    }

    /**
     * How far from its kind's centre a swarm pest may be over the watch's second half: the rule's 2 blocks, plus slack
     * for the goal's 10-tick step and its turn to a plant once in range. Without the rule the row's pests split to two
     * plants 12 tiles apart, about 6 blocks from their centre.
     */
    static final double SWARM_LIMIT = 4;

    /** pest.pattern=swarm: over the watch's second half, every swarm pest within {@link #SWARM_LIMIT} blocks of its kind's centre. */
    private static final class Swarm extends Watch {
        double worst;
        int seen;

        Swarm(final WorldHost h, final int ticks) {
            super(h, ticks, "trellis_pest.pattern=swarm");
        }

        @Override
        void tick() {
            if (elapsed() < length / 2) return;
            final Map<UUID, Entity> es = entities();
            final Map<String, List<Entity>> byType = new HashMap<>();
            for (final PestState p : host.session().pests()) {
                final PestType t = type(p);
                if (t == null || t.pattern() != Pattern.SWARM || !es.containsKey(p.id())) continue;
                byType.computeIfAbsent(p.type(), k -> new ArrayList<>()).add(es.get(p.id()));
            }
            for (final List<Entity> group : byType.values()) {
                if (group.size() < 2) continue;
                double cx = 0;
                double cz = 0;
                for (final Entity e : group) {
                    cx += e.getX();
                    cz += e.getZ();
                }
                cx /= group.size();
                cz /= group.size();
                for (final Entity e : group) worst = Math.max(worst, Math.hypot(e.getX() - cx, e.getZ() - cz));
                seen++;
            }
        }

        @Override
        String verdict() {
            if (seen == 0) return "FAIL no swarm of two or more was seen";
            return worst <= SWARM_LIMIT ? String.format("ok farthest %.2f blocks from the centre", worst)
                    : String.format("FAIL a swarm pest %.2f blocks from its centre", worst);
        }
    }

    /** pest.pattern=flee: every pest stays on its board's rectangle all the watch (a lure stands in for a player). */
    private static final class OnBoard extends Watch {
        int off;
        int seen;
        double moved;
        final Map<UUID, Vec3> start = new HashMap<>();

        OnBoard(final WorldHost h, final int ticks, final String key) {
            super(h, ticks, key);
        }

        @Override
        void tick() {
            for (final Map.Entry<UUID, Entity> e : entities().entrySet()) {
                seen++;
                if (!onBoard(e.getValue())) off++;
                start.putIfAbsent(e.getKey(), e.getValue().position());
                moved = Math.max(moved, e.getValue().position().distanceTo(start.get(e.getKey())));
            }
        }

        @Override
        String verdict() {
            if (seen == 0) return "FAIL no pest was seen";
            if (moved < 1) return "FAIL no pest fled (moved " + String.format("%.2f", moved) + " blocks)";
            return off == 0 ? String.format("ok on the board every tick, fled %.2f blocks", moved) : "FAIL off the board in " + off + " pest-ticks";
        }
    }

    /** pest.movement=flying: a flying type is carried by a flying entity, kept over the board. */
    private static final class Flying extends Watch {
        int wrong;
        int off;
        int seen;

        Flying(final WorldHost h, final int ticks) {
            super(h, ticks, "trellis_pest.movement=flying");
        }

        @Override
        void tick() {
            final Map<UUID, Entity> es = entities();
            for (final PestState p : host.session().pests()) {
                final PestType t = type(p);
                if (t == null || t.movement() != Movement.FLYING || !es.containsKey(p.id())) continue;
                seen++;
                final Entity e = es.get(p.id());
                if (!(e instanceof PestEntity.Flying)) wrong++;
                if (!onBoard(e)) off++;
            }
        }

        @Override
        String verdict() {
            if (seen == 0) return "FAIL no flying pest was seen";
            if (wrong > 0) return "FAIL a flying type carried by another entity in " + wrong + " pest-ticks";
            return off == 0 ? "ok a flying entity over the board every tick" : "FAIL off the board in " + off + " pest-ticks";
        }
    }

    /** pest.movement=burrowing: while not eating, under ground (the rules) and unseen (the entity), and a hit refused; again after a meal. */
    private static final class Burrowing extends Watch {
        int exposed;
        int aboveGround;
        int visible;
        long firstExposed = -1;
        int travelling;
        int meals;
        int travelledAfterMeal;
        int hitRefused;
        int hitTried;
        final Set<UUID> ate = new HashSet<>();

        Burrowing(final WorldHost h, final int ticks) {
            super(h, ticks, "trellis_pest.movement=burrowing");
        }

        @Override
        void tick() {
            final Map<UUID, Entity> es = entities();
            for (final PestState p : host.session().pests()) {
                final PestType t = type(p);
                if (t == null || t.movement() != Movement.BURROWING || !es.containsKey(p.id())) continue;
                if (p.eating() != null) {
                    if (ate.add(p.id())) meals++;
                    continue;
                }
                if (elapsed() < 30) continue;   // the goal's first look
                travelling++;
                if (ate.contains(p.id())) travelledAfterMeal++;
                if (!p.under() || !es.get(p.id()).isInvisible()) {
                    exposed++;
                    if (!p.under()) aboveGround++;
                    if (!es.get(p.id()).isInvisible()) visible++;
                    if (firstExposed < 0) firstExposed = elapsed();
                }
                if (elapsed() % 20 == 0) {
                    hitTried++;
                    final GardenAct.Outcome o = host.session().act(WorldHost.CONSOLE, new GardenAct.HitPest(p.id()));
                    if (!o.applied()) hitRefused++;
                }
            }
        }

        @Override
        String verdict() {
            if (travelling == 0) return "FAIL no burrowing pest was seen travelling";
            if (meals == 0) return "FAIL no burrowing pest ate";
            if (travelledAfterMeal == 0) return "FAIL no burrowing pest travelled after a meal";
            if (exposed > 0) return "FAIL seen or above ground while travelling in " + exposed + " of " + travelling + " pest-ticks (above ground " + aboveGround + ", visible " + visible + ", first at tick " + firstExposed + ")";
            if (hitRefused != hitTried) return "FAIL hit while travelling " + (hitTried - hitRefused) + " of " + hitTried + " times";
            return "ok unseen and not hittable while travelling, " + meals + " meal(s), " + travelledAfterMeal + " pest-ticks after a meal";
        }
    }

    /** pest.speed: a travelling walking pest's blocks a second, within a band around its data speed. */
    private static final class Speed extends Watch {
        final Map<UUID, Vec3> last = new HashMap<>();
        final List<Double> perTick = new ArrayList<>();
        double distance;
        int moving;
        double dataSpeed;
        final int pathsAtStart = PestEntity.pathsStarted;
        final long startNanos = System.nanoTime();

        Speed(final WorldHost h, final int ticks) {
            super(h, ticks, "trellis_pest.speed");
        }

        @Override
        void tick() {
            final Map<UUID, Entity> es = entities();
            for (final PestState p : host.session().pests()) {
                final PestType t = type(p);
                if (t == null || t.movement() != Movement.WALKING || !es.containsKey(p.id())) continue;
                final Vec3 now = es.get(p.id()).position();
                final Vec3 was = last.put(p.id(), now);
                if (was == null || p.eating() != null || elapsed() < 20) continue;
                final double step = Math.hypot(now.x - was.x, now.z - was.z);
                distance += step;
                perTick.add(step);
                moving++;
                dataSpeed = t.speed();
            }
        }

        @Override
        String verdict() {
            if (moving == 0) return "FAIL no walking pest was seen travelling";
            final double measured = distance / moving * 20;
            // each second's own speed, the readout of a pause or a path restarted (a step in the series)
            final StringBuilder seconds = new StringBuilder();
            for (int s = 0; s + 20 <= perTick.size(); s += 20) {
                double d = 0;
                for (int k = s; k < s + 20; k++) d += perTick.get(k);
                seconds.append(String.format(java.util.Locale.ROOT, "%s%.2f", seconds.length() == 0 ? "" : " ", d));
            }
            final double ms = (System.nanoTime() - startNanos) / 1e6 / Math.max(1, length);
            final String m = String.format(java.util.Locale.ROOT, "%.2f blocks a second against the data's %.2f; each second [%s]; %d path(s) started; %.1f ms a tick",
                    measured, dataSpeed, seconds, PestEntity.pathsStarted - pathsAtStart, ms);
            return measured >= SPEED_LOW * dataSpeed && measured <= SPEED_HIGH * dataSpeed ? "ok " + m : "FAIL " + m;
        }
    }

    /** The speed row's band around a pest's data speed (set from the measured runs; see docs/testing.md). */
    static final double SPEED_LOW = 0.85;
    static final double SPEED_HIGH = 1.15;
}
