package dev.acemagex.anneal.test;

import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.HearthBlock;
import dev.acemagex.anneal.station.HearthEntity;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The rows of the hearth's fuel, beside {@link Rows}. The numbers they expect are those the shipped files give, not read from them. */
final class HearthRows {

    /** The ticks one stick burns here. */
    private static final int STICK = 33;

    private HearthRows() {
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("hearth-out", HearthRows::out);
        rows.put("hearth-hands", HearthRows::hands);
        rows.put("hearth-fed", HearthRows::fed);
        rows.put("hearth-copied", HearthRows::copied);
    }

    /** The row's hearth with nothing in it, its fuel included. */
    private static HearthEntity dark(final Scene s) {
        s.level.setBlock(s.hearthPos(), AnnealBlocks.FORGE_HEARTH.get().defaultBlockState(), 3);
        return (HearthEntity) s.level.getBlockEntity(s.hearthPos());
    }

    private static boolean lit(final Scene s) {
        return s.level.getBlockState(s.hearthPos()).getValue(HearthBlock.LIT);
    }

    private static double inFire(final double from, final double ticks) {
        return 980 + (from - 980) * Math.exp(-ticks / 100);
    }

    private static double inAir(final double from, final double ticks) {
        return 20 + (from - 20) * Math.exp(-ticks / 600);
    }

    private static double degrees(final Scene s, final HearthEntity hearth) {
        return Rows.reading(s, hearth).now().degrees();
    }

    /** Without fuel a piece cools as in still air; fuel laid in heats it from then on, for as long as it burns; and with nothing in the fire none is used. */
    private static void out(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final HearthEntity hearth = dark(s);
        hearth.lay(Rows.piece(s, 500, 0, 0, 0));
        final long laid = s.level.getGameTime();
        s.later(20, () -> {
            final double cold = degrees(s, hearth);
            s.near(inAir(500, s.level.getGameTime() - laid), cold, 1e-6, "in a hearth without fuel");
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(hearth.extra() == 0 && !lit(s), "the bellows drove a fire that is out");
            hearth.setFuel(new ItemStack(Items.STICK, 2));
            final long fed = s.level.getGameTime();
            s.check(lit(s), "fuel lit nothing");
            s.near(cold, degrees(s, hearth), 1e-6, "as the fuel goes in");
            s.later(20, () -> s.near(inFire(cold, s.level.getGameTime() - fed), degrees(s, hearth), 1e-6, "over the first stick"));
            s.later(100, () -> {
                final double hot = inFire(cold, 2 * STICK);
                s.near(inAir(hot, s.level.getGameTime() - fed - 2 * STICK), degrees(s, hearth), 1e-6, "after two sticks");
                s.check(hearth.fuel().isEmpty() && !lit(s), "it burns on without fuel: " + Scene.at(hearth));
                final double again = degrees(s, hearth);
                hearth.setFuel(new ItemStack(Items.STICK, 3));
                s.later(10, () -> {
                    s.near(inFire(again, 10), degrees(s, hearth), 1e-6, "ten ticks after new fuel");
                    hearth.clear();
                    final long left = hearth.lasts();
                    s.check(hearth.fuel().getCount() == 2 && left == 3 * STICK - 10, "ten ticks of three sticks do not leave " + Scene.at(hearth));
                    s.later(60, () -> {
                        hearth.lay(Rows.piece(s, 500, 0, 0, 0));
                        s.check(lit(s) && hearth.lasts() == left, "with nothing in it the fire used fuel: " + Scene.at(hearth));
                        s.ok("");
                    });
                });
            });
        });
    }

