package platelook;

import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.heddle.api.PatternBoard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The pattern board beside the anvil: set up, hung, picked from and read, on a wall and on its feet, with the game's own mouse handler. */
final class Boards extends Scene {

    private static final String PICKAXE = "faetouched:pattern_pickaxe_head", AXE = "faetouched:pattern_axe_head", BLADE = "anneal:blade_pattern";
    private static final String BOARD = "handandhearth:pattern_board";
    /** On the wall, one to the right of the anvil. */
    private static final BlockPos HUNG = new BlockPos(1, -60, 0), STANDS = new BlockPos(-2, -60, 0);

    Boards(final Driver d) {
        super(d);
    }

    @Override
    void script() {
        d.command("fill -9 -61 -12 12 -61 9 minecraft:smooth_stone");
        d.command("fill -1 -60 -1 2 -58 -1 minecraft:stone_bricks");
        d.command("setblock 0 -60 0 anneal:smiths_anvil[facing=south]");
        d.ticks(20);
        setUp();
        hang();
        pick();
        last();
        seen("");
        d.command("time set midnight");
        d.ticks(10);
        seen("-at-night");
        d.command("time set 5000");
        d.client(() -> Driver.shaders(true));
        d.ticks(100);
        seen("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(40);
        standing();
        sides();
    }

    /** Set against the wall it hangs there, and the anvil is outlined. */
    private void setUp() {
        hold(BOARD);
        stand(1.0, 2.2);
        aim(() -> new Vec3(1.5, -59.5, 0));
        click(USE);
        there("the board hangs on the wall", () -> board(HUNG) != null);
        shoot("b01-set-up-the-anvil-is-outlined");
        d.ticks(40);
        shoot("b02-empty");
    }

    private void hang() {
        final String[] all = {BLADE, PICKAXE, AXE};
        for (int k = 0; k < 3; k++) {
            hold(all[k]);
            aim(peg(HUNG, k));
            if (k == 0) {
                d.ticks(5);
                shoot("b03-the-ghost-of-a-held-one");
            }
            click(USE);
        }
        there("three hang side by side", () -> board(HUNG).hangs(0).is(item(BLADE)) && board(HUNG).hangs(1).is(item(PICKAXE)) && board(HUNG).hangs(2).is(item(AXE)));
        away();
        aim(peg(HUNG, 1));
        d.ticks(10);
        shoot("b04-three-hang-and-nothing-is-said");
    }

    private void pick() {
        hold("anneal:smiths_hammer");
        aim(peg(HUNG, 1));
        click(USE);
        there("a click with the hammer picks it", () -> picked(1) && anvil().pattern().is(item(PICKAXE)));
        d.ticks(8);
        shoot("b05-picked-with-its-words");
        aim(peg(HUNG, 2));
        click(USE);
        there("the next click picks another", () -> picked(2) && !picked(1));
        d.ticks(50);
        aim(() -> new Vec3(0.5, -59.6, 0.3));
        d.ticks(70);
        shoot("b06-the-copy-at-the-foot");
    }

    /** One laid by hand ends the pick and is solid; the next pick gives it back. */
    private void last() {
        hold(BLADE);
        aim(() -> Vec3.atBottomCenterOf(ANVIL).add(0, 0.95, 0));
        click(USE);
        there("laid by hand it ends the pick", () -> anvil().pattern().is(item(BLADE)) && anvil().picked().isEmpty());
        d.ticks(70);
        shoot("b07-laid-by-hand-none-is-pulled-forward");
        aim(peg(HUNG, 1));
        click(USE);
        there("and comes back at the next pick", () -> picked(1) && Driver.player().getInventory().contains(s -> s.is(item(BLADE))));
        d.ticks(5);
        d.server(() -> Driver.player().getInventory().clearContent());
        d.client(() -> mc.options.keyShift.setDown(true));
        d.ticks(5);
        aim(peg(HUNG, 1));
        click(USE);
        d.client(() -> mc.options.keyShift.setDown(false));
        there("sneaking with an empty hand takes it down, and the anvil has none", () -> board(HUNG).hangs(1).isEmpty() && anvil().pattern().isEmpty() && Driver.player().getInventory().contains(s -> s.is(item(PICKAXE))));
        hold(PICKAXE);
        aim(peg(HUNG, 1));
        click(USE);
        d.ticks(8);
        click(USE);
        there("hung up and picked again", () -> picked(1));
    }

    /** From three blocks away, with one picked. */
    private void seen(final String when) {
        stand(0.9, 3.4);
        away();
        aim(() -> new Vec3(1.0, -59.5, 0.2));
        d.ticks(10);
        shoot("b08-three-blocks-away" + when);
    }

    private void standing() {
        hold(BOARD);
        d.command("tp @s -1.5 -60 2.4 180 30");
        d.ticks(6);
        aim(() -> new Vec3(-1.5, -60, 0.5));
        click(USE);
        there("on the ground it stands on its feet", () -> board(STANDS) != null);
        for (int k = 0; k < 6; k++) {
            hold(k % 3 == 0 ? BLADE : k % 3 == 1 ? PICKAXE : AXE);
            aim(standingPeg(k));
            click(USE);
        }
        there("six hang there", () -> {
            for (int k = 0; k < 6; k++) if (board(STANDS).hangs(k).isEmpty()) return false;
            return true;
        });
        hold("anneal:smiths_hammer");
        aim(standingPeg(4));
        click(USE);
        d.ticks(70);
        shoot("b09-six-on-its-feet");
        d.command("tp @s -4.0 -60 1.6 -110 15");
        d.ticks(10);
        aim(() -> new Vec3(-1.5, -59.5, 0.5));
        d.ticks(70);
        shoot("b10-from-the-side");
    }

    /** One facing each way: the patterns hang before the board on all four. */
    private void sides() {
        final Direction[] all = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        d.command("setblock 0 -60 -8 anneal:smiths_anvil[facing=south]");
        for (int i = 0; i < 4; i++) {
            final int x = 2 * i - 3;
            d.command("setblock " + x + " -60 -9 " + BOARD + "[facing=" + all[i].getSerializedName() + ",standing=true]{pegs:[{peg:0b,item:{id:\"" + BLADE + "\",count:1}},{peg:1b,item:{id:\"" + AXE + "\",count:1}}]}");
        }
        d.command("tp @s 0.5 -58 -5.5 180 40");
        d.ticks(12);
        aim(() -> new Vec3(0.5, -59.8, -8.5));
        shoot("b11-north-east-south-west");
    }

    /** At the bare wall for longer than words stand on, so that the board is silent again. */
    private void away() {
        aim(() -> new Vec3(1.5, -57.5, 0));
        d.ticks(70);
    }

    private void stand(final double x, final double z) {
        d.command("tp @s " + x + " -60 " + z + " 180 20");
        d.ticks(8);
    }

    private static PatternBoard board(final BlockPos pos) {
        return Driver.player().serverLevel().getBlockEntity(pos) instanceof final PatternBoard b ? b : null;
    }

    private static boolean picked(final int peg) {
        final AnvilEntity a = anvil();
        return a.picked().filter(p -> p.board().equals(HUNG) && p.peg() == peg).isPresent();
    }

    private static java.util.function.Supplier<Vec3> peg(final BlockPos at, final int peg) {
        return () -> new Vec3(at.getX() + 0.5 + (peg % 3 - 1) * 0.3125, at.getY() + (peg < 3 ? 0.74 : 0.3), at.getZ() + 0.17);
    }

    private static java.util.function.Supplier<Vec3> standingPeg(final int peg) {
        return () -> peg(STANDS, peg).get().add(0, 0, 0.42);
    }
}
