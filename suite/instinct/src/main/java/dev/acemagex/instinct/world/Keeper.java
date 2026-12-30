package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Puts a guardian into the world by its record ({@link Guarded}) whenever its land is there and it is not: where it last stood well,
 * whole again. A copy of it that was saved with the land is thrown away as it is read ({@link Minds}), so whatever a crash leaves
 * behind, there is one of it, and none once it is beaten. While it can stand nowhere it is not there, and its land is open.
 */
final class Keeper {
    private static final Logger LOG = LogUtils.getLogger();
    /** Ticks between two looks at each guardian. */
    private static final int SELDOM = 20;
    /** Ticks without a good place under its feet after which it is asked whether there is any, and between two such questions. Placeholders. */
    static final int LOST = 200;
    static final int AGAIN = 200;
    /** Places looked at in a tick. */
    private static final int PLACES = 40;
    /** What does not come back with it. */
    private static final String[] LEFT = {"Passengers", "Motion", "Fire", "active_effects", "leash", "HurtTime", "DeathTime"};

    private final Minds minds;
    /** The longest that one look for a place has taken in a tick, in ns, for a row to tell. */
    long most;

    Keeper(final Minds minds) {
        this.minds = minds;
    }

    void tick(final ServerLevel level, final Guardians here, final int now) {
        for (final Guarded g : here.all()) {
            if (g.seek == null && (now < g.again || Math.floorMod(now + g.guardian.hashCode(), SELDOM) != 0)) continue;
            if (g.mob != null && !g.mob.isRemoved()) watch(level, here, g, now);
            else back(level, here, g, now);
        }
    }

    /** One that has not stood well for long, in deep water say: if there is no place left for it, it goes until there is. */
    private void watch(final ServerLevel level, final Guardians here, final Guarded g, final int now) {
        final Life life = minds.of(g.mob);
        if (life == null || !life.astray(LOST)) {
            g.seek = null;
            return;
        }
        if (g.seek == null) g.seek = new Stands(life);
        if (!seeks(g, now)) return;
        final Stands done = g.seek;
        g.seek = null;
        if (done.found != null || !done.homeKnown()) return;
        g.mob.discard();
        opens(level, here, g, "it can stand nowhere in it");
    }

    private void back(final ServerLevel level, final Guardians here, final Guarded g, final int now) {
        if (g.seek == null) {
            final Vec3 at = g.stood != null ? g.stood : g.home;
            if (!level.isPositionEntityTicking(BlockPos.containing(at))) return;
            final Mob mob = make(level, g, at);
            if (mob == null) {
                g.again = now + AGAIN;
                opens(level, here, g, "there is no such creature now");
                return;
            }
            g.seek = new Stands(mob, minds.trees.of(mob.getType()).tree(), g::holds, g.home, g.stood);
        }
        if (!seeks(g, now)) return;
        final Stands done = g.seek;
        g.seek = null;
        if (done.found != null) comes(level, here, g, done.mob, done.found);
        else if (done.homeKnown()) opens(level, here, g, "it can stand nowhere in it");
    }

    /** Looks on for a place; true once it is done, and then it is a while until the next time. */
    private boolean seeks(final Guarded g, final int now) {
        final long from = System.nanoTime();
        final boolean done = g.seek.seek(PLACES);
        most = Math.max(most, System.nanoTime() - from);
        if (done) g.again = now + AGAIN;
        return done;
    }

    /** The creature as it was last seen, not in the world yet; null if none can be made, or if it would be gone at once in a peaceful world. */
    @Nullable
    private Mob make(final ServerLevel level, final Guarded g, final Vec3 at) {
        final EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(g.type).orElse(null);
        if (type == null || minds.trees.of(type) == null || !(type.create(level) instanceof Mob made)) return null;
        if (level.getDifficulty() == Difficulty.PEACEFUL && made instanceof Enemy) return null;
        Mob mob = made;
        if (g.body != null) {
            try {
                mob.load(g.body);
            } catch (final RuntimeException e) {
                LOG.error("Instinct: the guardian {} of {} comes back as a new one, for it can't be read: {}", g.guardian, g.say(), g.body, e);
                mob = (Mob) type.create(level);
            }
        } else {
            begins(level, mob, at);
        }
        mob.setUUID(g.guardian);
        mob.moveTo(at.x, at.y, at.z, mob.getYRot(), 0);
        return mob;
    }

    /** One that never was: as the game makes any creature that appears. Nobody else is asked, so no ward keeps it away. */
    @SuppressWarnings({"deprecation", "OverrideOnly"})
    private static void begins(final ServerLevel level, final Mob mob, final Vec3 at) {
        mob.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.STRUCTURE, null);
    }

    private void comes(final ServerLevel level, final Guardians here, final Guarded g, final Mob mob, final Vec3 to) {
        minds.fresh(mob, g.home, to);
        mob.moveTo(to.x, to.y, to.z, mob.getYRot(), 0);
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) {
            LOG.warn("Instinct: the guardian {} of {} could not be put back; it is tried again", g.guardian, g.say());
            return;
        }
        g.mob = mob;
        g.stood = to;
        if (g.open) LOG.info("Instinct: the guardian {} is back, and guards {} again", g.guardian, g.say());
        g.open = false;
        here.setDirty();
    }

    private void opens(final ServerLevel level, final Guardians here, final Guarded g, final String why) {
        if (g.open) return;
        g.open = true;
        here.setDirty();
        LOG.warn("Instinct: {} ({}) lies open until its guardian can be there again: {}", g.say(), g.guardian, why);
        minds.lock.tells(level, g, "instinct.guardian.open");
    }

    /** It has left the world, or is only out of sight. */
    static void left(final Guardians here, final Guarded g) {
        seen(here, g);
        g.seek = null;
        if (g.mob.isRemoved()) g.mob = null;
    }

    /** What the creature is now goes into its record. */
    static void seen(final Guardians here, final Guarded g) {
        if (g.mob == null) return;
        final CompoundTag is = g.mob.saveWithoutId(new CompoundTag());
        for (final String s : LEFT) is.remove(s);
        g.body = is;
        here.setDirty();
    }
}
