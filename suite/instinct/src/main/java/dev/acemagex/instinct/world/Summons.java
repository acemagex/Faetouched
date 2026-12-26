package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.way.Cover;
import dev.acemagex.instinct.way.Line;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/** Creatures that another calls in (docs/groups.md, "Calling others in"): where they come, and when they go again. */
final class Summons {
    /** Ways looked along for places, all round whoever calls. Placeholders, all three. */
    static final int WAYS = 16;
    /** Ticks between two looks at whether one that was called in may go. */
    private static final int SEEKS = 20;
    /** Ticks it waits for a place that no player sees, for each that is to come. */
    private static final int WAITS = 20;
    /** Places asked in one look for one to run off to, and how far aside of straight away from a player each may lie more than the one before, in degrees. */
    private static final int TRIES = 8;
    private static final int ASIDE = 12;
    /** Blocks above or below it at which it may lie. */
    private static final int HEIGHTS = 16;

    private Summons() {
    }

    /**
     * {@code summon}: those it calls in come up one after another, each where it could walk straight to whoever called it, and
     * never in a player's sight: in the open that may be behind the body of whoever calls, and where nothing hides them fewer
     * come. In one tick one way is looked along and one creature made: a call that did all its work at once would hold the server up.
     */
    static final class Summon extends Tasks.Running {
        /**
         * @param x and z: the way it lies along, a vector of length 1
         * @param far blocks from whoever calls
         * @param again whether one came up along the same way before
         */
        private record Place(Vec3 at, double x, double z, double far, boolean again) {
        }

        private final EntityType<?> kind;
        private final List<Place> places = new ArrayList<>();
        /** The way it looks along first, in turns: not the same each time. */
        private final double first;
        private int looked;
        private int came;
        private int due;
        /** Ticks since the next one could have come, had it had a place. */
        private int waited;
        /** Behind which of its legs it looks next, and how far there was room when it last looked there. */
        private int side = 1;
        private double reach = Double.MAX_VALUE;
        /** Where one has just come up, or could not: the next may come along the same way, a little nearer. */
        @Nullable private Place last;
        /** One that is not in the world yet, by whose size and steps the ways are looked along. The next to come. */
        @Nullable private Mob next;

        Summon(final Life life, final Tree.TaskSpec spec) {
            super(life, spec);
            kind = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(String.valueOf(settings.get("kind"))));
            first = life.mob.getRandom().nextDouble();
            due = life.age + (int) life.number(settings.get("after"), 20);
        }

        @Override
        Tasks.Ended tick() {
            if (life.member == null || !life.member.leads(kind)) return Tasks.Ended.DONE;
            if (came >= life.number(settings.get("many"), 1) || life.member.helpers() >= life.number(settings.get("most"), 8)) return Tasks.Ended.DONE;
            if (next == null) next = kind.create(life.level()) instanceof Mob m ? m : null;
            if (next == null) return Tasks.Ended.DONE;
            final boolean looks = last != null || looked < WAYS;
            if (last != null) {
                look(last.x(), last.z(), last.far() - apart(), true);
                last = null;
            } else if (looked < WAYS) {
                final double turn = (first + 5.0 * looked++ / WAYS) * Math.PI * 2;
                look(Math.cos(turn), Math.sin(turn), life.number(settings.get("within"), 16), false);
            }
            if (life.age < due) return null;
            Place to = hidden();
            if (to == null && looks) return null; // the next way may hide it
            if (to == null) {
                if (waited++ >= WAITS) return Tasks.Ended.DONE;
                to = behind();
                if (to == null) return null;
            }
            places.remove(to);
            last = to;
            if (comes(next, to.at())) {
                next = null;
                came++;
                waited = 0;
                reach = Double.MAX_VALUE;
                due = life.age + (int) life.number(settings.get("every"), 10);
            }
            return null;
        }

        /**
         * The best place that no player sees now; they may have turned round since it was found. First of all one no farther from a
         * player than whoever calls, or they would come up behind it and be late for its hunt; then one along whose way nobody
         * came yet. Of those no farther the farthest, so that nobody has them at their heels at once; of the others the nearest.
         */
        @Nullable
        private Place hidden() {
            final double own = off(life.mob.position());
            places.sort(Comparator.comparing((Place p) -> off(p.at()) > own).thenComparing(Place::again).thenComparingDouble(p -> off(p.at()) > own ? off(p.at()) : -off(p.at())));
            for (final Place p : places) if (unseen(p.at())) return p;
            return null;
        }

