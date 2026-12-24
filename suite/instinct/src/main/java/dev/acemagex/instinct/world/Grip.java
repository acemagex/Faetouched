package dev.acemagex.instinct.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Whom a creature holds in its hand. They sit on a seat that nobody sees, and the seat rides the creature: so everyone sees them
 * go with it, and it still moves by itself, for the game and some mods let whoever rides a creature first steer it. Where the hand
 * is, the creature's own {@code positionRider} says. They cannot climb down, and are let go however the hold ends.
 */
final class Grip {
    /** Ticks for which one who was thrown is watched for a wall. */
    private static final int FLIGHT = 40;
    /** Blocks a tick they must have gone, and the share of it that is left, for a stop to be a blow. */
    private static final double FAST = 0.5;
    private static final double LEFT = 0.3;
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.91;
    /** Blocks above a wall's foot at which it aims, and the steepest it throws, in blocks a tick. */
    private static final double AIM = 1.2;
    private static final double STEEP = 0.6;
    /** What it gives a throw that is aimed at nothing. */
    private static final double LOFT = 0.18;
    /** For the look at walls round it: ways, the nearest it wants one, and how many it tries to walk to. */
    private static final int WAYS = 48;
    private static final double NEAREST = 3;
    private static final int TRIED = 6;

    /** How far above their feet a seat is, and what marks one as ours. */
    private static final double SEAT = 0.6;
    private static final String MARK = "instinct_hand";

    private final Life life;
    @Nullable private LivingEntity who;
    @Nullable private Entity seat;
    private float dealt;
    @Nullable private Flight flight;

    /** One who was thrown. */
    private static final class Flight {
        final LivingEntity who;
        final Vec3 way;
        final float damage;
        Vec3 last;
        double went;
        int age;

        Flight(final LivingEntity who, final Vec3 way, final float damage) {
            this.who = who;
            this.way = way;
            this.damage = damage;
            last = who.position();
        }
    }

    Grip(final Life life) {
        this.life = life;
    }

    @Nullable
    LivingEntity who() {
        return who;
    }

    void take(@Nullable final LivingEntity e) {
        if (e == who) return;
        letGo();
        if (e == null || e == life.mob || !e.isAlive() || e.hasPassenger(life.mob)) return;
        if (e.isPassenger()) e.stopRiding();
        final Entity s = EntityType.ITEM_DISPLAY.create(life.mob.level());
        if (s == null) return;
        s.addTag(MARK);
        s.moveTo(e.getX(), e.getY() + SEAT, e.getZ());
        seat = s;
        if (life.mob.level().addFreshEntity(s) && s.startRiding(life.mob, true) && e.startRiding(s, true)) who = e;
        else drop();
        dealt = 0;
    }

    /** Why it cannot hold on, or null. */
    @Nullable
    String lost() {
        if (who == null) return "it holds nobody";
        final String why = who.isRemoved() || !who.isAlive() ? "they are gone" : seat == null || who.getVehicle() != seat || seat.getVehicle() != life.mob ? "they got away" : who instanceof ServerPlayer p && !Senses.fair(p) ? "they cannot be hurt any more" : null;
        if (why != null) letGo();
        return why;
    }

