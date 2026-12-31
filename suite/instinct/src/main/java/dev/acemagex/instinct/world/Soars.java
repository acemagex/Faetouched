package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.way.AirRoute;
import dev.acemagex.instinct.way.Soar;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The tasks that go somewhere, for one whose body file says that it flies: by its own way through the air, and nothing of the game's. */
abstract class Soars extends Tasks.Running {
    /** Its numbers where the body file has none. All placeholders. */
    private static final double OVER = 2;
    private static final double UP = 0.1;
    private static final double DOWN = 0.1;
    private static final double GATHER = 0.02;
    private static final int MOST = 4000;
    private static final double PRECISION = 0.75;
    /** What the game leaves of its motion in a tick, over the ground and up or down. */
    private static final double KEEPS = 0.91;
    private static final double KEEPS_UP = 0.98;
    /** Pushed by more than so many blocks a tick it does not steer. */
    private static final double PUSHED = 0.2;
    /** Blocks of its way that it must have before it over the ground to turn along it. */
    private static final double FACES = 0.3;
    /** Blocks ahead at which a corner counts, where its body file has no {@code steep}. */
    private static final double AHEAD = 8;

    private boolean waits;
    @Nullable private Soar soar;
    /** The file its way is by. */
    @Nullable private Tree.Body by;
    /** What it gave itself in the last tick: the rest of its motion is what pushed it. */
    private Vec3 given = Vec3.ZERO;
    String going = "looking";

    Soars(final Life life, final Tree.TaskSpec spec) {
        super(life, spec);
    }

    @Override
    void pause(final boolean on) {
        waits = on;
        stop();
        going = "looking";
    }

    @Override
    void stop() {
        if (soar != null) soar.stop();
        given = Vec3.ZERO;
    }

    final boolean waits() {
        return waits;
    }

    private Map<String, Double> numbers() {
        return life.grown.tree().body.fly == null ? Map.of() : life.grown.tree().body.fly;
    }

    final double over() {
        return numbers().getOrDefault("over", OVER);
    }

    /** A tick of its way to a point. */
    final Soar.Now flies(final Vec3 to, final double near, final double over, final boolean settles) {
        return flies(to, near, over, settles, 1);
    }

    /** @param share how much of its pace it goes at: with 0 it stays where it is, and knows its way */
    final Soar.Now flies(final Vec3 to, final double near, final double over, final boolean settles, final double share) {
        final Mob mob = life.mob;
        if (!mob.getNavigation().isDone()) mob.getNavigation().stop();
        final Tree.Body file = life.grown.tree().body;
        if (soar == null || by != file && !(file.way.equals(by.way) && file.fly.equals(by.fly))) {
            stop();
            soar = begins(file);
        }
        by = file;
        final double full = Math.max(1e-3, Collections.max(file.paces.values()));
        final Object held = life.held("pace");
        final double pace = held == null ? full : file.paces.getOrDefault(String.valueOf(held), full);
        final AABB box = mob.getBoundingBox();
        final Vec3 push = push();
        given = Vec3.ZERO;
        soar.tick(mob.getX(), mob.getY(), mob.getZ(), thousandths(box.getXsize()), thousandths(box.getYsize()), push.length() > PUSHED ? 0 : pace * share, pace > 0 ? pace : full, new Soar.Goal(to.x, to.y, to.z, near, over, settles, life.keepsTo()));
        going = soar.now().name().toLowerCase(Locale.ROOT);
        given = new Vec3(soar.x(), soar.y(), soar.z());
        if (soar.now() != Soar.Now.UNDER_WAY || given.lengthSqr() == 0) return soar.now();
        life.steered = life.age;
        // what is set before a creature moves is how far it goes in the tick: drag comes after
        mob.setDeltaMovement(given.add(push));
        life.aloft.flies();
        life.heading = given.horizontalDistance() < 1e-3 || flat() < FACES ? mob.getYRot() : Mth.approachDegrees(mob.getYRot(), (float) Math.toDegrees(Math.atan2(-given.x, given.z)), turn(file));
        return soar.now();
    }

    private Soar begins(final Tree.Body file) {
        final Map<String, Double> n = numbers();
        final double precision = file.way.getOrDefault("precision", PRECISION) * Settings.precision();
        return new Soar(new Soar.Wings(over(), n.getOrDefault("up", UP), n.getOrDefault("down", DOWN), n.getOrDefault("gather", GATHER), 1 + 2 * (1 - precision), n.getOrDefault("search", (double) MOST).intValue()), ask -> {
            life.looks++;
            final AABB box = life.mob.getBoundingBox();
            return life.finder.seek(life.level(), thousandths(box.getXsize()), thousandths(box.getYsize()), ask, life::far);
        });
    }

    private static double thousandths(final double size) {
        return Math.round(size * 1000) / 1000.0;
    }

    /** Degrees it turns in a tick: by its size, where its body file does not say. */
    private float turn(final Tree.Body file) {
        return file.way.getOrDefault("turn", (double) Mth.clamp(8 / life.mob.getBbWidth(), 3, 30)).floatValue();
    }

    /** Blocks over the ground to the next corner of its way. */
    private double flat() {
        final AirRoute route = soar.route();
        final double[] next = route.points().get(Math.min(soar.at(), route.points().size() - 1));
        return Math.hypot(next[0] - life.mob.getX(), next[2] - life.mob.getZ());
    }

