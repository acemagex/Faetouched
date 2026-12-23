package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** How each task of the shelf is done in the world. */
final class Tasks {
    private Tasks() {
    }

    /** How a task ended: done, or failed and why. */
    record Ended(boolean done, String why) {
        static final Ended DONE = new Ended(true, null);

        static Ended failed(final String why) {
            return new Ended(false, why);
        }
    }

    /** A task of an active state while it runs. Made as its state begins; ticked before the mind thinks. */
    abstract static class Running {
        final Life life;
        final Json.Obj settings;

        Running(final Life life, final Tree.TaskSpec spec) {
            this.life = life;
            this.settings = spec.settings;
        }

        /** One tick of it; null while it goes on. */
        @Nullable
        abstract Ended tick();

        /** A state that commits lies inside its own: it waits, and goes on after. */
        void pause(final boolean on) {
        }

        /** Its state is over, however it ended. */
        void stop() {
        }

        /** What way-finding answers, for a task that goes somewhere; else null. */
        @Nullable
        String going() {
            return null;
        }
    }

    private static final Map<String, BiFunction<Life, Tree.TaskSpec, Running>> KNOWN = new HashMap<>();

    static {
        KNOWN.put("go_to", GoTo::new);
        KNOWN.put("wander", (l, s) -> new Wander(l, s, false));
        KNOWN.put("stroll", (l, s) -> new Wander(l, s, true));
        KNOWN.put("face", Face::new);
    }

    static boolean known(final String type) {
        return KNOWN.containsKey(type);
    }

    /** A task of the test creatures' own, which only does this each tick. */
    static void forTests(final String type, final Consumer<Life> what) {
        KNOWN.put(type, (l, s) -> new Running(l, s) {
            @Override
            Ended tick() {
                what.accept(life);
                return null;
            }
        });
    }

    static Running begin(final Life life, final Tree.TaskSpec spec) {
        return KNOWN.get(spec.type).apply(life, spec);
    }

    static double flat(final Mob mob, final Vec3 to) {
        final double x = to.x - mob.getX();
        final double z = to.z - mob.getZ();
        return Math.sqrt(x * x + z * z);
    }

    /** {@code go_to}: by the game's own way-finding, looked at again as its goal moves. */
    private static final class GoTo extends Running {
        private static final int AGAIN = 10;
        private static final int NO_WAY_AGAIN = 20;
        /** Blocks further than asked that still count as there, for one that is there or can come no nearer. */
        private static final double NEAR = 1;
        private String going = "looking";
        private int looked = -NO_WAY_AGAIN;
        /** The way leads only to the nearest place it can get to. */
        private boolean partly;
        /** Where it stood, and where its goal was, when it last looked. */
        private Vec3 stood = Vec3.ZERO;
        private Vec3 aim = Vec3.ZERO;
        private boolean waits;

        GoTo(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        String going() {
            return waits ? null : going;
        }

        @Override
        void pause(final boolean on) {
            waits = on;
            if (on) life.mob.getNavigation().stop();
            else looked = -NO_WAY_AGAIN;
        }

        @Override
        void stop() {
            life.mob.getNavigation().stop();
        }

        @Override
        Ended tick() {
            if (waits) return null;
            final Mob mob = life.mob;
            final var way = mob.getNavigation();
            final Vec3 to = life.where(settings.get("to"));
            if (to == null) {
                way.stop();
                going = "idle";
                return null;
            }
            final double within = life.number(settings.get("within"), 2);
            // near enough on the level: there. Over or under it, only once no way leads nearer
            final double off = flat(mob, to);
            final boolean level = Math.abs(to.y - mob.getY()) < 2;
            if (off <= within + (going.equals("arrived") ? NEAR : 0) && (level || (way.isDone() && !going.equals("looking")))) {
                way.stop();
                going = "arrived";
                return null;
            }
            if (going.equals("arrived")) going = "looking";
            final int since = life.age - looked;
            // its way is at an end and it is not there: it came as near as it can, or something holds it where it stands
            if (since >= 2 && way.isDone() && going.equals("under_way") && to.distanceTo(aim) < 0.5 && (partly || mob.position().distanceTo(stood) < 0.5)) {
                going = !partly && level && off <= within + NEAR ? "arrived" : "no_way";
                looked = life.age - 1;
                return null;
            }
            if (since < (going.equals("no_way") || partly && !way.isDone() ? NO_WAY_AGAIN : way.isDone() ? 2 : AGAIN)) return null;
            if (!mob.onGround() && !mob.isInLiquid()) return null; // the game finds no way from the air
            looked = life.age;
            life.looks++;
            stood = mob.position();
            aim = to;
            // where nothing leads there, the game gives a way to the nearest place instead
            final Path path = way.createPath(BlockPos.containing(to), Math.max(0, (int) within - 1));
            partly = path != null && !path.canReach();
            if (path == null || partly && (path.getEndNode() == null || Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).distanceTo(to) > stood.distanceTo(to) - 1)) {
                way.stop();
                going = "no_way";
                return null;
            }
            going = way.moveTo(path, 1.0) ? "under_way" : partly ? "no_way" : "arrived";
            return null;
        }
    }

