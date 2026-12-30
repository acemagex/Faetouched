package dev.acemagex.cotter.test;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;

/**
 * One server row's place and clock. A row ends once, with one line: {@code [cotter-test] <row> ok} or
 * {@code FAIL: <why>}. Test only.
 */
public final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    public final ServerLevel level;
    /** The middle of the row's place: empty air, high over the world's spawn, in chunks that are kept loaded. */
    public final BlockPos base;
    private final String row;
    private final List<Runnable> after = new ArrayList<>();
    private boolean over;

    Scene(final ServerLevel level, final String row) {
        this.level = level;
        this.row = row;
        this.base = level.getSharedSpawnPos().atY(200);
    }

    void lay() {
        level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, true);
        for (final BlockPos p : BlockPos.betweenClosed(base.offset(-3, -3, -3), base.offset(3, 3, 3))) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        // what the row before left in its machines falls out, and would fall into this one's
        level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(6)).forEach(ItemEntity::discard);
        for (final Direction out : Direction.Plane.HORIZONTAL) {
            final BlockPos edge = base.relative(out, 3);
            level.setChunkForced(edge.getX() >> 4, edge.getZ() >> 4, true);
        }
    }

    static void tick(final ServerLevel overworld) {
        final long now = overworld.getGameTime();
        for (final Pending p : List.copyOf(PENDING)) {
            if (now < p.at()) continue;
            PENDING.remove(p);
            p.scene().guard(p.what());
        }
    }

    /** Runs a part of the row; anything it throws fails the row, once. */
    void guard(final Runnable what) {
        if (over) return;
        try {
            what.run();
        } catch (final Failed f) {
            end("FAIL: " + f.getMessage());
        } catch (final RuntimeException | LinkageError ex) {
            LOG.error("Cotter: the row {} threw", row, ex);
            end("FAIL: it threw " + ex);
        }
    }

    public void later(final int ticks, final Runnable what) {
        PENDING.add(new Pending(this, level.getGameTime() + ticks, what));
    }

    /** Goes on as soon as this holds, and fails if it does not in so many ticks. */
    public void until(final int most, final BooleanSupplier so, final String why, final Runnable then) {
        if (so.getAsBoolean()) {
            then.run();
            return;
        }
        check(most > 0, why);
        later(1, () -> until(most - 1, so, why, then));
    }

    /** Puts something right again however the row ends. */
    public void afterwards(final Runnable what) {
        after.add(what);
    }

    public void check(final boolean so, final String why) {
        if (!so) throw new Failed(why);
    }

    public void ok() {
        end("ok");
    }

    private void end(final String line) {
        over = true;
        after.forEach(Runnable::run);
        LOG.info("[cotter-test] {} {}", row, line);
    }
}
