package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.way.Line;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/** Creatures that another calls in (docs/in-the-game.md, "Calling others in"): where they come, and when they go again. */
final class Summons {
    /** Ways looked along for places, all round whoever calls. Placeholders, both. */
    static final int WAYS = 16;
    /** Blocks from which a player may see one come or go. */
    private static final double SEES = 64;

    private Summons() {
    }

    /**
     * {@code summon}: those it calls in come up one after another, each where it could walk straight to whoever called it, out of
     * every player's sight if there is such a place. In one tick one way is looked along and one creature made: a call that did
     * all its work at once would hold the server up.
     */
    static final class Summon extends Tasks.Running {
        /** @param off blocks to the nearest player */
        private record Place(Vec3 at, boolean seen, double off) {
        }

        private static final Comparator<Place> BEST = Comparator.comparing(Place::seen).thenComparing(Comparator.comparingDouble(Place::off).reversed());

        private final EntityType<?> kind;
        private final List<Place> places = new ArrayList<>();
        /** The way it looks along first, in turns: not the same each time. */
        private final double first;
        private int looked;
        private int came;
        private int due;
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
            if (looked < WAYS) look();
            if (life.age < due) return null;
            final Place to = places.stream().min(BEST).orElse(null);
            if (to == null) return looked < WAYS ? null : Tasks.Ended.DONE;
            places.remove(to);
            if (comes(next, to.at())) {
                next = null;
                came++;
                places.add(new Place(to.at(), true, 0)); // where there is only one way they come along it one behind the other
                due = life.age + (int) life.number(settings.get("every"), 10);
            }
            return null;
        }

        /** Along one more way: the farthest it could walk straight from whoever calls, and so back to them. */
        private void look() {
            life.probes++;
            final double turn = (first + 5.0 * looked++ / WAYS) * Math.PI * 2;
            final double x = Math.cos(turn);
            final double z = Math.sin(turn);
            final Vec3 from = life.mob.position();
            next.moveTo(from.x, from.y, from.z, 0, 0);
            final Line.Seen seen = new Ground(next).look(x, z, life.number(settings.get("within"), 16), Line.Steep.NEVER);
            if (seen.far() < life.number(settings.get("near"), 8)) return;
            final Vec3 at = new Vec3(from.x + x * seen.far(), seen.y(), from.z + z * seen.far());
            if (clear(at)) places.add(new Place(at, seen(life.level(), at.add(0, next.getBbHeight() / 2, 0)), off(at)));
        }

        /** Whether no player is too near to that place. */
        private boolean clear(final Vec3 at) {
            return off(at) >= life.number(settings.get("clear_of"), 8);
        }

        private double off(final Vec3 at) {
            return life.level().players().stream().filter(p -> !p.isSpectator()).mapToDouble(p -> Math.sqrt(p.distanceToSqr(at))).min().orElse(999);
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
            return life.member.takes(one, (int) life.number(settings.get("leave_after"), 600));
        }

        @Override
        void stop() {
            next = null;
        }
    }

    /**
     * Whether one that was called in has nothing left to stay for: whoever called it is dead or gone, and it has hunted nobody
     * for as long as it was to stay. Where a player would see it go it stays as long again.
     */
    static boolean over(final Life life, final boolean hunts, final int ticks) {
        final Kept k = life.kept;
        k.idle = hunts || life.someone(k.summoner.toString()) != null ? 0 : k.idle + ticks;
        return k.idle > 0 && k.idle >= k.stays && (k.idle >= 2 * k.stays || !seen(life.level(), life.mob.getBoundingBox().getCenter()));
    }

    /** Whether a player looks that way with nothing between. */
    private static boolean seen(final ServerLevel level, final Vec3 at) {
        for (final ServerPlayer p : level.players()) {
            final Vec3 eye = p.getEyePosition();
            final Vec3 to = at.subtract(eye);
            if (p.isSpectator() || to.lengthSqr() > SEES * SEES || to.dot(p.getViewVector(1)) < 0) continue;
            if (level.clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }
}
