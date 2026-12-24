package dev.acemagex.pollard.test;

import dev.acemagex.pollard.rules.Aim;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.rules.Saw;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.TreeRules;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintStart;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The rows that fell a tree by hand, each on a spot whose tree leans as the row needs. Test only. */
final class FellRows {

    private static final String OAK = "oak";
    private static final int RADIUS = 8;
    private static final int LOGS = 8;
    private static final double A_PIXEL = 1 / 16.0;
    /** The ticks a hold that may not cut is kept up: a cut would show by then. */
    private static final int BARRED = 5;
    private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private FellRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("begun", FellRows::begun);
        rows.put("notched", s -> notched(s, SIDES));
        rows.put("loose", FellRows::loose);
        rows.put("pulled", FellRows::pulled);
        rows.put("wedged", FellRows::wedged);
        rows.put("switched", FellRows::switched);
        rows.put("later", FellRows::later);
        rows.put("barred", FellRows::barred);
        rows.put("unpaid", FellRows::unpaid);
        rows.put("worn", FellRows::worn);
        rows.put("stout", FellRows::stout);
        rows.put("given", FellRows::given);
    }

    // ---- the spots -----------------------------------------------------------------------------------------------------

    private static boolean upright(final Lean lean) {
        return lean.degrees() < Aim.TIPS;
    }

    /** Leans to one of the four sides by at least this much, and by hardly anything beside it. */
    private static Predicate<Lean> straight(final double least) {
        return lean -> {
            final double along = Math.max(Math.abs(lean.east()), Math.abs(lean.south()));
            return lean.degrees() * along >= least && lean.degrees() * Math.min(Math.abs(lean.east()), Math.abs(lean.south())) < 1;
        };
    }

    /** A fresh trunk on a spot that leans so. */
    private static void oak(final Scene s, final Predicate<Lean> leans, final Runnable then) {
        s.move(leans);
        planted(s, then);
    }

    /** A fresh trunk where the last one stood, the work on that one over. */
    private static void planted(final Scene s, final Runnable then) {
        s.lay(() -> {
            // a touch where no tree stands ends the work an earlier row left here
            new Feller(s, "pollard_a", Direction.NORTH).touch();
            s.check(Feller.stint(s).isEmpty(), "the work of an earlier row is not over");
            s.trunk(OAK, RADIUS, LOGS);
            then.run();
        });
    }

    /** It goes over this way within a few ticks: with no wedge to drive the last step ends by itself, a tick later. */
    private static void falls(final Scene s, final Direction way, final String why, final Runnable then) {
        s.until(5, () -> !s.falling().isEmpty(), "the tree to go over: " + why, () -> {
            s.check(s.way() == way, why + ": it falls " + s.way() + ", not " + way);
            s.check(Feller.stint(s).isEmpty(), "it falls and the work on it is not over");
            then.run();
        });
    }

    // ---- beginning -----------------------------------------------------------------------------------------------------

    /** It takes an axe in the hand of one who sneaks, before a tree they may fell: any other click does what it always did, and a no comes before the work and not after it. */
    private static void begun(final Scene s) {
        oak(s, FellRows::upright, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.player.setShiftKeyDown(false);
            s.check(a.touch() instanceof StintStart.NotThis, "a click began a felling with no sneaking");
            a.player.setShiftKeyDown(true);
            a.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            s.check(a.touch() instanceof StintStart.NotThis, "a pickaxe began a felling");
            a.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            Rows.guarded(true);
            final StintStart refused = a.touch();
            Rows.guarded(false);
            s.check(refused instanceof StintStart.Refused, "a felling a guard forbids was begun: " + refused);
            s.check(Feller.stint(s).isEmpty(), "a refused felling left a record");
            a.begin();
            s.ok();
        });
    }

    // ---- the four ways ---------------------------------------------------------------------------------------------------

    /** Notched on a side and sawn from the other until it creaks, it falls to the notch; whoever begins may walk round to another side before the first stroke. It leaves its log that way, and no wood besides, and wears the axe as chopping does. */
    private static void notched(final Scene s, final List<Direction> left) {
        if (left.isEmpty()) {
            s.ok();
            return;
        }
        final Direction side = left.get(0);
        oak(s, FellRows::upright, () -> {
            final Feller a = new Feller(s, "pollard_a", side.getClockWise());
            a.begin();
            a.goTo(side);
            s.check(a.touch() instanceof StintStart.Resumed, "the work was not taken up from another side");
            a.notch(side, true);
            a.goTo(side.getOpposite());
            a.sawToTheCreak(0, () -> falls(s, side, "notched in the " + side, () -> {
                s.check(a.wear() == RADIUS / 2, "the axe is worn by " + a.wear() + ", not " + RADIUS / 2);
                s.fallen(() -> {
                    s.check(!s.stands(), "something of it still stands");
                    final Timber log = s.log().timber().orElseThrow();
                    s.check(log.toward() == side && log.length() == LOGS, "notched in the " + side + " it leaves a log " + log.length() + " long to the " + log.toward());
                    s.gave(Items.OAK_LOG, 0, 0);
                    notched(s, left.subList(1, left.size()));
                });
            }));
        });
    }

    /** One that leans away from its notch stands after the back cut, until as many wedges as its lean asks for are set and driven home; the wedges come back. */
    private static void wedged(final Scene s) {
        oak(s, straight(3), () -> {
            final Lean lean = Lean.at(s.base);
            final Direction side = lean.toward().getOpposite();
            final int wants = new Aim(lean, side, 1).wedges();
            final Feller a = new Feller(s, "pollard_a", side);
            a.begin();
            a.notch(side, true);
            a.goTo(side.getOpposite());
            a.sawToTheCreak(0, () -> s.later(20, () -> {
                s.check(s.falling().isEmpty(), "it leans " + lean.degrees() + " degrees away from its notch and fell without a wedge");
                a.setWedge(0);
                s.check(a.step(Feller.SET_WEDGES).state() == StepState.PENDING && a.wedges() == 0, "a wedge was set by one who has none");
                a.give(wants + 2);
                for (int n = 0; n < wants; n++) {
                    s.check(a.step(Feller.SET_WEDGES).state() == StepState.PENDING, "only " + n + " wedges were asked for, not " + wants);
                    // the same place twice takes one wedge
                    a.setWedge(n);
                    a.setWedge(n);
                }
                a.passed(Feller.SET_WEDGES);
                s.check(a.wedges() == 2, wants + " wedges are set and " + a.wedges() + " of " + (wants + 2) + " are left");
                driven(s, a, wants, 10, () -> falls(s, side, "wedged over", () -> {
                    s.check(a.wedges() == wants + 2, "it fell and " + a.wedges() + " of " + (wants + 2) + " wedges came back");
                    s.ok();
                }));
            }));
        });
    }

    /** A blow on every wedge in turn, until the tree goes. */
    private static void driven(final Scene s, final Feller a, final int wedges, final int left, final Runnable then) {
        if (!s.falling().isEmpty()) {
            then.run();
            return;
        }
        s.check(left > 0, "every wedge was struck ten times and it still stands");
        for (int n = 0; n < wedges; n++) a.strike(n);
        s.later(10, () -> driven(s, a, wedges, left - 1, then));
    }

    /** Sawn right through, it falls as it leans, whatever its notch says, and at once. */
    private static void loose(final Scene s) {
        oak(s, straight(3), () -> {
            final Direction lean = Lean.at(s.base).toward();
            final Feller a = new Feller(s, "pollard_a", lean.getOpposite());
            a.begin();
            a.notch(lean.getOpposite(), true);
            a.goTo(lean);
            a.press();
            s.later(Saw.whole(RADIUS) - 2, () -> {
                s.check(s.falling().isEmpty(), "it fell before it was sawn through");
                falls(s, lean, "its hinge is gone", s::ok);
            });
        });
    }

    /** Leaning hard to a side of its notch, a rough notch lets it go that way and a true one holds it. */
    private static void pulled(final Scene s) {
        oak(s, lean -> straight(3.5).test(lean) && lean.degrees() < 5.5, () -> {
            final Direction lean = Lean.at(s.base).toward();
            final Direction side = lean.getClockWise();
            aimed(s, side, false, lean, "a rough notch does not hold it", () -> planted(s, () -> aimed(s, side, true, side, "a true notch holds it", s::ok)));
        });
    }

    private static void aimed(final Scene s, final Direction side, final boolean true_, final Direction way, final String why, final Runnable then) {
        final Feller a = new Feller(s, "pollard_a", side);
        a.begin();
        a.notch(side, true_);
        a.goTo(side.getOpposite());
        a.sawToTheCreak(0, () -> falls(s, way, why, then));
    }

    // ---- half done -------------------------------------------------------------------------------------------------------

    /** Upright, and leaning whichever way but north: a tree notched in the north that falls there was steered. */
    private static boolean notNorth(final Lean lean) {
        return upright(lean) && lean.toward() != Direction.NORTH;
    }

    /** The axe goes out of the hand while the button is still down: the cut goes no further than the creak, and what is in the hand is not worn. With the axe back it is made. */
    private static void switched(final Scene s) {
        oak(s, FellRows::notNorth, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.begin();
            a.notch(Direction.NORTH, true);
            a.goTo(Direction.SOUTH);
            a.press();
            final ItemStack axe = a.player.getMainHandItem();
            final ItemStack sword = new ItemStack(Items.IRON_SWORD);
            a.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            s.later(Saw.whole(RADIUS) + 5, () -> {
                s.check(s.falling().isEmpty() && a.step(Feller.BACK_CUT).state() == StepState.PENDING, "it was sawn through with a sword");
                s.check(sword.getDamageValue() == 0, "the sword is worn by " + sword.getDamageValue());
                a.player.setItemInHand(InteractionHand.MAIN_HAND, axe);
                a.sawToTheCreak(Saw.whole(RADIUS) - Saw.CREAKS, () -> falls(s, Direction.NORTH, "sawn on with the axe", s::ok));
            });
        });
    }

    /** What one began another may go on with, once the first is gone: let go too early it stands, and so it does when whoever saws walks off, in the creak too; what is sawn stays sawn. */
    private static void later(final Scene s) {
        final int once = 10;
        oak(s, FellRows::notNorth, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            final Feller b = new Feller(s, "pollard_b", Direction.SOUTH);
            a.begin();
            a.notch(Direction.NORTH, true);
            a.goTo(Direction.SOUTH);
            a.press();
            s.later(once, () -> {
                a.letGo();
                s.check(s.falling().isEmpty() && a.step(Feller.BACK_CUT).state() == StepState.PENDING, "let go too early it did not stand");
                sawn(s, a, once, "let go");
                a.press();
                s.check(b.touch() instanceof StintStart.Refused, "somebody else took the saw out of their hands");
                s.later(once, () -> {
                    a.walkOff();
                    sawn(s, a, 2 * once, "gone from");
                    s.later(Saw.whole(RADIUS), () -> {
                        s.check(s.falling().isEmpty(), "it fell with nobody at it");
                        final StintStart taken = b.touch();
                        s.check(taken instanceof StintStart.Resumed, "nobody else can go on with it: " + taken);
                        b.press();
                        s.later(Saw.whole(RADIUS) - 2 * once - Saw.CREAKS / 2, () -> {
                            b.walkOff();
                            sawn(s, b, Saw.whole(RADIUS) - Saw.CREAKS, "gone from in the creak");
                            s.later(Saw.CREAKS, () -> goesOn(s, a));
                        });
                    });
                });
            });
        });
    }

    /** So many ticks of the back cut are done, give or take the one a hold may begin or end in. */
    private static void sawn(final Scene s, final Feller by, final int ticks, final String when) {
        final double done = (1 - by.hinge()) * Saw.whole(RADIUS);
        s.check(Math.abs(done - ticks) <= 1.01, when + ", " + done + " ticks of the cut are kept, not " + ticks);
    }

    /** Left in the creak it still stands, and the next one has all of the creak to let go in. */
    private static void goesOn(final Scene s, final Feller a) {
        s.check(s.falling().isEmpty(), "it fell with nobody at it, left in the creak");
        a.goTo(Direction.SOUTH);
        s.check(a.touch() instanceof StintStart.Resumed, "the one who began it cannot go on with it");
        a.sawToTheCreak(Saw.whole(RADIUS) - Saw.CREAKS, () -> falls(s, Direction.NORTH, "one notched it and two sawed", s::ok));
    }

    /** One who takes up another's half-done tree may not saw it where a guard forbids them to break it: the no comes before the cut. */
    private static void barred(final Scene s) {
        oak(s, FellRows::notNorth, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.begin();
            a.notch(Direction.NORTH, true);
            a.walkOff();
            s.later(1, () -> {
                final Feller b = new Feller(s, "pollard_b", Direction.SOUTH);
                final StintStart taken = b.touch();
                s.check(taken instanceof StintStart.Resumed, "nobody else can go on with it: " + taken);
                Rows.guarded(true);
                b.press();
                Rows.guarded(false);
                // a press refused still counts as an act, so what shows it is the wood: nothing of it is sawn
                s.later(BARRED, () -> {
                    b.letGo();
                    s.check(b.hinge() == 1, "it is sawn by one who may not break it: " + b.hinge() + " of the hinge is left");
                    b.sawToTheCreak(0, () -> falls(s, Direction.NORTH, "sawn once they may", s::ok));
                });
            });
        });
    }

    /** Forbidden only when it is to fall, by a claim that hears nothing but the game's own event, it stands with all the work on it, and falls at the next click once it may. */
    private static void unpaid(final Scene s) {
        oak(s, FellRows::notNorth, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.begin();
            a.notch(Direction.NORTH, true);
            a.goTo(Direction.SOUTH);
            Rows.calledOff(true);
            a.sawToTheCreak(0, () -> s.later(5, () -> {
                Rows.calledOff(false);
                s.check(s.falling().isEmpty() && s.stands(), "it fell though the break was called off");
                s.check(Feller.stint(s).isPresent(), "the break was called off and the work is lost");
                a.passed(Feller.DRIVE);
                final int wear = a.wear();
                a.touch();
                falls(s, Direction.NORTH, "felled once it may be", () -> {
                    s.check(a.wear() == wear, "the axe is worn a second time");
                    s.fallen(() -> {
                        final int length = s.log().timber().orElseThrow().length();
                        s.check(length == LOGS, "felled late it leaves a log " + length + " long");
                        s.ok();
                    });
                });
            }));
        });
    }

    /** The back cut is the last an axe with Fortune can do: what breaks in the fall is given for with that axe all the same. */
    private static void worn(final Scene s) {
        oak(s, FellRows::upright, () -> {
            for (final Direction out : SIDES) s.limb(OAK, LOGS / 2, out, 3, 5);
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            final ItemStack axe = a.player.getMainHandItem();
            axe.enchant(s.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
            axe.setDamageValue(axe.getMaxDamage() - 1);
            a.begin();
            a.notch(Direction.NORTH, true);
            a.goTo(Direction.SOUTH);
            a.sawToTheCreak(0, () -> falls(s, Direction.NORTH, "cut with an axe that broke", () -> {
                s.check(a.player.getMainHandItem().isEmpty(), "the axe did not break, so this shows nothing");
                s.fallen(() -> {
                    // the limb it falls on is 9 sticks, and three quarters more with this axe
                    s.gave(Items.OAK_LOG, 0, 16);
                    s.ok();
                });
            }));
        });
    }

    /** The thickest trunk there is, three blocks across, is notched and sawn on its bark, a block and a half from the middle of the one it is known by. */
    private static void stout(final Scene s) {
        s.move(FellRows::upright);
        s.lay(() -> {
            s.trunk("dark_oak", TreeRules.THICKEST, 6);
            final Bark bark = Trunk.at(s.level, s.base).orElseThrow().bark();
            for (final Direction side : SIDES) {
                s.check(!s.level.getBlockState(BlockPos.containing(bark.at(side, 0, Bark.FLOOR, -A_PIXEL))).isAir(), "its bark in the " + side + " lies in the air");
                s.check(s.level.getBlockState(BlockPos.containing(bark.at(side, 0, Bark.FLOOR, A_PIXEL))).isAir(), "its bark in the " + side + " lies in the wood");
            }
            final Feller a = new Feller(s, "pollard_a", Direction.WEST);
            a.begin();
            a.notch(Direction.WEST, true);
            a.goTo(Direction.EAST);
            a.sawToTheCreak(0, () -> falls(s, Direction.WEST, "a thick trunk notched in the west", () -> s.fallen(() -> {
                s.check(!s.stands(), "something of it still stands");
                s.ok();
            })));
        });
    }

    /** Chopped the ordinary way a half-cut tree falls as today, and the work on it is over by itself; so it is when it is cut off higher up, by hand or by nobody, or through the bark of a thick one, which only whoever works on it may do; and when another tree stands there. */
    private static void given(final Scene s) {
        oak(s, FellRows::upright, () -> {
            final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
            a.begin();
            a.notch(Direction.NORTH, true);
            s.check(a.player.gameMode.destroyBlock(s.base), "whoever fells it may not chop it");
            s.until(20, () -> !s.falling().isEmpty(), "the chopped tree to fall", () -> {
                s.check(s.falling().size() == 1, s.falling().size() + " trees fall, not one");
                over(s, "chopped", () -> s.fallen(() -> {
                    s.gave(Items.OAK_LOG, LOGS, 0);
                    planted(s, () -> cutOff(s));
                }));
            });
        });
    }

    private static void cutOff(final Scene s) {
        final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
        a.begin();
        a.notch(Direction.NORTH, true);
        s.check(a.player.gameMode.destroyBlock(s.base.above(4)), "a trunk under the axe may not be chopped higher up");
        over(s, "cut off higher up", () -> planted(s, () -> {
            final Feller b = new Feller(s, "pollard_a", Direction.NORTH);
            b.begin();
            b.notch(Direction.NORTH, true);
            s.level.removeBlock(s.base.above(4), false);
            over(s, "cut off higher up by nobody", () -> s.lay(() -> throughItsBark(s)));
        }));
    }

    private static void throughItsBark(final Scene s) {
        s.trunk("dark_oak", TreeRules.THICKEST, 6);
        final BlockPos bark = s.base.offset(1, 1, 0);
        final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
        a.begin();
        a.notch(Direction.NORTH, true);
        new Feller(s, "pollard_b", Direction.EAST).player.gameMode.destroyBlock(bark);
        s.later(5, () -> {
            s.check(s.falling().isEmpty(), "somebody chopped down through its bark what another works on");
            a.player.gameMode.destroyBlock(bark);
            s.until(20, () -> !s.falling().isEmpty(), "the tree chopped through its bark to fall", () -> over(s, "chopped through its bark", () -> planted(s, () -> replaced(s))));
        });
    }

    private static void replaced(final Scene s) {
        final Feller a = new Feller(s, "pollard_a", Direction.NORTH);
        a.begin();
        a.notch(Direction.NORTH, true);
        s.trunk("birch", RADIUS, LOGS);
        a.touch();
        s.check(Feller.stint(s).filter(stint -> stint.steps().stream().anyMatch(step -> step.id().equals(Feller.NOTCH) && step.state() == StepState.PASSED)).isEmpty(),
                "another tree stands in its place, and the work on it goes on");
        s.ok();
    }

    /** The work ends within a few ticks, with nobody touching anything. */
    private static void over(final Scene s, final String how, final Runnable then) {
        s.until(5, () -> Feller.stint(s).isEmpty(), "the work on a tree to be over that was " + how, then);
    }
}
