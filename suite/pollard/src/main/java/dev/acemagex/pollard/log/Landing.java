package dev.acemagex.pollard.log;

import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import dev.acemagex.pollard.rules.Timber;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * From a falling tree to a lying log. The falling tree is Dynamic Trees' own; it carries what it is to leave behind, saved
 * with it, and once it is down the log lies in its place. Server thread.
 */
public final class Landing {

    private static final String LEAVES = "pollard:log";
    /** How many blocks it may come to lie higher than it fell, over what is in its way. */
    private static final int RISE = 2;
    /** How far from where it was meant a log may be put down, in blocks: along it (x) and to its sides (z), the nearest first. */
    private static final List<BlockPos> ASTRAY = BlockPos.betweenClosedStream(-2, 0, -1, 2, 0, 1).map(BlockPos::immutable).sorted(Comparator.comparingInt(off -> off.distManhattan(BlockPos.ZERO))).toList();

    private Landing() {
    }

    /** Has a tree that begins to fall leave this log. */
    public static void leaves(final FallingTreeEntity tree, final Timber timber) {
        tree.getPersistentData().put(LEAVES, timber.write());
    }

    public static void down(final EntityLeaveLevelEvent event) {
        // a chunk that unloads takes its falling tree along, and brings it back
        if (!(event.getEntity() instanceof FallingTreeEntity tree) || !(event.getLevel() instanceof ServerLevel level) || tree.getRemovalReason() != Entity.RemovalReason.KILLED) return;
        final CompoundTag kept = tree.getPersistentData();
        if (!kept.contains(LEAVES, Tag.TAG_COMPOUND)) return;
        Timber.read(kept.getCompound(LEAVES)).ifPresent(timber -> {
            // it turned about the edge of its foot, and with roots under it lies that much farther out
            final double out = timber.radius(0) / 16.0 + tree.getDestroyData().getRelativeCutPos().getY();
            final Vec3 at = tree.position().relative(timber.toward(), out);
            if (!lay(level, timber, at)) Logs.drop(level, timber, timber.wood(), at, ItemStack.EMPTY);
        });
    }

    /** Lays it flat as near as may be to where it came down: on top of what is in its way, else drawn back the way it came. False when there is no room for it. */
    public static boolean lay(final ServerLevel level, final Timber timber, final Vec3 at) {
        final FelledLog log = Logs.FELLED_LOG.get().create(level);
        if (log == null) return false;
        log.timber(timber);
        for (int back = 0; back <= timber.length(); back++) {
            for (int up = 0; up <= RISE; up++) {
                log.setPos(at.relative(timber.toward(), -back).add(0, up, 0));
                if (log.fits()) return level.addFreshEntity(log);
            }
        }
        return false;
    }

    /** A place where a log could lie: its wood turned that way, and where its butt would be. */
    record Spot(Timber timber, Vec3 at) {
    }

    /** How this wood would lie with the middle of its stem here, pointing that way. */
    static Spot about(final Timber timber, final Vec3 middle, final Direction way) {
        return new Spot(timber.turned(way), middle.relative(way, -timber.length() / 2.0));
    }

    /**
     * Where a log that is moved could be put down with its middle about here: as near as may be to the way it points, and then
     * as near as may be to the place, on the ground there or on top of what is in its way. None when there is no room, or
     * nothing under it all the way down: what falls out of the world is gone.
     */
    static Optional<Spot> room(final FelledLog log, final Vec3 middle, final Vec3 points, final double high) {
        final Timber timber = log.timber().orElseThrow();
        return ways(points).flatMap(way -> ASTRAY.stream().map(off -> middle.relative(way, off.getX()).relative(way.getClockWise(), off.getZ()))
                .flatMap(at -> DoubleStream.iterate(0, up -> up <= high + RISE, up -> up + 1).mapToObj(up -> about(timber, at.add(0, up, 0), way))))
                .filter(spot -> log.loaded(spot.timber().whole().move(spot.at())) && log.fits(spot.timber(), spot.at()) && borne(log, spot)).findFirst();
    }

    private static boolean borne(final FelledLog log, final Spot spot) {
        final Vec3 middle = spot.at().relative(spot.timber().toward(), spot.timber().length() / 2.0);
        final double down = middle.y - log.level().getMinBuildHeight();
        return down > 0 && ground(log, middle, down).isPresent();
    }

    /** How high the first ground is that lies no farther below this point than that; the point itself when it is inside of something. Leaves are none: a log goes through them. */
    static OptionalDouble ground(final FelledLog log, final Vec3 from, final double down) {
        final BlockHitResult hit = log.level().clip(new ClipContext(from, from.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, log) {
            @Override
            public VoxelShape getBlockShape(final BlockState state, final BlockGetter level, final BlockPos at) {
                return state.is(BlockTags.LEAVES) ? Shapes.empty() : super.getBlockShape(state, level, at);
            }
        });
        if (hit.getType() == HitResult.Type.MISS) return OptionalDouble.empty();
        return OptionalDouble.of(hit.isInside() ? from.y : hit.getLocation().y);
    }

    /** The four ways a log may lie, the one nearest to this first. */
    static Stream<Direction> ways(final Vec3 points) {
        return Direction.Plane.HORIZONTAL.stream().sorted(Comparator.comparingDouble(d -> -(d.getStepX() * points.x + d.getStepZ() * points.z)));
    }
}
