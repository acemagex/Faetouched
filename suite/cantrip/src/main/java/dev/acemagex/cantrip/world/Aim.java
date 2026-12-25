package dev.acemagex.cantrip.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Where a spell goes [contract 3.4], on either side: the server decides by it, and a client draws by it what it shows before
 * the server's word. Blocks count by what they collide with, so grass and flowers stop nothing; creatures by their boxes.
 */
public final class Aim {

    /** How far a creature's box is grown for the aim ray, in blocks. */
    public static final double ASSIST = 0.3;

    private Aim() {
    }

    /** A creature met, and the part of it that was, if it is one made of parts. */
    public record Met(LivingEntity creature, @Nullable PartEntity<?> part, double distance) { }

    /** Where a ray ends: on a creature, on a block's face, or in mid-air. */
    public record Ray(Vec3 at, Optional<Met> met, Optional<BlockHitResult> block) {
        /** The middle of what a point spell lands on [contract 3.4]: the creature's, or a hair off the face, or the ray's end. */
        public Vec3 centre() {
            if (met.isPresent()) return met.get().part() != null ? middle(met.get().part()) : middle(met.get().creature());
            return block.map(b -> at.add(Vec3.atLowerCornerOf(b.getDirection().getNormal()).scale(HAIR))).orElse(at);
        }
    }

    public static Vec3 middle(final Entity e) {
        return e.getBoundingBox().getCenter();
    }

    /** The creature a spell meets in this entity, if it can meet one: living, not a spectator, no armour stand; a part stands
     *  for the whole. */
    public static Optional<LivingEntity> creature(final Entity e) {
        final Entity whole = e instanceof PartEntity<?> p ? p.getParent() : e;
        return whole instanceof LivingEntity l && l.isAlive() && l.attackable() && !l.isSpectator() ? Optional.of(l) : Optional.empty();
    }

    /** As much of a segment as lies in loaded chunks: a ray never loads one. */
    private static Vec3 loaded(final Level level, final Vec3 from, final Vec3 to) {
        final double length = from.distanceTo(to);
        Vec3 last = from;
        for (double d = 0; d < length; d += 8) {
            final Vec3 at = from.lerp(to, d / length);
            if (!level.hasChunkAt(BlockPos.containing(at))) return last;
            last = at;
        }
        return level.hasChunkAt(BlockPos.containing(to)) ? to : last;
    }

