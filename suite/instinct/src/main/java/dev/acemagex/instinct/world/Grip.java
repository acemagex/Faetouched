package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Flight;
import dev.acemagex.instinct.way.Line;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Whom a creature holds in its hand. They sit on a seat that nobody sees, and the seat rides the creature: so everyone sees them
 * go with it, and it still moves by itself, for the game and some mods let whoever rides a creature first steer it. Where the hand
 * is, the creature's own {@code positionRider} says. They cannot climb down, and are let go however the hold ends.
 */
final class Grip {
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
    /** Blocks from the middle of a wall's block back to where one stands at its foot, and from one who flies to a wall that stopped them. */
    private static final double FOOT = 0.7;
    private static final double CLOSE = 0.6;

    /** What marks a seat as ours. */
    private static final String MARK = "instinct_hand";

    private final Life life;
    @Nullable private LivingEntity who;
    @Nullable private Entity seat;
    private float dealt;
    /** Where they looked as it took them: their own game turns their look while it holds them. */
    private float yaw;
    private float pitch;
    @Nullable private Thrown thrown;

    /** One who was thrown. */
    private static final class Thrown {
        final LivingEntity who;
        final Vec3 way;
        final float damage;
        final Flight flight;
        /** Where they were at the last tick, and at the one before it. */
        Vec3 last;
        Vec3 before;

        Thrown(final LivingEntity who, final Vec3 way, final float damage) {
            this.who = who;
            this.way = way;
            this.damage = damage;
            flight = new Flight(way.x, way.z);
            last = who.position();
            before = last;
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
        if (e.isSleeping()) e.stopSleeping();
        stays(e);
        final Entity s = EntityType.ITEM_DISPLAY.create(life.mob.level());
        if (s == null) return;
        s.addTag(MARK);
        s.moveTo(e.getX(), e.getY() + e.getVehicleAttachmentPoint(s).y, e.getZ());
        seat = s;
        yaw = e.getYRot();
        pitch = e.getXRot();
        if (life.mob.level().addFreshEntity(s) && s.startRiding(life.mob, true) && e.startRiding(s, true)) who = e;
        else drop();
        dealt = 0;
    }

