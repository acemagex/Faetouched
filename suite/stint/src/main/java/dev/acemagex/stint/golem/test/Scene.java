package dev.acemagex.stint.golem.test;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Worker;
import dev.acemagex.stint.golem.Golem;
import dev.acemagex.stint.golem.Switch;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;

/** One server row's ground and clock. It ends once, with one line: {@code [stint-test] <row> ok} or {@code FAIL: <why>}. Test only. */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final int HEIGHT = 170;

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final ServerLevel level;
    final String row;
    /** Where the golem stands; its table is north of it. */
    final BlockPos at;
    private final List<Worker> workers = new ArrayList<>();
    private Runnable always;
    private boolean over;

    Scene(final ServerLevel level, final String row, final int slot) {
        this.level = level;
        this.row = row;
        final BlockPos spawn = level.getSharedSpawnPos();
        this.at = new BlockPos(spawn.getX() + 24 * (slot + 1), HEIGHT, spawn.getZ() - 40);
    }

    // ---- the clock ------------------------------------------------------------------------------------------------

    private static final List<Scene> PLAYING = new ArrayList<>();

    static void tick(final MinecraftServer server) {
        final long now = server.overworld().getGameTime();
        for (final Pending p : List.copyOf(PENDING)) {
            if (now < p.at()) continue;
            PENDING.remove(p);
            p.scene().guard(p.what());
        }
        for (final Scene s : List.copyOf(PLAYING)) if (s.always != null) s.guard(s.always);
    }

    void begins() {
        PLAYING.add(this);
        Switch.forTest = true;
        for (int x = -8; x <= 8; x += 8) for (int z = -8; z <= 8; z += 8) level.setChunkForced(at.getX() + x >> 4, at.getZ() + z >> 4, true);
        fill(at.offset(-6, 0, -6), at.offset(6, 5, 6), Blocks.AIR);
        fill(at.offset(-6, -1, -6), at.offset(6, -1, 6), Blocks.STONE);
    }

    private void fill(final BlockPos from, final BlockPos to, final Block with) {
        for (final BlockPos p : BlockPos.betweenClosed(from, to)) level.setBlock(p, with.defaultBlockState(), 2);
    }

    /** Runs a part of the row; anything it throws fails the row, once. */
    void guard(final Runnable what) {
        if (over) return;
        try {
            what.run();
        } catch (final Failed f) {
            end("FAIL: " + f.getMessage());
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the row {} threw", row, ex);
            end("FAIL: it threw " + ex);
        }
    }

    /** What must hold at the end of every tick; null for nothing. */
    void always(final Runnable what) {
        always = what;
    }

    void later(final int ticks, final Runnable what) {
        PENDING.add(new Pending(this, level.getGameTime() + ticks, what));
    }

    /** Goes on once something is so, or fails after this many ticks. */
    void until(final int ticks, final BooleanSupplier so, final java.util.function.Supplier<String> what, final Runnable then) {
        later(1, () -> {
            if (so.getAsBoolean()) then.run();
            else if (ticks <= 0) fail("waited in vain for " + what.get());
            else until(ticks - 1, so, what, then);
        });
    }

    void ok() {
        end("ok");
    }

    private void end(final String line) {
        over = true;
        PLAYING.remove(this);
        Switch.forTest = null;
        LOG.info("[stint-test] golem-{} {}", row, line);
        workers.forEach(Worker::dismiss);
        level.getEntitiesOfClass(Golem.class, area()).forEach(Golem::discard);
        for (int x = -8; x <= 8; x += 8) for (int z = -8; z <= 8; z += 8) level.setChunkForced(at.getX() + x >> 4, at.getZ() + z >> 4, false);
    }

    void fail(final String why) {
        throw new Failed(why);
    }

    void check(final boolean so, final String why) {
        if (!so) fail(why);
    }

    AABB area() {
        return new AABB(at).inflate(8);
    }

    /** Somebody who works there as a player would: Heddle takes no other stand-in, but where its test switch is on. */
    Worker player(final String name) {
        final String full = "golem_" + name;
        final Worker p = new Worker(level, new GameProfile(UUID.nameUUIDFromBytes((row + full).getBytes(StandardCharsets.UTF_8)), full));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 1.5, 180, 0);
        workers.add(p);
        return p;
    }
}