    /** Its motion without what is left of its own. */
    private Vec3 push() {
        final Vec3 is = life.mob.getDeltaMovement();
        return new Vec3(rest(is.x, given.x * KEEPS), rest(is.y, given.y * KEEPS_UP) * Aloft.STAYS, rest(is.z, given.z * KEEPS));
    }

    /** Along one side: what it ran into took some of its own, and pushed it nowhere. */
    private static double rest(final double is, final double own) {
        return is - (own > 0 ? Mth.clamp(is, 0, own) : Mth.clamp(is, own, 0));
    }

    @Override
    @Nullable
    String going() {
        return waits ? null : going;
    }

    @Override
    @Nullable
    String ahead() {
        if (waits || soar == null || soar.now() != Soar.Now.UNDER_WAY) return null;
        final double[] steep = life.grown.tree().body.steep;
        final Vec3 at = life.mob.position();
        return soar.turns(at.x, at.y, at.z, steep == null ? AHEAD : steep[3]) ? "round" : "open";
    }

    /** {@code go_to}. */
    static final class Goes extends Soars {
        Goes(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        @Nullable
        Tasks.Ended tick() {
            if (waits()) return null;
            final Vec3 to = life.where(settings.get("to"));
            if (to == null || life.mob.isPassenger()) {
                stop();
                going = "idle";
                return null;
            }
            flies(to, life.number(settings.get("within"), 2), over(), false);
            return null;
        }
    }

    /** {@code float_ahead}: before somebody on the way to a place, never further ahead of them than so many blocks. One that is behind them comes up first. */
    static final class Leads extends Soars {
        /** Blocks short of the most over which it slows, so that before one who walks on it goes as fast as they do. A placeholder. */
        private static final double EASES = 2;
        private static final double NEAR = 0.5;

        Leads(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        @Nullable
        Tasks.Ended tick() {
            if (waits()) return null;
            final Vec3 to = life.where(settings.get("toward"));
            final LivingEntity them = life.whom(settings.get("of"));
            if (to == null || them == null || life.mob.isPassenger()) {
                stop();
                going = "idle";
                return null;
            }
            final double gap = Tasks.flat(life.mob, them.position());
            final boolean ahead = Tasks.flat(life.mob, to) < Math.hypot(to.x - them.getX(), to.z - them.getZ());
            flies(to, NEAR, over(), true, ahead ? Mth.clamp((life.number(settings.get("by"), 0) - gap) / EASES, 0, 1) : 1);
            return null;
        }
    }

    /** {@code wander} and {@code stroll}: to places near by, on and on or once. */
    static final class Wanders extends Soars {
        /** Spots drawn in one tick, and ticks it rests once none was any good, or no way led off. */
        private static final int TRIES = 10;
        private static final int RESTS = 20;
        /** Home is one place, maybe with no way to it. */
        private static final int HOME_RESTS = 200;
        /** The longest it is on its way to one spot. */
        private static final int LONGEST = 600;
        private static final double NEAR = 0.5;
        private final boolean once;
        private final Vec3 from;
        private final int began;
        @Nullable private Vec3 to;
        private double over;
        private boolean home;
        private int since;
        private boolean went;
        private int rests;

        Wanders(final Life life, final Tree.TaskSpec spec, final boolean once) {
            super(life, spec);
            this.once = once;
            this.from = life.mob.position();
            this.began = life.age;
        }

        /** As with one that walks, only {@code go_to} says how it goes. */
        @Override
        @Nullable
        String going() {
            return null;
        }

        @Override
        @Nullable
        String ahead() {
            return null;
        }

        @Override
        void stop() {
            super.stop();
            to = null;
        }

        @Override
        @Nullable
        Tasks.Ended tick() {
            if (waits() || life.mob.isPassenger()) return null;
            if (once && life.age - began >= LONGEST) return Tasks.Ended.DONE;
            if (to == null && (life.age < rests || !picks())) return null;
            final Soar.Now now = flies(to, home ? 1 : NEAR, over, !home);
            went |= now == Soar.Now.UNDER_WAY;
            if (now != Soar.Now.ARRIVED && now != Soar.Now.NO_WAY && life.age - since < LONGEST) return null;
            stop();
            if (!went) rests = life.age + (home ? HOME_RESTS : RESTS);
            return once && went ? Tasks.Ended.DONE : null;
        }

        /** Another spot at random, or home if it is outside its area. */
        private boolean picks() {
            final Mob mob = life.mob;
            since = life.age;
            went = false;
            over = over();
            final Vec3 back = life.homeward();
            home = back != null;
            if (home) {
                to = back;
                return true;
            }
            final Vec3 round = settings.get("round") == null ? from : life.where(settings.get("round"));
            for (int i = 0; i < TRIES && round != null; i++) {
                final double turn = mob.getRandom().nextDouble() * Math.PI * 2;
                final double far = life.number(settings.get("within"), 10) * Math.sqrt(mob.getRandom().nextDouble());
                final Vec3 at = new Vec3(round.x + Math.cos(turn) * far, mob.getY(), round.z + Math.sin(turn) * far);
                final ChunkPos in = new ChunkPos(BlockPos.containing(at));
                if (!life.level().hasChunk(in.x, in.z) || !life.inArea(at)) continue;
                over *= 1 + mob.getRandom().nextDouble(); // not always as high
                to = at;
                return true;
            }
            rests = life.age + RESTS;
            return false;
        }
    }
}
