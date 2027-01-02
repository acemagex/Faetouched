package platelook;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.station.AnvilEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The pattern at the anvil's foot: laid, swapped and lifted by hand, what the smith reads, and whether three of them can be told apart from three blocks away. */
final class Patterns extends Scene {

    private static final String PICKAXE = "faetouched:pattern_pickaxe_head", AXE = "faetouched:pattern_axe_head", BLADE = "anneal:blade_pattern";
    private static final String[] THREE = {BLADE, PICKAXE, AXE};

    Patterns(final Driver d) {
        super(d);
    }

    @Override
    void script() {
        d.command("fill -9 -61 -12 12 -61 9 minecraft:smooth_stone");
        d.command("setblock 0 -60 0 anneal:smiths_anvil[facing=south]");
        d.ticks(20);
        there("the pack's two heads load beside the blade", () -> AnnealData.server().allOfBlank(item("anneal:blade_blank")).size() == 3);
        none();
        laid();
        struck();
        lifted();
        apart("");
        d.command("time set midnight");
        d.ticks(10);
        apart("-at-night");
        d.command("time set 5000");
        sides();
        d.client(() -> Driver.shaders(true));
        d.ticks(100);
        apart("-shaders");
        d.client(() -> Driver.shaders(false));
        d.ticks(40);
    }

    private void none() {
        hold("anneal:smiths_hammer");
        before(1.6);
        d.server(() -> anvil().lay(hot()));
        d.ticks(5);
        aimAtTop();
        click(ATTACK);
        there("with no pattern the hammer does nothing", () -> piece().blows() == 0 && piece().cracks() == 0);
        shoot("p01-no-pattern-and-told-so");
    }

    private void laid() {
        hold(PICKAXE);
        aimAtTop();
        click(USE);
        there("a click with the pattern stands it at the foot", () -> anvil().pattern().is(item(PICKAXE)) && anvil().side() == Direction.SOUTH && !anvil().held().isEmpty());
        d.ticks(5);
        shoot("p02-pickaxe-head-laid");
        hold(AXE);
        aimAtTop();
        click(USE);
        there("the next one takes its place, and it comes back", () -> anvil().pattern().is(item(AXE)) && Driver.player().getInventory().contains(s -> s.is(item(PICKAXE))));
        d.ticks(5);
        shoot("p03-axe-head-laid");
    }

    private void struck() {
        hold("anneal:smiths_hammer");
        d.server(() -> anvil().lay(hot()));
        d.ticks(5);
        aimAtTop();
        shoot("p04-open-it-looks-like-the-blank");
        click(ATTACK);
        there("the first good blow makes it an axe head", () -> anvil().held().get(AnnealItems.PIECE_STATE.get()).work().equals(ResourceLocation.parse("faetouched:axe_head")) && piece().blows() == 1);
        d.ticks(4);
        shoot("p05-struck-it-looks-like-an-axe-head");
    }

    private void lifted() {
        d.server(() -> Driver.player().getInventory().clearContent());
        d.ticks(5);
        d.client(() -> mc.options.keyShift.setDown(true));
        d.ticks(4);
        aimAtTop();
        click(USE);
        there("the gesture lifts the piece first", () -> anvil().held().isEmpty() && anvil().pattern().is(item(AXE)));
        d.server(() -> Driver.player().getInventory().clearContent());
        d.ticks(8);
        click(USE);
        there("and then the pattern", () -> anvil().pattern().isEmpty() && Driver.player().getInventory().contains(s -> s.is(item(AXE))));
        d.client(() -> mc.options.keyShift.setDown(false));
        d.server(() -> Driver.player().getInventory().clearContent());
        d.ticks(5);
    }

    /** Three anvils side by side, a pattern each, seen from three blocks away. */
    private void apart(final String when) {
        for (int i = 0; i < 3; i++) stand(new BlockPos(2 * i - 2, -60, -5), THREE[i], Direction.SOUTH);
        d.command("tp @s 0.5 -60 -0.95 180 20");
        d.ticks(8);
        aim(() -> new Vec3(0.5, -59.6, -4));
        shoot("p06-three-blocks-away" + when);
    }

    /** One on each side of an anvil, from above, and one a block away: how it leans and whether it stands in the wood or the ground. */
    private void sides() {
        final Direction[] all = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < 4; i++) stand(new BlockPos(2 * i - 3, -60, -9), AXE, all[i]);
        d.command("fill -9 -60 -5 9 -60 -5 minecraft:air");
        d.command("setblock 0 -60 -6 minecraft:smooth_stone");
        d.command("tp @s 0.5 -59 -5.5 180 40");
        d.ticks(8);
        aim(() -> new Vec3(0.5, -60, -8.5));
        shoot("p07-north-east-south-west");
        d.command("tp @s 3.9 -60 -7.1 115 35");
        d.ticks(8);
        aim(() -> new Vec3(1.5, -59.7, -8));
        shoot("p08-from-the-side");
        d.command("setblock 0 -60 -6 minecraft:air");
    }

    private void stand(final BlockPos pos, final String pattern, final Direction side) {
        d.command("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " anneal:smiths_anvil[facing=south]");
        d.server(() -> ((AnvilEntity) Driver.player().serverLevel().getBlockEntity(pos)).setPattern(new ItemStack(item(pattern)), side));
    }

    /** A blank out of the fire that nothing has shaped yet. */
    private static ItemStack hot() {
        final ResourceLocation open = AnnealData.server().ofBlank(item("anneal:blade_blank")).orElseThrow();
        return AnnealItems.piece(new PieceState(open, new Piece(1080, Driver.player().level().getGameTime(), 0, 0, true, 0, 0, Piece.UNTOLD, Quenched.NEVER)));
    }

    private void aimAtTop() {
        aim(() -> Vec3.atBottomCenterOf(ANVIL).add(0, 0.95, 0));
    }
}
