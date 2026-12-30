package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.core.Tree;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What a creature cannot walk and may cross in another way. When to look is way-finding's to say, whether to take what is
 * offered the tree's, and how it is done that of whoever has given the type its hands ({@link InstinctApi#crosses}).
 */
final class Crossings {
    private static final Logger LOG = LogUtils.getLogger();
    static final List<String> STAGES = List.of("lead", "wind_up", "air", "landing");

    private Crossings() {
    }

    private record By(InstinctApi.Look look, InstinctApi.Move move) {
    }

    /** A crossing that may be begun in this very tick; and whether it was, and came to a good end. */
    static final class Offer {
        final String way;
        final String plan;
        boolean begun;
        boolean done;

        Offer(final String way, final String plan) {
            this.way = way;
            this.plan = plan;
        }

        String way() {
            return way;
        }
    }

    private static final Map<String, By> KNOWN = new HashMap<>();
    /** The name of each type, which is asked for in every tick. */
    private static final Map<EntityType<?>, String> TYPES = new IdentityHashMap<>();
    /** What looks may take of one tick, in nanoseconds, by all creatures together: past that they go on in the next. A tenth of a tick, a placeholder. */
    static final long MOMENT = 5_000_000;
    /** Ticks one look may go on for; past that it was in vain. */
    private static final int LONGEST = 100;
    /** The server's tick that looks were last made in, what they took of it, how many they were, and how many in the tick before. */
    private static int tick = -1;
    private static long spent;
    private static int looks;
    private static int before;
    /** Types whose fault was told already: a script's would be told each tick. */
    private static final Set<String> TOLD = new HashSet<>();

    /** What looks have left of that tick's time, for whatever else looks about in it. */
    static long left(final int now) {
        return now == tick ? Math.max(0, MOMENT - spent) : MOMENT;
    }

    static void set(final String type, @Nullable final InstinctApi.Look look, @Nullable final InstinctApi.Move move) {
        TOLD.remove(type);
        if (look == null || move == null) KNOWN.remove(type);
        else KNOWN.put(type, new By(look, move));
    }

    private static String type(final Life life) {
        return TYPES.computeIfAbsent(life.mob.getType(), t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString());
    }

    /** Whether its state allows more than walking now, and someone knows how. */
    static boolean may(final Life life) {
        return life.held("ways") instanceof List<?> ways && ways.stream().anyMatch(w -> !"walk".equals(w)) && known(life);
    }

    /** Whether someone knows how its kind crosses. */
    static boolean known(final Life life) {
        return KNOWN.containsKey(type(life));
    }

    static boolean known(final ResourceLocation kind) {
        return KNOWN.containsKey(kind.toString());
    }

    /** Its way in each tick from now on, as fast as in the last: along the line it is sent, which may have been laid in this very tick. */
    private static Vec3 step(final Life life) {
        final Path path = life.mob.getNavigation().getPath();
        if (path == null || path.isDone()) return life.moved;
        final Vec3 line = path.getNextEntityPos(life.mob).subtract(life.mob.position()).multiply(1, 0, 1);
        return line.normalize().scale(life.overGround);
    }

