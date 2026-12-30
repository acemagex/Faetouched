package dev.acemagex.dwindle.test;

import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.api.SizeChange;
import dev.acemagex.dwindle.tiny.Rough;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The rows about flying and climbing: what the server decides of it. How it moves is seen in a client. Test only. */
final class MoveRows {

    /** Higher than anything a grown body could stand on. */
    private static final int HIGH = 20;
    /** Closer than a tenth of a tiny body. */
    private static final double TOUCHING = 5e-4;

    private MoveRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("wings", MoveRows::wings);
        rows.put("grow-in-the-air", MoveRows::growInTheAir);
        rows.put("climbs", MoveRows::climbs);
    }

    /** A glide has a gravity of its own, takes a rocket, ends at no wall with harm, and goes on where they grow. */
    private static void wings(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Vec3 high = Vec3.atBottomCenterOf(s.at.above(HIGH));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        s.types("dwindle try glide 0.5");
        // nothing harms a player who has just joined
        s.later(70, () -> {
            s.smallAt(s.level, high);
            p.setOnGround(false);
            p.startFallFlying();
            s.later(5, () -> {
                s.check(p.isFallFlying(), "their wings folded");
                s.near(p.getGravity(), 0.04, 1e-6, "the gravity of a glide");
                final ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
                TinyRows.use(s, rocket);
                s.check(rocket.isEmpty(), "no rocket is lit on open wings");
                final float whole = p.getHealth();
                p.hurt(s.level.damageSources().flyIntoWall(), 4);
                s.near(p.getHealth(), whole, 0, "their health after a flight into a wall");
                s.check(DwindleApi.grow(p) == SizeChange.DONE, "they grow where they are");
                s.near(p.getScale(), 1, 0, "the size");
                s.isAt(s.level, high, 1e-6, "in the air as before");
                s.later(5, () -> {
                    s.check(p.isFallFlying(), "their wings folded as they grew");
                    s.near(p.getGravity(), 0.08, 1e-6, "the gravity once they are big");
                    p.hurt(s.level.damageSources().flyIntoWall(), 4);
                    s.check(p.getHealth() < whole, "the same wall harms nobody large either, so this shows nothing");
                    s.types("dwindle try glide back");
                    s.ok();
                });
            });
        });
    }

    /** Who falls grows where there was room. Whom something has held in the air for longer than two jumps grows there. */
    private static void growInTheAir(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Vec3 high = Vec3.atBottomCenterOf(s.at.above(HIGH));
        s.smallAt(s.level, high);
        p.setOnGround(false);
        p.fallDistance = 3;
        s.later(45, () -> {
            s.check(DwindleApi.grow(p) == SizeChange.BACK, "one who falls comes back to where there was room");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank");
            s.smallAt(s.level, high);
            p.setOnGround(false);
            s.later(45, () -> {
                s.check(DwindleApi.grow(p) == SizeChange.DONE, "one who is held grows there");
                s.bigAndFree();
                s.isAt(s.level, high, 1e-6, "in the air as before");
                s.ok();
            });
        });
    }

    /** Which walls are climbed, from how near, and that nobody falls far who climbs. */
    private static void climbs(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos wall = s.at.east(2);
        final BlockPos before = wall.west();
        final Vec3 into = new Vec3(1, 0, 0);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        for (final Block b : List.of(Blocks.COBBLESTONE, Blocks.STONE, Blocks.BRICKS, Blocks.DIRT, Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.WHITE_WOOL)) {
            Scene.fill(s.level, wall, wall, b);
            to(s, wall.getX(), TOUCHING);
            s.check(Rough.against(p, into), "small fingers hold on to " + b);
            s.check(!Rough.against(p, into.reverse()) && !Rough.against(p, Vec3.ZERO), "who doesn't press against " + b + " holds on to nothing");
        }
        to(s, wall.getX(), p.getBbWidth());
        s.check(!Rough.beside(p), "a wall a body's width away is out of reach");
        for (final Block b : List.of(Blocks.OAK_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.POLISHED_ANDESITE, Blocks.GLASS, Blocks.IRON_BLOCK)) {
            Scene.fill(s.level, wall, wall, b);
            to(s, wall.getX(), TOUCHING);
            s.check(!Rough.beside(p), "there is no hold on " + b);
        }
        hung(s, before, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        hung(s, before, Blocks.WHITE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.WEST));
        s.level.setBlock(before, Blocks.AIR.defaultBlockState(), 2);
        // the wall is iron
        falls(s, wall, 3, "beside a smooth wall", () -> {
            Scene.fill(s.level, wall, wall, Blocks.COBBLESTONE);
            falls(s, wall, 0, "beside a rough one", s::ok);
        });
    }

    /** What hangs before a wall is held where it is seen, and not at the other end of its block. */
    private static void hung(final Scene s, final BlockPos in, final BlockState what) {
        s.level.setBlock(in, what, 2 | 16);
        final double front = in.getX() + what.getShape(s.level, in).min(Direction.Axis.X);
        to(s, front, TOUCHING);
        s.check(Rough.hangs(s.who.player()), "they hold on to " + what);
        to(s, in.getX() + 0.1, 0);
        s.check(!Rough.hangs(s.who.player()), "they hold on to thin air before " + what);
    }

    private static void falls(final Scene s, final BlockPos wall, final double should, final String where, final Runnable then) {
        final ServerPlayer p = s.who.player();
        to(s, wall.getX(), TOUCHING);
        p.setOnGround(false);
        p.fallDistance = 3;
        s.later(3, () -> {
            s.near(p.fallDistance, should, 0, "the fall behind them " + where);
            then.run();
        });
    }

    /** Stands with the front of the body this far west of a plane. */
    private static void to(final Scene s, final double plane, final double gap) {
        s.stands(s.level, new Vec3(plane - s.who.player().getBbWidth() / 2 - gap, s.at.getY(), s.at.getZ() + 0.5));
    }
}