    /** Sets them down where they are, or beside its feet where there is no room for them. */
    void letGo() {
        final LivingEntity e = who;
        final boolean sat = e != null && e.getVehicle() == seat;
        who = null;
        if (!sat) {
            drop();
            return;
        }
        final Vec3 at = e.position();
        e.stopRiding();
        drop();
        if (e.isRemoved() || !e.isAlive()) return;
        final Vec3 to = e.level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at)) ? at : life.mob.position();
        e.teleportTo(to.x, to.y, to.z);
        e.resetFallDistance();
    }

    private void drop() {
        if (seat != null) seat.discard();
        seat = null;
    }

    /** Whether it is a seat of ours: one that was saved with its creature is nobody's. */
    static boolean seat(final Entity e) {
        return e.getTags().contains(MARK);
    }

    /** Lets go of them, flying: to the foot of a wall, or the way it faces. */
    void fling(@Nullable final Vec3 toward, final double speed, final float damage) {
        final LivingEntity e = who;
        letGo();
        if (e == null || !e.isAlive()) return;
        Vec3 way = null;
        double up = LOFT;
        if (toward != null) {
            final Vec3 to = toward.subtract(e.position());
            final double far = to.horizontalDistance();
            if (far > 0.5) {
                way = new Vec3(to.x / far, 0, to.z / far);
                // the ticks it takes them there against the air, and what they fall in that time
                final double left = 1 - far * (1 - DRAG) / Math.max(0.1, speed);
                final double ticks = left <= 0.05 ? FLIGHT : Math.max(1, Math.log(left) / Math.log(DRAG));
                up = Mth.clamp((to.y + AIM + GRAVITY * ticks * ticks / 2) / ticks, -STEEP, STEEP);
            }
        }
        if (way == null) {
            final double turn = Math.toRadians(life.mob.getYRot());
            way = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
        }
        flight = new Flight(e, new Vec3(way.x * speed, up, way.z * speed), damage);
        push(flight);
    }

    private static void push(final Flight f) {
        f.who.setDeltaMovement(f.way);
        f.who.hurtMarked = true;
    }

    /** Each tick: whoever it threw is hurt by the wall that stops them. */
    void tick() {
        final Flight f = flight;
        if (f == null) return;
        f.age++;
        // a rider set down is put in their place once more in the next tick, which takes their speed: so it is given again
        if (f.age == 1) push(f);
        final Vec3 now = f.who.position();
        final double went = now.subtract(f.last).horizontalDistance();
        f.last = now;
        if (f.who.isRemoved() || !f.who.isAlive() || f.who.isPassenger() || f.age > FLIGHT) {
            flight = null;
            return;
        }
        if (f.age > 2 && f.went > FAST && went < f.went * LEFT && walled(f)) {
            flight = null;
            if (f.damage > 0) f.who.hurt(life.mob.damageSources().flyIntoWall(), f.damage);
            return;
        }
        if (f.age > 2 && f.who.onGround() && went < FAST) flight = null;
        f.went = went;
    }

    private static boolean walled(final Flight f) {
        final Vec3 on = new Vec3(f.way.x, 0, f.way.z).normalize().scale(0.6);
        return !f.who.level().noBlockCollision(f.who, f.who.getBoundingBox().inflate(0, -0.1, 0).move(on));
    }

    void dealt(final float damage) {
        dealt += damage;
    }

    /** What they have dealt it since it took them; 0 for anyone else. */
    double dealtBy(@Nullable final Entity e) {
        return e != null && e == who ? dealt : 0;
    }

    /** Whether it keeps them from climbing down: only that, for a teleport or a death does take them out of its hand. */
    boolean keeps(final Entity e) {
        return e == who && e instanceof Player p && p.isShiftKeyDown() && p.isAlive() && !p.isRemoved() && life.mob.isAlive() && !life.mob.isRemoved();
    }

    // ---- a wall to throw at ----

    private record Wall(double far, double dx, double dz) {
    }

    /** The foot of the nearest wall at least so high that it can walk up to in a straight line; null for none. */
    @Nullable
    static Vec3 wall(final Mob mob, final int high, final double within) {
        final Level level = mob.level();
        final int floor = Mth.floor(mob.getY() + 0.01);
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        final List<Wall> seen = new ArrayList<>();
        for (int i = 0; i < WAYS; i++) {
            final double turn = Math.PI * 2 * i / WAYS;
            final double dx = Math.cos(turn);
            final double dz = Math.sin(turn);
            for (double far = 1; far <= within; far += 0.5) {
                p.set(Mth.floor(mob.getX() + dx * far), floor, Mth.floor(mob.getZ() + dz * far));
                if (!level.hasChunkAt(p)) break;
                int up = 0;
                while (up < high && level.getBlockState(p.setY(floor + up)).isCollisionShapeFullBlock(level, p)) up++;
                if (up == 0) continue;
                if (up == high && far >= NEAREST) seen.add(new Wall(far, dx, dz));
                break; // behind it nothing is seen
            }
        }
        seen.sort(Comparator.comparingDouble(Wall::far));
        final Ground ground = new Ground(mob);
        for (final Wall w : seen.subList(0, Math.min(TRIED, seen.size()))) {
            final double need = w.far() - mob.getBbWidth() - 1;
            if (need > 0 && ground.look(w.dx(), w.dz(), need, dev.acemagex.instinct.way.Line.Steep.NEVER).far() < need - 0.01) continue;
            return new Vec3(mob.getX() + w.dx() * (w.far() - 0.5), mob.getY(), mob.getZ() + w.dz() * (w.far() - 0.5));
        }
        return null;
    }
}