    /**
     * Looks for a crossing from where it is, or goes on with the look it began: {@link Life#thinks} says whether that is done.
     *
     * @param only the one way to look for, or null for all that its state allows
     */
    @Nullable
    static Offer look(final Life life, final Vec3 to, final double clear, @Nullable final String only) {
        final Offer[] got = new Offer[1];
        final By by = KNOWN.get(type(life));
        if (by == null) return null;
        final boolean goesOn = life.thinks == life.age - 1;
        if (!goesOn) {
            life.asked++;
            life.thinksFrom = life.age;
        }
        life.halts = false;
        final int now = life.mob.level().getServer().getTickCount();
        if (now != tick) {
            before = now == tick + 1 ? looks : 0;
            looks = 0;
            spent = 0;
            tick = now;
        }
        // as many as looked in the last tick share this one, or the first would leave the others a single step; what one leaves is the next one's
        final int among = Math.max(1, before);
        final long until = MOMENT * Math.min(++looks, among) / among;
        final long from = System.nanoTime();
        try {
            by.look.look(life.mob, new InstinctApi.Ask() {
                @Override
                public double x() {
                    return to.x;
                }

                @Override
                public double y() {
                    return to.y;
                }

                @Override
                public double z() {
                    return to.z;
                }

                @Override
                public double clear() {
                    return clear;
                }

                @Override
                public double speed() {
                    return life.overGround;
                }

                @Override
                public double stepX() {
                    return step(life).x;
                }

                @Override
                public double stepZ() {
                    return step(life).z;
                }

                @Override
                public int paced() {
                    return life.age - life.pacedAt;
                }

                @Override
                public boolean allows(final String way) {
                    return (only == null || only.equals(way)) && life.held("ways") instanceof List<?> ways && ways.contains(way);
                }

                @Override
                public boolean offer(final String way, final String plan, final double x, final double y, final double z) {
                    // a way of its own leads out only where it may leave: it is called, say
                    if (!allows(way) || !life.inArea(new Vec3(x, y, z)) && (only == null || life.holdsIt() != null)) return false;
                    got[0] = new Offer(way, plan);
                    life.lands = new Vec3(x, y, z);
                    return true;
                }

                @Override
                public void halt() {
                    life.halts = true;
                }

                @Override
                public boolean goesOn() {
                    return goesOn;
                }

                @Override
                public boolean late() {
                    return spent + System.nanoTime() - from >= until;
                }

                @Override
                public void later(final boolean stand) {
                    if (life.age - life.thinksFrom < LONGEST) life.thinks = life.age;
                    life.stands = stand;
                }
            });
        } catch (final RuntimeException | LinkageError ex) {
            fault(life, "look for a crossing", ex);
            life.thinks = -999;
            return null;
        } finally {
            spent += System.nanoTime() - from;
        }
        return got[0];
    }

    private static void fault(final Life life, final String what, final Throwable ex) {
        if (TOLD.add(type(life))) LOG.error("Instinct: {} ({}) could not {}; told once", life.mob.getType(), life.mob.getStringUUID(), what, ex);
    }

    /** {@code cross}: takes what is on offer in the tick it begins, and moves from that tick on. */
    static final class Cross extends Tasks.Running implements InstinctApi.Leg {
        @Nullable private final Offer offer;
        @Nullable private final By by;
        private int tick;
        private String stage = "lead";
        private boolean over;
        @Nullable private Tasks.Ended ended;

        Cross(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
            offer = life.offer;
            by = KNOWN.get(type(life));
            life.offer = null;
            if (offer == null || by == null) {
                over = true;
                ended = Tasks.Ended.failed("nothing is on offer");
                return;
            }
            offer.begun = true;
            life.mob.getNavigation().stop();
            life.crosses(this);
            move();
        }

        private void move() {
            try {
                by.move.move(life.mob, this);
            } catch (final RuntimeException | LinkageError ex) {
                fault(life, "cross", ex);
                if (ended == null) ended = Tasks.Ended.failed("it went wrong: " + ex.getClass().getSimpleName());
            }
            tick++;
        }

        @Override
        Tasks.Ended tick() {
            if (ended == null) move();
            return ended;
        }

        @Override
        void stop() {
            if (!over) {
                over = true;
                move();
            }
            life.crosses(null);
        }

        @Override
        public String plan() {
            return offer == null ? "" : offer.plan;
        }

        @Override
        public int age() {
            return tick;
        }

        @Override
        public boolean over() {
            return over;
        }

        String stage() {
            return stage;
        }

        /** "leap", say; "" for one that had nothing to take. */
        String way() {
            return offer == null ? "" : offer.way;
        }

        @Override
        public void stage(final String next) {
            if (!STAGES.contains(next)) throw new IllegalArgumentException("a crossing has no stage " + next + ", only " + STAGES);
            stage = next;
        }

        @Override
        public void done(final String landed) {
            if (!landed.equals("hands") && !landed.equals("feet")) throw new IllegalArgumentException("it lands on its hands or its feet, not its " + landed);
            life.landed = landed;
            if (offer != null) offer.done = true;
            ended = Tasks.Ended.DONE;
        }

        @Override
        public void fail(final String why) {
            ended = Tasks.Ended.failed(why);
        }
    }
}