    private static BlockHitResult clip(final Level level, final Vec3 from, final Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /** Whether nothing that collides stands between two points. */
    public static boolean clear(final Level level, final Vec3 a, final Vec3 b) {
        return a.distanceToSqr(b) < 1.0E-6 || clip(level, a, b).getType() == HitResult.Type.MISS;
    }

    /** Where a ray is stopped by a block, or its end. */
    public static Ray toBlock(final Level level, final Vec3 from, final Vec3 dir, final double range) {
        final Vec3 end = loaded(level, from, from.add(dir.scale(range)));
        final BlockHitResult b = clip(level, from, end);
        return b.getType() == HitResult.Type.MISS ? new Ray(end, Optional.empty(), Optional.empty()) : new Ray(b.getLocation(), Optional.empty(), Optional.of(b));
    }

    /** The aim ray: the nearest creature before the first block, its box grown by {@code assist}, else the block, else the end. */
    public static Ray ray(final Level level, @Nullable final Entity shooter, final Vec3 from, final Vec3 dir, final double range, final double assist) {
        final Ray wall = toBlock(level, from, dir, range);
        final List<Met> met = along(level, shooter, from, wall.at(), assist);
        if (met.isEmpty()) return wall;
        return new Ray(from.add(dir.scale(met.get(0).distance())), Optional.of(met.get(0)), Optional.empty());
    }

    /** Every creature whose box, grown by {@code grown}, a segment crosses, nearest first (then by UUID), each once: by the
     *  nearest of its parts. Never the shooter. */
    public static List<Met> along(final Level level, @Nullable final Entity shooter, final Vec3 from, final Vec3 to, final double grown) {
        final Map<LivingEntity, Met> nearest = new LinkedHashMap<>();
        for (final Entity e : level.getEntities(shooter, new AABB(from, to).inflate(grown + 1), x -> true)) {
            final Optional<LivingEntity> c = creature(e);
            if (c.isEmpty() || c.get() == shooter) continue;
            final AABB box = e.getBoundingBox().inflate(grown);
            final double d = box.contains(from) ? 0 : box.clip(from, to).map(from::distanceTo).orElse(-1.0);
            if (d >= 0) nearest.merge(c.get(), new Met(c.get(), e instanceof PartEntity<?> p ? p : null, d), (a, b) -> b.distance() < a.distance() ? b : a);
        }
        return sorted(nearest);
    }

    /** Every creature within {@code radius} of a point, by how near its box comes to it, then by UUID, each once. */
    public static List<Met> around(final Level level, final Vec3 at, final double radius) {
        final Map<LivingEntity, Met> nearest = new LinkedHashMap<>();
        for (final Entity e : level.getEntities((Entity) null, new AABB(at, at).inflate(radius), x -> true)) {
            final Optional<LivingEntity> c = creature(e);
            if (c.isEmpty()) continue;
            final double d = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
            if (d <= radius) nearest.merge(c.get(), new Met(c.get(), e instanceof PartEntity<?> p ? p : null, d), (a, b) -> b.distance() < a.distance() ? b : a);
        }
        return sorted(nearest);
    }

    private static List<Met> sorted(final Map<LivingEntity, Met> met) {
        final List<Met> out = new ArrayList<>(met.values());
        out.sort(Comparator.comparingDouble(Met::distance).thenComparing(m -> m.creature().getUUID()));
        return out;
    }

    /** How far under a creature's feet its ground may be: a sleeper lies an eighth of a block over their bed. */
    private static final double UNDER = 0.15;

    /** Whether a creature, or what carries it, has a block right under its feet. Not by the game's mark for it, which a player's
     *  own client sends and a creature with no mind never gets. */
    public static boolean stands(final LivingEntity creature) {
        final Entity e = creature.getRootVehicle();
        final AABB body = e.getBoundingBox().deflate(1.0E-5, 0, 1.0E-5);                      // the wall it leans on is no ground
        return !e.level().noBlockCollision(e, new AABB(body.minX, body.minY - UNDER, body.minZ, body.maxX, body.minY, body.maxZ));
    }

    /** How far down a place to stand is looked for, in blocks. */
    public static final int DROP = 4;

    /** How far off what it lies on a point is asked for: a hair. */
    private static final double HAIR = 0.1;

    /** The ground at or under a point [contract 3.4]: the top of the first thing to stand on within {@link #DROP} blocks,
     *  with room above it; empty where there is none. */
    public static Optional<Vec3> ground(final Level level, final Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        if (!level.hasChunkAt(p)) return Optional.empty();
        for (int i = 0; i <= DROP + 1; i++, p = p.below()) {
            final var shape = level.getBlockState(p).getCollisionShape(level, p);
            if (shape.isEmpty()) continue;
            final double top = p.getY() + shape.max(Direction.Axis.Y);
            if (top > at.y + 0.5) continue;
            if (at.y - top > DROP + HAIR + 1.0E-6) return Optional.empty();
            final BlockPos over = BlockPos.containing(at.x, top + 0.01, at.z);
            if (!level.getBlockState(over).getCollisionShape(level, over).isEmpty() && !over.equals(p)) return Optional.empty();
            return Optional.of(new Vec3(at.x, top, at.z));
        }
        return Optional.empty();
    }

    /** Where a spell meant for a place lands (a burst, a zone): a creature's middle, a hair off a block, or the end of the range. */
    public static Vec3 point(final Level level, @Nullable final Entity shooter, final Vec3 from, final Vec3 dir, final double range) {
        return ray(level, shooter, from, dir, range, ASSIST).centre();
    }

    /** Where an aimed place on the ground is (a pool, a summon): under what the ray meets, or under its end. */
    public static Optional<Vec3> place(final Level level, @Nullable final Entity shooter, final Vec3 from, final Vec3 dir, final double range) {
        final Ray r = ray(level, shooter, from, dir, range, ASSIST);
        return ground(level, r.met().isPresent() ? r.met().get().creature().position().add(0, HAIR, 0) : r.centre());
    }

    /** Where a body may be put down at an aimed place, if it fits there. */
    public static Optional<Vec3> standing(final Level level, final LivingEntity who, final Vec3 from, final Vec3 dir, final double range) {
        // Against a wall the body has to stand clear of it: a little back along the way, on the flat.
        final Ray r = ray(level, who, from, dir, range, 0);
        final Vec3 back = r.block().isPresent() || r.met().isPresent() ? new Vec3(dir.x, 0, dir.z).normalize().scale(who.getBbWidth() / 2 + 0.1) : Vec3.ZERO;
        return ground(level, r.at().subtract(back)).filter(g -> level.noCollision(who, who.getDimensions(who.getPose()).makeBoundingBox(g)));
    }
}