        /**
         * With every place in sight: one behind whoever calls, as the nearest player who sees it does now, if its body hides whoever
         * comes there; one on two legs has a leg to the left and one to the right, looked behind in turns. No farther than those
         * still to come need to stand one before the other.
         */
        @Nullable
        private Place behind() {
            final ServerPlayer from = nearest(life.level(), life.mob.position(), p -> sees(p, life.mob, life.mob.position()));
            if (from == null) return null; // whoever sees those places sees them past it
            side = -side;
            final double left = life.number(settings.get("many"), 1) - came;
            final double far = Math.min(reach, Math.min(life.number(settings.get("within"), 16), life.number(settings.get("near"), 8) + left * apart()));
            final double[] way = Cover.behind(from.getX(), from.getZ(), body(), far, side);
            final double most = Math.hypot(way[0], way[1]);
            final int had = places.size();
            look(way[0] / most, way[1] / most, most, false);
            if (places.size() == had) return null;
            final Place to = places.removeLast(); // looked for anew in the next tick: until then they may have moved
            reach = to.far();
            return unseen(to.at()) ? to : null;
        }

        /** Blocks between two that come along one way. */
        private double apart() {
            return Math.max(1, 2 * next.getBbWidth());
        }

        private boolean unseen(final Vec3 at) {
            return life.level().players().stream().noneMatch(p -> sees(p, next, at) && !covers(p.getEyePosition(), at));
        }

        /** Whether the body of whoever calls hides the next one from there; it comes up facing it, and so shows its front alone. */
        private boolean covers(final Vec3 eye, final Vec3 at) {
            return Cover.hides(eye.x, eye.y, eye.z, body(), at.x, at.y, at.z, life.member.front(next).to(), next.getBbHeight());
        }

        private Cover.Body body() {
            final Mob m = life.mob;
            return new Cover.Body(m.getX(), m.getY(), m.getZ(), m.getBbHeight(), m.yBodyRot, life.member.front(m));
        }

        /** Along one way, so many blocks at the most: the farthest it could walk straight from whoever calls, and so back to them. */
        private void look(final double x, final double z, final double most, final boolean again) {
            final double near = life.number(settings.get("near"), 8);
            if (most < near) return;
            life.probes++;
            final Vec3 from = life.mob.position();
            next.moveTo(from.x, from.y, from.z, 0, 0);
            final Line.Seen seen = new Ground(next).look(x, z, most, Line.Steep.NEVER);
            if (seen.far() < near) return;
            final Vec3 at = new Vec3(from.x + x * seen.far(), seen.y(), from.z + z * seen.far());
            if (clear(at)) places.add(new Place(at, x, z, seen.far(), again));
        }

        /** Whether no player is too near to that place. */
        private boolean clear(final Vec3 at) {
            return off(at) >= life.number(settings.get("clear_of"), 8);
        }

        private double off(final Vec3 at) {
            return Summons.off(life.level(), at);
        }

        /** Puts it there, if the place is still free. */
        private boolean comes(final Mob one, final Vec3 at) {
            final Vec3 to = life.mob.position();
            final float yaw = (float) (Math.toDegrees(Math.atan2(to.z - at.z, to.x - at.x)) - 90);
            one.moveTo(at.x, at.y, at.z, yaw, 0);
            one.setYBodyRot(yaw);
            one.setYHeadRot(yaw);
            if (!clear(at) || !new Ground(one).room(at.x, at.y, at.z) || !life.level().isUnobstructed(one)) return false;
            one.setPersistenceRequired(); // when it goes is said here
            EventHooks.finalizeMobSpawn(one, life.level(), life.level().getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            return life.member.takes(one, (int) life.number(settings.get("leave_after"), 200), life.number(settings.get("leave_beyond"), 24), (int) life.number(settings.get("leave_most"), 400));
        }

        @Override
        void stop() {
            next = null;
        }
    }

    /**
     * After a creature's tick: one that was called in runs off once the hunt is over, and is gone where nobody sees it. It is
     * asked itself and not its group, for it has none while creatures hunt each for itself. One that is a player's stays for good.
     */
    static void go(final Life life, final Minds minds) {
        final Mob mob = life.mob;
        final Kept k = life.kept;
        if (k.summoner == null || mob.tickCount % SEEKS != 0 || !mob.isAlive()) return;
        if (owned(mob)) {
            k.summoner = null;
            k.leaves = false;
        } else if (!k.leaves) {
            k.leaves = over(life, minds.of(life.someone(String.valueOf(k.summoner))));
        } else {
            k.ran += SEEKS;
            final boolean seen = life.level().players().stream().anyMatch(p -> sees(p, mob, mob.position()));
            if (k.ran < k.most && (seen || off(life.level(), mob.position()) < k.beyond)) return;
            if (seen) mob.level().broadcastEntityEvent(mob, EntityEvent.POOF);
            mob.discard();
        }
    }