    /** Why it cannot hold on, or null. */
    @Nullable
    String lost() {
        if (who == null) return "it holds nobody";
        final String why = who.isRemoved() || !who.isAlive() || who.level() != life.mob.level() ? "they are gone" : seat == null || who.getVehicle() != seat || seat.getVehicle() != life.mob ? "they got away" : who instanceof ServerPlayer p && !Senses.fair(life.mob, p) ? "they cannot be hurt any more" : null;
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
        final boolean here = e.level() == life.mob.level();
        if (here) e.stopRiding();
        else e.removeVehicle(); // the game would put them beside their seat, in a level that is no longer theirs
        drop();
        if (e.isRemoved() || !e.isAlive() || !here) return;
        final Vec3 to = e.level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at)) ? at : life.mob.position();
        e.teleportTo(to.x, to.y, to.z);
        e.resetFallDistance();
    }

    /** The same for one who leaves the game: they are saved with their own look, which their own game cannot give back any more. */
    void leaves() {
        final LivingEntity e = who;
        letGo();
        if (e == null) return;
        e.setYRot(yaw);
        e.setXRot(pitch);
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
        final boolean sat = e != null && e.getVehicle() == seat;
        letGo();
        if (!sat || e.isPassenger() || !e.isAlive()) return; // they got away in this very tick
        Vec3 way = null;
        double up = LOFT;
        if (toward != null) {
            final Vec3 to = toward.subtract(e.position());
            final double far = to.horizontalDistance();
            if (far > 0.5) {
                way = new Vec3(to.x / far, 0, to.z / far);
                // the ticks it takes them there against the air, and what they fall in that time
                final double left = 1 - far * (1 - DRAG) / Math.max(0.1, speed);
                final double ticks = left <= 0.05 ? Flight.LASTS : Math.max(1, Math.log(left) / Math.log(DRAG));
                up = Mth.clamp((to.y + AIM + GRAVITY * ticks * ticks / 2) / ticks, -STEEP, STEEP);
            }
        }
        if (way == null) {
            final double turn = Math.toRadians(life.mob.getYRot());
            way = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
        }
        thrown = new Thrown(e, new Vec3(way.x * speed, up, way.z * speed), damage);
        push(thrown);
    }

    private static void push(final Thrown f) {
        f.who.setDeltaMovement(f.way);
        f.who.hurtMarked = true;
    }

    /**
     * Each tick, before the game moves whoever rides it: one who sneaks would climb down now. The game asks only whether they
     * sneak, so in its hand they do not: were their climbing down refused instead, they would be left hanging where they are.
     */
    void tick() {
        if (who != null) stays(who);
        follow();
    }

    private static void stays(final LivingEntity e) {
        if (e instanceof Player && e.isShiftKeyDown()) e.setShiftKeyDown(false);
    }

    /** Whoever it threw is hurt by the wall that stops them. */
    private void follow() {
        final Thrown f = thrown;
        if (f == null) return;
        if (f.who.isRemoved() || !f.who.isAlive() || f.who.isPassenger() || f.who.level() != life.mob.level()) {
            thrown = null;
            return;
        }
        // a rider set down is put in their place once more in the next tick, which takes their speed: so it is given again
        if (f.flight.age() == 0) push(f);
        final Vec3 now = f.who.position();
        final Vec3 gone = now.subtract(f.last);
        final Flight.Now is = f.flight.tick(gone.x, gone.z, f.who.onGround(), alongX -> walled(f, alongX));
        f.before = f.last;
        f.last = now;
        if (is != Flight.Now.FLIES) thrown = null;
        if (is == Flight.Now.STRUCK && f.damage > 0) f.who.hurt(life.mob.damageSources().flyIntoWall(), f.damage);
    }

    /** Whether a wall is close before them along x or z, wherever they were in the last two ticks: they may have slid past it since. */
    private static boolean walled(final Thrown f, final boolean alongX) {
        final AABB box = f.who.getBoundingBox();
        final Vec3 now = f.who.position();
        final AABB swept = box.minmax(box.move(f.last.subtract(now))).minmax(box.move(f.before.subtract(now)));
        final Vec3 on = alongX ? new Vec3(Math.signum(f.way.x) * CLOSE, 0, 0) : new Vec3(0, 0, Math.signum(f.way.z) * CLOSE);
        return !f.who.level().noBlockCollision(f.who, swept.inflate(0, -0.1, 0).move(on));
    }

    void dealt(final float damage) {
        dealt += damage;
    }

    /** What they have dealt it since it took them; 0 for anyone else. */
    double dealtBy(@Nullable final Entity e) {
        return e != null && e == who ? dealt : 0;
    }

    // ---- a wall to throw at ----

    /** The middle of a wall's block: how far off, and which way. */
    private record Wall(double far, double dx, double dz) {
    }

    /** The foot of the nearest wall at least so high that it can walk up to in a straight line; null for none. */
    @Nullable
    static Vec3 wall(final Mob mob, final int high, final double within) {
        final Level level = mob.level();
        final int floor = Mth.floor(mob.getY() + 0.01);
        final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        final Map<Long, Wall> found = new HashMap<>(); // by its block: many ways lead to one near by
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
                if (up == high && far >= NEAREST) {
                    final double x = p.getX() + 0.5 - mob.getX();
                    final double z = p.getZ() + 0.5 - mob.getZ();
                    final double to = Math.sqrt(x * x + z * z);
                    found.putIfAbsent(BlockPos.asLong(p.getX(), 0, p.getZ()), new Wall(to, x / to, z / to));
                }
                break; // behind it nothing is seen
            }
        }
        final List<Wall> seen = new ArrayList<>(found.values());
        seen.sort(Comparator.comparingDouble(Wall::far)); // so of a long wall the block straight before it
        final Ground ground = new Ground(mob);
        for (final Wall w : seen.subList(0, Math.min(TRIED, seen.size()))) {
            final double need = w.far() - mob.getBbWidth() - 1;
            if (need > 0 && ground.look(w.dx(), w.dz(), need, Line.Steep.NEVER).far() < need - 0.01) continue;
            return new Vec3(mob.getX() + w.dx() * (w.far() - FOOT), mob.getY(), mob.getZ() + w.dz() * (w.far() - FOOT));
        }
        return null;
    }
}