    /** {@code wander} and {@code stroll}: to places near by, on and on or once. */
    private static final class Wander extends Running {
        private static final int TRIES = 10;
        private static final int LONGEST = 600;
        private static final int AGAIN = 20;
        private final boolean once;
        private final Vec3 from;
        private final int began;
        private int tried = -AGAIN;
        private boolean goes;
        private boolean waits;

        Wander(final Life life, final Tree.TaskSpec spec, final boolean once) {
            super(life, spec);
            this.once = once;
            this.from = life.mob.position();
            this.began = life.age;
        }

        @Override
        void pause(final boolean on) {
            waits = on;
            if (on) stop();
        }

        @Override
        void stop() {
            life.mob.getNavigation().stop();
            goes = false;
        }

        @Override
        Ended tick() {
            if (waits) return null;
            final boolean there = life.mob.getNavigation().isDone();
            if (once && (goes && there || life.age - began >= LONGEST)) return Ended.DONE;
            if (!there || life.age - tried < AGAIN) return null;
            tried = life.age;
            final Vec3 round = settings.get("round") == null ? from : life.where(settings.get("round"));
            goes = round != null && pick(round, life.number(settings.get("within"), 10));
            return null;
        }

        private boolean pick(final Vec3 round, final double within) {
            final Mob mob = life.mob;
            for (int i = 0; i < TRIES; i++) {
                final double turn = mob.getRandom().nextDouble() * Math.PI * 2;
                final double far = within * Math.sqrt(mob.getRandom().nextDouble());
                final BlockPos at = BlockPos.containing(round.x + Math.cos(turn) * far, mob.getY(), round.z + Math.sin(turn) * far);
                if (!mob.level().isLoaded(at)) continue;
                final Path path = mob.getNavigation().createPath(at, 1);
                if (path != null && path.getNodeCount() > 1 && within >= flat(path.getTarget(), round) && mob.getNavigation().moveTo(path, 1.0)) return true;
            }
            return false;
        }

        private static double flat(final BlockPos at, final Vec3 round) {
            return Math.hypot(at.getX() + 0.5 - round.x, at.getZ() + 0.5 - round.z) - 1;
        }
    }

    /** {@code face}: turns on the spot, as fast as its size allows. */
    private static final class Face extends Running {
        private boolean waits;

        Face(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
        }

        @Override
        void pause(final boolean on) {
            waits = on;
        }

        @Override
        Ended tick() {
            final Vec3 to = waits ? null : life.where(settings.get("to"));
            if (to == null) return null;
            final Mob mob = life.mob;
            final float want = (float) (Math.toDegrees(Mth.atan2(to.z - mob.getZ(), to.x - mob.getX())) - 90);
            final float turned = Mth.approachDegrees(mob.getYRot(), want, turn(mob));
            mob.setYRot(turned);
            mob.setYBodyRot(turned);
            mob.setYHeadRot(turned);
            mob.getLookControl().setLookAt(to.x, to.y + 1.5, to.z);
            return null;
        }
    }

    /** The most degrees a body of its width turns in a tick: 4 at two blocks wide, 13 at a zombie's. A placeholder. */
    static float turn(final Mob mob) {
        return Mth.clamp(8f / mob.getBbWidth(), 3f, 30f);
    }
}