    /** Whether a player named it or leads it by a rope: then it is theirs. A rope counts as soon as it is read from the disk, before it is tied again. */
    static boolean owned(final Mob mob) {
        return mob.hasCustomName() || mob.mayBeLeashed();
    }

    /**
     * Whether the hunt that one was called to is over: neither it nor whoever called it has hunted anybody for as long as it was to stay.
     *
     * @param caller null once they are dead or gone, and then only its own hunt counts
     */
    private static boolean over(final Life life, @Nullable final Life caller) {
        if (caller != null && caller.sinceHunted() < life.kept.stays) return false;
        return Math.min(life.age, life.sinceHunted()) >= life.kept.stays;
    }

    /**
     * The fact {@code way_off}: a place so many blocks from it, away from the nearest player, where it has room to stand. It
     * keeps to the one it had until it is nearly there, or finds no way, or a player has come nearer to that place than to it.
     */
    @Nullable
    static Object wayOff(final Life life, final double within, @Nullable final Object before) {
        final Mob mob = life.mob;
        final Vec3 here = mob.position();
        final boolean lost = life.strayed();
        if (before != null && !lost) {
            final Vec3 at = Life.at(String.valueOf(before));
            if (Tasks.flat(mob, at) > within / 3 && off(life.level(), at) >= off(life.level(), here)) return before;
        }
        final ServerPlayer from = nearest(life.level(), here, p -> true);
        final double away = from == null ? Math.toRadians(mob.getYRot() + 90) : Math.atan2(here.z - from.getZ(), here.x - from.getX());
        final Ground land = new Ground(mob);
        for (int i = 1; i <= TRIES; i++) {
            final double turn = away + Math.toRadians((mob.getRandom().nextDouble() * 2 - 1) * ASIDE * (lost ? TRIES : i));
            final double x = here.x + Math.cos(turn) * within;
            final double z = here.z + Math.sin(turn) * within;
            final double y = floor(life.level(), land, x, here.y, z);
            if (Double.isNaN(y)) continue;
            life.sent();
            return Life.place(new Vec3(x, y, z));
        }
        return null;
    }

    /** Where it could stand there: near its own height, else on the ground under the sky; not a number where it could not. */
    private static double floor(final ServerLevel level, final Ground land, final double x, final double y, final double z) {
        final double near = land.ground(x, y, z, 1.2, 4.5);
        if (!Double.isNaN(near) && land.room(x, near, z)) return near;
        final int bx = Mth.floor(x);
        final int bz = Mth.floor(z);
        if (!Ground.ready(level, bx >> 4, bz >> 4)) return Double.NaN;
        final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        if (Math.abs(top - y) > HEIGHTS) return Double.NaN;
        final double open = land.ground(x, top, z, 0.5, 1);
        return !Double.isNaN(open) && land.room(x, open, z) ? open : Double.NaN;
    }

    /** The nearest of these players who is not merely watching. */
    @Nullable
    private static ServerPlayer nearest(final ServerLevel level, final Vec3 at, final Predicate<ServerPlayer> of) {
        return level.players().stream().filter(p -> !p.isSpectator() && of.test(p)).min(Comparator.comparingDouble(p -> p.distanceToSqr(at))).orElse(null);
    }

    /** Blocks from a place to them; 999 with none. */
    private static double off(final ServerLevel level, final Vec3 at) {
        final ServerPlayer p = nearest(level, at, q -> true);
        return p == null ? 999 : Math.sqrt(p.distanceToSqr(at));
    }

    /**
     * Whether they see any of one that stands there: its middle, or either end of it at its feet or its back. A beast is about
     * twice as long as its box is wide, so a trunk that hides its middle may leave both ends in view.
     */
    static boolean sees(final ServerPlayer p, final Mob one, final Vec3 at) {
        final double sent = p.serverLevel().getServer().getScaledTrackingDistance(one.getType().clientTrackingRange() * 16); // blocks off that it is shown to them at all
        if (p.isSpectator() || p.position().subtract(at).horizontalDistanceSqr() > sent * sent) return false;
        final double high = one.getBbHeight();
        if (sees(p, at.add(0, high / 2, 0))) return true;
        final Vec3 end = new Vec3(p.getZ() - at.z, 0, at.x - p.getX()).normalize().scale(one.getBbWidth());
        return sees(p, at.add(end).add(0, high, 0)) || sees(p, at.subtract(end).add(0, high, 0)) || sees(p, at.add(end).add(0, 0.1, 0)) || sees(p, at.subtract(end).add(0, 0.1, 0));
    }

    /** Whether they look that way with no block between. */
    private static boolean sees(final ServerPlayer p, final Vec3 at) {
        final Vec3 eye = p.getEyePosition();
        if (at.subtract(eye).dot(p.getViewVector(1)) < 0) return false;
        return p.level().clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }
}