    /** The main hand's fuel goes in before the blank in the other, the key that laid the last one does nothing more, and a bow never goes in; sneaking with an empty hand lifts the piece first and then the fuel; and a hearth that is taken away drops its fuel once. */
    private static void hands(final Scene s) {
        final FakePlayer p = s.smith("anneal_a");
        final HearthEntity hearth = dark(s);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHARCOAL, 2));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(AnnealItems.BLADE_BLANK.get()));
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.check(hearth.fuel().getCount() == 1 && p.getMainHandItem().getCount() == 1 && hearth.held().isEmpty(), "a press did not lay in one charcoal: " + Scene.at(hearth));
        s.check(lit(s), "charcoal lit nothing");
        s.later(4, () -> {
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(hearth.fuel().getCount() == 2 && p.getMainHandItem().isEmpty(), "the key held on did not lay in the other: " + Scene.at(hearth));
            s.later(4, () -> holdsOn(s, p, hearth, 3));
        });
    }

    /** The key that laid the last charcoal, still down: neither the blank in the other hand goes in nor, with that hand empty, do the bellows move. */
    private static void holdsOn(final Scene s, final FakePlayer p, final HearthEntity hearth, final int more) {
        final ItemStack blank = p.getOffhandItem();
        if (more % 2 == 0) p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        s.use(p, s.hearthPos(), Direction.SOUTH);
        if (more % 2 == 0) p.setItemInHand(InteractionHand.OFF_HAND, blank);
        s.check(hearth.held().isEmpty() && !p.getOffhandItem().isEmpty() && hearth.extra() == 0, "the key that laid the last fuel did more: " + Scene.at(hearth));
        if (more > 0) {
            s.later(4, () -> holdsOn(s, p, hearth, more - 1));
            return;
        }
        s.later(8, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(p.getMainHandItem().getCount() == 1 && hearth.fuel().getCount() == 2, "another fuel went in: " + Scene.at(hearth));
            s.later(8, () -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                s.use(p, s.hearthPos(), Direction.SOUTH);
                s.check(p.getMainHandItem().is(Items.BOW) && hearth.fuel().is(Items.CHARCOAL), "the bow burnt: " + Scene.at(hearth));
                s.check(!hearth.held().isEmpty() && p.getOffhandItem().isEmpty(), "the blank was not laid in: " + Scene.at(hearth));
                s.later(8, () -> sneaks(s, p, hearth));
            });
        });
    }

    private static void sneaks(final Scene s, final FakePlayer p, final HearthEntity hearth) {
        hearth.setFuel(new ItemStack(Items.CHARCOAL, 5));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        p.setShiftKeyDown(true);
        s.use(p, s.hearthPos(), Direction.SOUTH);
        s.check(hearth.held().isEmpty() && !p.getMainHandItem().isEmpty() && hearth.fuel().getCount() == 5, "the piece did not come out before the fuel: " + Scene.at(hearth));
        s.later(4, () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            s.use(p, s.hearthPos(), Direction.SOUTH);
            s.check(hearth.fuel().getCount() == 5, "the key that lifted the piece went on to the fuel");
            s.later(8, () -> {
                s.use(p, s.hearthPos(), Direction.SOUTH);
                p.setShiftKeyDown(false);
                s.check(hearth.fuel().isEmpty() && p.getMainHandItem().is(Items.CHARCOAL) && p.getMainHandItem().getCount() == 5, "the fuel did not come out: " + Scene.at(hearth) + ", in hand " + p.getMainHandItem());
                hearth.setFuel(new ItemStack(Items.CHARCOAL, 3));
                s.level.setBlock(s.hearthPos(), Blocks.STONE.defaultBlockState(), 3);
                s.check(s.dropped(Items.CHARCOAL) == 3, s.dropped(Items.CHARCOAL) + " charcoal fell from a hearth taken away, not 3");
                s.check(s.level.getBlockState(s.hearthPos()).is(Blocks.STONE), "the hearth stands there again");
                s.ok("");
            });
        });
    }

    /** One saved in a world whose clock is far ahead and placed here as a structure is, dark and with fuel in it: its fire, its fuel and its piece go on from there, and nobody has pulled its bellows here. */
    private static void copied(final Scene s) {
        final HearthEntity there = dark(s);
        final long ahead = s.level.getGameTime() + 1_000_000;
        there.setFuel(new ItemStack(Items.CHARCOAL, 3));
        there.lay(AnnealItems.piece(new PieceState(Rows.BLADE, new Piece(700, ahead, 0, 1, false, 2, 0, Piece.UNTOLD, Quenched.NEVER))));
        final CompoundTag saved = there.saveWithFullMetadata(s.level.registryAccess());
        saved.putLong("at", ahead);
        saved.putLong("pulled", ahead);
        saved.putDouble("extra", 300);
        final BlockPos pos = s.hearthPos().above(2);
        s.level.setBlock(pos, AnnealBlocks.FORGE_HEARTH.get().defaultBlockState(), 3);
        final HearthEntity here = (HearthEntity) s.level.getBlockEntity(pos);
        here.loadWithComponents(saved, s.level.registryAccess());
        final long placed = s.level.getGameTime();
        s.later(50, () -> {
            final long gone = s.level.getGameTime() - placed;
            // it may have begun a tick later; standing still for one look more is 3.4
            s.near(inFire(700, gone), degrees(s, here), 2.5, gone + " ticks after it was placed");
            s.check(Math.abs(here.lasts() + gone - 3 * 533) <= 1, "its fuel did not burn from there: " + here.lasts() + " ticks left");
            s.check(s.level.getBlockState(pos).getValue(HearthBlock.LIT), "it burns and shows no fire");
            s.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            s.ok("");
        });
    }

    /** A hopper above and one below, and a machine that clicks: fuel goes in at any time, no blank does, and out comes only what a fuel left behind. */
    private static void fed(final Scene s) {
        final HearthEntity hearth = dark(s);
        final BlockPos pos = s.hearthPos();
        for (final BlockPos at : new BlockPos[] {pos.above(), pos.below()}) s.level.setBlock(at, Blocks.HOPPER.defaultBlockState(), 3);
        final Container above = (Container) s.level.getBlockEntity(pos.above());
        final Container below = (Container) s.level.getBlockEntity(pos.below());
        above.setItem(0, new ItemStack(AnnealItems.BLADE_BLANK.get(), 2));
        above.setItem(1, new ItemStack(Items.CHARCOAL, 4));
        hearth.lay(Rows.piece(s, 500, 0, 0, 0));
        // the first of the four is burning then
        s.until(200, () -> above.getItem(1).isEmpty() && hearth.fuel().getCount() == 3, "the hopper to feed it", () -> {
            s.check(hearth.fuel().is(Items.CHARCOAL) && lit(s) && degrees(s, hearth) > 510, "it heats nothing: " + Scene.at(hearth));
            s.check(above.getItem(0).getCount() == 2, "the hopper laid a blank in");
            s.check(below.isEmpty() && !hearth.held().isEmpty(), "the hopper below took " + below.getItem(0));
            final FakePlayer m = s.smith("a_machine"); // no smith of the rows, by its name
            m.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHARCOAL, 3));
            s.use(m, pos, Direction.SOUTH);
            s.use(m, pos, Direction.SOUTH);
            s.check(hearth.fuel().getCount() == 5 && m.getMainHandItem().getCount() == 1, "two clicks of a machine did not lay in two: " + Scene.at(hearth));
            s.check(!hearth.held().isEmpty() && hearth.extra() == 0, "a machine did more than feed the fire: " + Scene.at(hearth));
            hearth.setFuel(new ItemStack(Items.BUCKET));
            s.until(100, () -> below.getItem(0).is(Items.BUCKET), "the empty bucket to come out", () -> {
                s.check(hearth.fuel().isEmpty() && !hearth.held().isEmpty() && lit(s), "the piece or the fire went with it: " + Scene.at(hearth));
                s.ok("");
            });
        });
    }
}
