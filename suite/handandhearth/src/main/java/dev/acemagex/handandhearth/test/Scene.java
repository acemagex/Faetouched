package dev.acemagex.handandhearth.test;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;

/** One server row's place and clock. It ends once, with one line: {@code [handandhearth-test] <row> ok} or {@code FAIL: <why>}. Test only. */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final int REACH = 3;

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final ServerLevel level;
    final String row;
    /** The middle of a stone floor, one block above it. */
    final BlockPos at;
    private final List<Runnable> after = new ArrayList<>();
    private boolean over;

    Scene(final ServerLevel level, final String row, final int slot) {
        this.level = level;
        this.row = row;
        final BlockPos spawn = level.getSharedSpawnPos();
        this.at = new BlockPos(spawn.getX() - 24 + slot % 4 * 14, 150, spawn.getZ() - 24 + slot / 4 * 14);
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
        } catch (final RuntimeException ex) {
            LOG.error("Hand and Hearth: the row {} threw", row, ex);
            end("FAIL: it threw " + ex);
        }
    }

    /** In so many ticks of the game, after the levels have had theirs. */
    void later(final int ticks, final Runnable what) {
        PENDING.add(new Pending(this, level.getGameTime() + ticks, what));
    }

    /** Puts something right again however the row ends. */
    void afterwards(final Runnable what) {
        after.add(what);
    }

    void ok(final String note) {
        end("ok" + (note.isEmpty() ? "" : " (" + note + ")"));
    }

    private void end(final String line) {
        over = true;
        after.forEach(Runnable::run);
        LOG.info("[handandhearth-test] {} {}", row, line);
    }

    void check(final boolean so, final String why) {
        if (!so) throw new Failed(why);
    }

    /** A clear floor of stone, its chunks kept loaded. */
    void lay() {
        for (int x = -REACH; x <= REACH; x += REACH) for (int z = -REACH; z <= REACH; z += REACH) {
            final BlockPos p = at.offset(x, 0, z);
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        }
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-REACH, 0, -REACH), at.offset(REACH, REACH, REACH))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-REACH, -1, -REACH), at.offset(REACH, -1, REACH))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
    }

    /** Stone on every side of a block, so that no light gets in. */
    void bury(final BlockPos pos) {
        for (final BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (!p.equals(pos)) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        }
    }
}
