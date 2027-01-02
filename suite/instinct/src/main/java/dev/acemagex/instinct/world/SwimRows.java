package dev.acemagex.instinct.world;

import static dev.acemagex.instinct.world.Rows.check;

import dev.acemagex.instinct.way.Leg;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** The rows of one that swims (test switch only): a vindicator, whose pool is four deep between walls, level with the ground at both ends. */
final class SwimRows {
    /** Where the pool's bed and its surface are over the strip, and how deep the creature floats: 0.7 of its height. */
    private static final double BED = 0;
    private static final double TOP = 4;
    private static final double FLOATS = TOP - 0.7 * 1.95;
    /** Ticks after which every map has the land as it is now. */
    private static final int KNOWN = 25;

    private final Rows rows;
    private final Minds minds;

    SwimRows(final Rows rows, final Minds minds) {
        this.rows = rows;
        this.minds = minds;
    }

    void into(final Map<String, Consumer<Rows.Script>> all) {
        all.put("way-swims", this::swims);
        all.put("way-dips", this::dips);
        all.put("way-air", this::air);
        all.put("way-roofed", this::roofed);
        all.put("way-falls", this::falls);
    }

    /** Ground four high, down to the strip by a ledge, with a pool in it from one block to another that nobody gets round. */
    private static void pool(final Rows.Plot plot, final int from, final int to) {
        plot.fill(0, 30, 1, 4, Blocks.STONE);
        plot.fill(31, 32, 1, 2, Blocks.STONE);
        plot.fill(from, to, 5, 7, Blocks.STONE);
        for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(from, 1, 1), plot.origin.offset(to, 7, 7))) plot.level.setBlock(b, (b.getY() - plot.origin.getY() > 4 ? Blocks.AIR : Blocks.WATER).defaultBlockState(), 2);
    }

    private static double x(final Rows.Plot plot, final Mob mob) {
        return mob.getX() - plot.at(0).x;
    }

    private static double y(final Rows.Plot plot, final Mob mob) {
        return mob.getY() - plot.at(0).y;
    }

    /** At rest there: what it ran with before would carry it on through the water. */
    private static void put(final Mob mob, final Vec3 at) {
        mob.setPos(at);
        mob.setDeltaMovement(Vec3.ZERO);
    }

    private static boolean dived(final Mob mob) {
        return mob.isEyeInFluid(FluidTags.WATER);
    }

    /** It swims over the pool by the first way it finds, with its head out of the water, and gets out at the far bank; put on the bed it comes up, floats while nobody calls it, and gets out from there too, and where the game's own way-finding has it go. */
    private void swims(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] low = {99};
        final double[] from = {13};
        final int[] ticks = new int[2];
        final BooleanSupplier over = () -> {
            final double x = x(plot, mob[0]);
            if (x > from[0] && x < 19) {
                low[0] = Math.min(low[0], y(plot, mob[0]));
                ticks[0]++;
                if (dived(mob[0])) ticks[1]++;
            }
            return x > 21.5 && mob[0].onGround();
        };
        s.run(() -> {
            pool(plot, 10, 20);
            mob[0] = plot.put(EntityType.VINDICATOR, plot.at(6).add(0, TOP, 0), m -> { });
            plot.join("past the pool", 36);
        }).after(KNOWN, () -> minds.call(mob[0], plot.players.get(0).player)).when("it to be over the pool", 400, over, () -> {
            check(y(plot, mob[0]) > TOP - 0.1, () -> "it is out at " + y(plot, mob[0]));
            check(low[0] > FLOATS - 0.3 && low[0] < FLOATS + 0.3, () -> "it swam at " + low[0] + ", not at " + FLOATS);
            check(ticks[1] == 0, () -> "its head was under water for " + ticks[1] + " ticks");
            check(ticks[0] > 30 && ticks[0] < 90, () -> "it took " + ticks[0] + " ticks for six blocks");
            check(rows.life(mob[0]).looks == 1, () -> "it looked for " + rows.life(mob[0]).looks + " ways");
            minds.call(mob[0], null);
        }).when("it to be calm", 40, () -> rows.state(mob[0]).equals("calm"), () -> put(mob[0], plot.at(15.5))).after(100, () -> {
            check(Math.abs(y(plot, mob[0]) - FLOATS) < 0.15, () -> "it does not float where nobody calls it: it is at " + y(plot, mob[0]));
            check(Math.abs(x(plot, mob[0]) - 15.5) < 0.5, () -> "it drifted to " + x(plot, mob[0]));
            put(mob[0], plot.at(12.5));
            low[0] = 99;
            from[0] = 16.5; // it comes up as it goes, and is up by there
            ticks[1] = 0;
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to be out from the bed", 400, over, () -> {
            check(y(plot, mob[0]) > TOP - 0.1, () -> "it is out at " + y(plot, mob[0]));
            check(low[0] > FLOATS - 0.3 && ticks[1] == 0, () -> "four blocks on it was still at " + low[0] + ", and under water for " + ticks[1] + " ticks");
        }).when("it to be there", 300, () -> rows.state(mob[0]).equals("there"), () -> put(mob[0], plot.at(17.5).add(0, FLOATS, 0))).after(5, () -> {
            final Vec3 to = plot.at(24.5);
            check(mob[0].getNavigation().moveTo(to.x, to.y + TOP, to.z, 1), () -> "the game finds no way out of the pool");
        }).when("the game's way-finding to have it out", 200, () -> x(plot, mob[0]) > 21.5 && mob[0].onGround(), () -> { });
    }

    /** Where rock lies on the water it fills its lungs, goes under that, and comes up behind it, also with little air left on the way; to somebody on the bed it dives, and comes up once they are gone. */
    private void dips(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] air = {-1, 999};
        final boolean[] told = new boolean[2];
        final Vec3 at = plot.at(25.5);
        final Runnable stays = () -> {
            p[0].player.teleportTo(at.x, at.y, at.z); // where they are, whatever the water does with them
            p[0].player.setAirSupply(p[0].player.getMaxAirSupply());
        };
        s.run(() -> {
            pool(plot, 8, 27);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(14, 4, 1), plot.origin.offset(18, 7, 7))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            mob[0] = plot.put(EntityType.VINDICATOR, plot.at(4).add(0, TOP, 0), m -> { });
            p[0] = plot.join("past the rock", 36);
        }).after(KNOWN, () -> minds.call(mob[0], p[0].player)).when("it to be out behind the rock", 600, () -> {
            final double x = x(plot, mob[0]);
            if (!told[0] && x > 12 && !dived(mob[0])) {
                told[0] = true;
                mob[0].setAirSupply(150);
            }
            if (told[0] && air[0] < 0 && dived(mob[0])) air[0] = mob[0].getAirSupply();
            if (!told[1] && x > 15.5) {
                told[1] = true;
                check(dived(mob[0]), () -> "it is not under the rock: " + plot.say());
                mob[0].setAirSupply(95);
            }
            air[1] = Math.min(air[1], mob[0].getAirSupply());
            return x > 28.5 && mob[0].onGround();
        }, () -> {
            check(air[0] > 290, () -> "it dived with " + air[0] + " of its air");
            check(air[1] > 0, () -> "it ran out of air");
            minds.call(mob[0], null);
        }).when("it to be calm", 40, () -> rows.state(mob[0]).equals("calm"), () -> {
            stays.run();
            minds.call(mob[0], p[0].player);
        }).when("it to be with them on the bed", 400, () -> {
            stays.run();
            return rows.state(mob[0]).equals("there");
        }, () -> {
            check(dived(mob[0]) && y(plot, mob[0]) < BED + 2 && Math.abs(x(plot, mob[0]) - 25.5) < 2.6, () -> "it is not with them: " + plot.say());
            check(rows.life(mob[0]).airborne == 0 && rows.life(mob[0]).fell == 0, () -> "going down there counts as a fall of " + rows.life(mob[0]).fell);
            minds.call(mob[0], null);
        }).after(80, () -> check(Math.abs(y(plot, mob[0]) - FLOATS) < 0.15, () -> "it did not come up: it is at " + y(plot, mob[0])));
    }

    /** In a flooded tunnel, where it cannot go straight up, it goes back to where it can before its air is gone: while its state has it stand in there, and on its way to somebody when that runs low. */
    private void roofed(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final int[] air = {999};
        final Vec3 at = plot.at(25.5);
        final Runnable stays = () -> {
            p[0].player.teleportTo(at.x, at.y, at.z);
            p[0].player.setAirSupply(p[0].player.getMaxAirSupply());
            air[0] = Math.min(air[0], mob[0].getAirSupply());
        };
        final BooleanSupplier with = () -> {
            stays.run();
            return rows.state(mob[0]).equals("there") && x(plot, mob[0]) > 20;
        };
        final BooleanSupplier breathes = () -> {
            stays.run();
            return x(plot, mob[0]) < 14.5 && !dived(mob[0]);
        };
        s.run(() -> {
            pool(plot, 8, 27);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(14, 4, 1), plot.origin.offset(27, 7, 7))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            mob[0] = plot.put(EntityType.VINDICATOR, plot.at(4).add(0, TOP, 0), m -> { });
            p[0] = plot.join("in the tunnel", 25.5);
        }).when("its land to be known", KNOWN + 5, () -> {
            stays.run();
            return mob[0].tickCount > KNOWN;
        }, () -> minds.call(mob[0], p[0].player)).when("it to be with them", 500, with, () -> {
            check(dived(mob[0]), () -> "it is in no water: " + plot.say());
            minds.call(mob[0], null);
            mob[0].setAirSupply(140);
        }).when("it to be back for air", 200, breathes, () -> check(air[0] > 0, () -> "nobody had it go for air, and it ran out of that")).when("it to have its air again, and to be calm", 120, () -> {
            stays.run();
            return mob[0].getAirSupply() >= mob[0].getMaxAirSupply() && rows.state(mob[0]).equals("calm");
        }, () -> minds.call(mob[0], p[0].player)).when("it to be on its way to them", 200, () -> {
            stays.run();
            return dived(mob[0]) && x(plot, mob[0]) > 17;
        }, () -> mob[0].setAirSupply(80)).when("it to turn back for air", 120, breathes, () -> check(air[0] > 20, () -> "on its way it had " + air[0] + " of its air left"))
                .when("it to be with them again", 500, with, () -> { });
    }

    /** Water that falls carries it nowhere: it stands in that, and goes through it, on the ground; where it falls into a pool, it swims through that at the surface. */
    private void falls(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final double[] high = {0};
        final double[] low = {99};
        final String[] dives = new String[1];
        final BooleanSupplier past = () -> {
            high[0] = Math.max(high[0], y(plot, mob[0]));
            return x(plot, mob[0]) > 15;
        };
        s.run(() -> {
            for (final int z : new int[] {2, 6}) {
                for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(3, 1, z), plot.origin.offset(26, 3, z))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            }
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(11, 9, 2), plot.origin.offset(13, 9, 6))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(12, 1, 3), plot.origin.offset(12, 9, 5))) plot.level.setBlock(b, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, b.getY() - plot.origin.getY() == 9 ? 0 : 8), 2);
            mob[0] = plot.put(EntityType.VINDICATOR, plot.at(12.5), m -> { });
            plot.join("past the fall", 22);
        }).when("it to have stood there", 65, () -> {
            past.getAsBoolean();
            return mob[0].tickCount > 60;
        }, () -> {
            check(mob[0].isInWater() || x(plot, mob[0]) < 11, () -> "no water falls there: " + plot.say());
            check(high[0] < 0.6, () -> "it rose to " + high[0] + " in the fall");
            put(mob[0], plot.at(6.5));
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to be past the fall", 200, past, () -> {
            check(high[0] < 1.1, () -> "it went up to " + high[0] + " in the fall");
            check(rows.life(mob[0]).looks == 1, () -> "it looked for " + rows.life(mob[0]).looks + " ways");
            minds.call(mob[0], null);
            pool(plot, 10, 20);
            for (final int z : new int[] {1, 2, 6, 7}) for (int y = 1; y < 8; y++) plot.level.setBlock(plot.origin.offset(12, y, z), Blocks.STONE.defaultBlockState(), 2); // no way beside it
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(12, 5, 3), plot.origin.offset(12, 8, 5))) plot.level.setBlock(b, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8), 2);
            final Vec3 to = plot.at(28.5).add(0, TOP, 0);
            plot.players.get(0).player.teleportTo(to.x, to.y, to.z);
            put(mob[0], plot.at(6).add(0, TOP, 0));
        }).after(KNOWN * 2, () -> {
            final FluidState is = plot.level.getFluidState(plot.origin.offset(12, 5, 4));
            check(is.is(FluidTags.WATER) && !is.isSource(), () -> "no water falls into the pool");
            minds.call(mob[0], plot.players.get(0).player);
        }).when("it to be over the pool", 400, () -> {
            final double x = x(plot, mob[0]);
            if (x > 11 && x < 19) low[0] = Math.min(low[0], y(plot, mob[0]));
            final Walks way = rows.life(mob[0]).walker();
            if (way != null && way.journey() != null) for (final Leg leg : way.journey().legs()) if (leg.way().name.equals("under")) dives[0] = plot.say();
            return x > 21.5 && mob[0].onGround();
        }, () -> {
            check(dives[0] == null, () -> "it dives where water falls into the pool: " + dives[0]);
            check(low[0] > FLOATS - 0.3, () -> "where water falls into the pool it went down to " + low[0]);
        });
    }

    /** On its way under water it comes up when its air runs low, stays until it has all of it, and dives again. */
    private void air(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] mob = new Mob[1];
        final StandIn[] p = new StandIn[1];
        final Vec3 at = plot.at(25.5);
        final BooleanSupplier stays = () -> {
            p[0].player.teleportTo(at.x, at.y, at.z);
            p[0].player.setAirSupply(p[0].player.getMaxAirSupply());
            return true;
        };
        s.run(() -> {
            pool(plot, 8, 27);
            mob[0] = plot.put(EntityType.VINDICATOR, plot.at(24), m -> { });
            p[0] = plot.join("on the bed", 25.5);
        }).when("its land to be known", KNOWN + 5, () -> stays.getAsBoolean() && mob[0].tickCount > KNOWN, () -> {
            put(mob[0], plot.at(10));
            minds.call(mob[0], p[0].player);
        }).when("it to be on its way down there", 200, () -> stays.getAsBoolean() && dived(mob[0]) && x(plot, mob[0]) > 14 && y(plot, mob[0]) < BED + 2.2, () -> mob[0].setAirSupply(60))
                .when("it to come up for air", 60, () -> stays.getAsBoolean() && !dived(mob[0]), () -> check(mob[0].getAirSupply() > 0, () -> "it came up with none left"))
                .when("it to dive again", 120, () -> stays.getAsBoolean() && dived(mob[0]), () -> check(mob[0].getAirSupply() > 290, () -> "it dived again with " + mob[0].getAirSupply()))
                .when("it to be with them", 300, () -> stays.getAsBoolean() && rows.state(mob[0]).equals("there"), () -> check(y(plot, mob[0]) < BED + 2, () -> "it is not with them: " + plot.say()));
    }
}
