package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.command.Describe;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * One server row's ground, players and clock. It ends once, with one line: {@code [dwindle-test] <row> ok} or {@code FAIL: <why>}. Its
 * ground is a floor of stone high in the air, with places far enough apart that none is near another. Test only.
 */
final class Scene {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final List<Scene> PLAYING = new ArrayList<>();
    private static final int HEIGHT = 170;

    private record Pending(Scene scene, long at, Runnable what) { }

    /** What a check throws to end its row. */
    private static final class Failed extends RuntimeException {
        Failed(final String why) {
            super(why, null, false, false);
        }
    }

    final MinecraftServer server;
    final ServerLevel level;
    final String row;
    /** What {@code /dwindle} makes of a player, as shipped. */
    static final double TINY = 0.03125;

    /** The first block above the floor, where a row's player begins. */
    final BlockPos at;
    /** The row's player. */
    StandIn who;
    /** Others who play in it. */
    private final List<StandIn> more = new ArrayList<>();
    private boolean over;

    Scene(final MinecraftServer server, final String row, final int slot) {
        this.server = server;
        this.level = server.overworld();
        this.row = row;
        final BlockPos spawn = level.getSharedSpawnPos();
        this.at = new BlockPos(spawn.getX(), HEIGHT, spawn.getZ() + 48 * (slot + 1));
    }

    // ---- the clock ------------------------------------------------------------------------------------------------

    static void tick(final MinecraftServer server) {
        final long now = server.overworld().getGameTime();
        for (final Scene s : List.copyOf(PLAYING)) s.guard(() -> {
            s.who.tick();
            s.more.forEach(StandIn::tick);
        });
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
            end("FAIL: " + f.getMessage() + (who == null ? "" : "; " + Describe.body(who.player()) + " at " + who.player().level().dimension().location() + " " + who.player().position()));
        } catch (final RuntimeException ex) {
            LOG.error("Dwindle: the row {} threw", row, ex);
            end("FAIL: it threw " + ex);
        }
    }

    /** Lets this many of the player's ticks go by. */
    void later(final int ticks, final Runnable what) {
        PENDING.add(new Pending(this, level.getGameTime() + ticks, what));
    }

    /** Goes on once something is so, or fails after this many ticks. */
    void until(final int ticks, final BooleanSupplier so, final String what, final Runnable then) {
        later(1, () -> {
            if (so.getAsBoolean()) then.run();
            else if (ticks <= 0) fail("waited in vain for " + what);
            else until(ticks - 1, so, what, then);
        });
    }

    void ok() {
        end("ok");
    }

    private void end(final String line) {
        over = true;
        PLAYING.remove(this);
        LOG.info("[dwindle-test] {} {}", row, line);
        if (who != null) who.leave();
        more.forEach(StandIn::leave);
    }

    void fail(final String why) {
        throw new Failed(why);
    }

    void check(final boolean so, final String why) {
        if (!so) fail(why);
    }

    void near(final double is, final double should, final double by, final String what) {
        check(Math.abs(is - should) <= by, what + " is " + is + " and should be " + should);
    }

    // ---- the ground -----------------------------------------------------------------------------------------------

    /** A floor of stone round a place, nothing above it, its chunks kept there. */
    void floor(final ServerLevel in, final BlockPos middle) {
        keep(in, middle, true);
        fill(in, middle.offset(-6, 0, -6), middle.offset(6, 6, 6), Blocks.AIR);
        fill(in, middle.offset(-6, -1, -6), middle.offset(6, -1, 6), Blocks.STONE);
    }

    static void keep(final ServerLevel in, final BlockPos middle, final boolean kept) {
        for (int x = -6; x <= 6; x += 6) for (int z = -6; z <= 6; z += 6) in.setChunkForced(middle.getX() + x >> 4, middle.getZ() + z >> 4, kept);
    }

    static void fill(final ServerLevel in, final BlockPos from, final BlockPos to, final Block with) {
        // 2: nothing falls and nothing flows because of it
        for (final BlockPos p : BlockPos.betweenClosed(from, to)) in.setBlock(p, with.defaultBlockState(), 2);
    }

    /** A hole of one block in the middle of solid stone, from which no free place is seen or near. */
    void hole(final ServerLevel in, final BlockPos hole) {
        keep(in, hole, true);
        fill(in, hole.offset(-5, -3, -5), hole.offset(5, 5, 5), Blocks.STONE);
        fill(in, hole, hole, Blocks.AIR);
    }

    // ---- the player -----------------------------------------------------------------------------------------------

    /** Joins, and stands on the row's floor. */
    ServerPlayer joins() {
        who = StandIn.join(server, "dw_" + row.replace('-', '_').substring(0, Math.min(13, row.length())));
        PLAYING.add(this);
        stands(level, Vec3.atBottomCenterOf(at));
        return who.player();
    }

    /** Another player joins the row. */
    StandIn joinsToo(final String name) {
        more.add(StandIn.join(server, name));
        return more.getLast();
    }

    /** Puts the player somewhere, with the feet on the ground. */
    void stands(final ServerLevel in, final Vec3 feet) {
        who.player().teleportTo(in, feet.x, feet.y, feet.z, 0, 0);
        who.player().setOnGround(true);
    }

    /** What an operator types about this row's player, {@code @} standing for them; gives back what the command gives back. */
    int types(final String command) {
        final int[] came = {0};
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withCallback((success, result) -> came[0] = result),
                who == null ? command : command.replace("@", who.player().getScoreboardName()));
        return came[0];
    }

    /** Small, and at this place. */
    void smallAt(final ServerLevel in, final Vec3 feet) {
        check(types("dwindle @") == 1, "the command makes them small");
        near(who.player().getScale(), TINY, 1e-6, "the size");
        stands(in, feet);
    }

    /** Big, whole, and in nothing. */
    void bigAndFree() {
        final ServerPlayer p = who.player();
        near(p.getScale(), 1, 0, "the size");
        near(p.getBbWidth(), 0.6, 1e-6, "the width");
        near(p.getBbHeight(), 1.8, 1e-6, "the height");
        near(p.getBoundingBox().getXsize(), 0.6, 1e-6, "the box itself");
        check(p.level().noCollision(p, p.getBoundingBox().deflate(1e-6)), "they stand in a block");
        check(!p.isPassenger(), "they still ride");
        near(p.getDeltaMovement().length(), 0, 1e-9, "their speed");
        near(p.fallDistance, 0, 0, "the fall behind them");
    }

    void isAt(final ServerLevel in, final Vec3 feet, final double by, final String where) {
        check(who.player().level() == in && who.player().position().distanceTo(feet) <= by, "they should be " + where + ", " + feet);
    }
}
