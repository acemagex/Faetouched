package dev.acemagex.pollard.test;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.item.PollardItems;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Saw;
import dev.acemagex.pollard.rules.Worked;
import dev.acemagex.pollard.tree.TreeKind;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A stand-in who fells the row's tree act by act through Stint, as a player's hands would. The steps are the shipped sequence's. Test only. */
final class Feller {

    static final String NOTCH = "notch";
    static final String BACK_CUT = "back_cut";
    static final String SET_WEDGES = "set_wedges";
    static final String DRIVE = "drive";

    private static final double STEP = 0.04;
    /** How far a clumsy stroke strays, away from both cuts: farther than the step forgives, never twice to the same place. */
    private static final double[] ASTRAY = {0.15, 0.25, 0.15, 0.25};
    /** Well inside the ticks the trunk creaks. */
    private static final int HEEDS = Saw.CREAKS / 3;

    private final Scene s;
    final FakePlayer player;
    private int stroke;

    Feller(final Scene s, final String name, final Direction side) {
        this.s = s;
        this.player = s.feller(name, GameType.SURVIVAL, side.getOpposite());
        player.setShiftKeyDown(true);
        goTo(side);
    }

    /** Walks to a side of the trunk. */
    void goTo(final Direction side) {
        final Direction facing = side.getOpposite();
        player.moveTo(s.base.getX() + 0.5 + 3 * side.getStepX(), s.base.getY(), s.base.getZ() + 0.5 + 3 * side.getStepZ(), facing.toYRot(), 0);
    }

    /** Walks away. A stand-in never ticks, and it is on a player's own tick that Heddle sees them gone. */
    void walkOff() {
        player.moveTo(s.base.getX() + 40, s.base.getY(), s.base.getZ() + 40, 0, 0);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    // ---- the stint ---------------------------------------------------------------------------------------------------

    static TargetIdentity tree(final Scene s) {
        return TargetIdentity.of(TreeKind.ID, s.level.dimension(), new TargetId.AtBlock(s.base));
    }

    static Optional<RecordView> stint(final Scene s) {
        return StintApi.records(s.level.getServer()).get(tree(s));
    }

    StepView step(final String id) {
        final RecordView stint = stint(s).orElse(null);
        s.check(stint != null, "no stint is on the tree");
        return stint.steps().stream().filter(step -> step.id().equals(id)).findFirst().orElseThrow(() -> new IllegalStateException("the sequence has no step " + id));
    }

    void passed(final String id) {
        s.check(step(id).state() == StepState.PASSED, "the step " + id + " is " + step(id).state());
    }

    /** What a sneaking click on the foot of the trunk comes to. */
    StintStart touch() {
        return StintApi.stints().touch(player, new Touched.Block(s.base, player.getDirection().getOpposite(), Vec3.atCenterOf(s.base)));
    }

    void begin() {
        final StintStart start = touch();
        s.check(start instanceof StintStart.Begun, "a sneaking click with an axe began nothing: " + start);
    }

    private ActResult act(final String step, final Object act) {
        return StintApi.stints().act(player, tree(s), step, act);
    }

    private void taken(final ActResult result, final String what) {
        s.check(result instanceof ActResult.Taken, what + " was refused: " + result);
    }

    // ---- the acts ----------------------------------------------------------------------------------------------------

    /** Both cuts of the notch from this side: true to their lines, or with four strokes gone astray for each that sits. */
    void notch(final Direction side, final boolean true_) {
        final Bark bark = Trunk.at(s.level, s.base).orElseThrow().bark();
        cut(bark, side, Bark.FLOOR, true_);
        cut(bark, side, Bark.TOP, true_);
        passed(NOTCH);
    }

    private void cut(final Bark bark, final Direction side, final double from, final boolean true_) {
        stroke++;
        for (double along = 0; along <= 1 + STEP; along += STEP / bark.wide()) {
            if (step(NOTCH).state() != StepState.PENDING) return;
            final double share = Math.min(1, along);
            final double right = bark.wide() * (share - 0.5);
            final double up = from + (Bark.FLOOR - from) * share;
            taken(StintApi.stints().trace(player, tree(s), NOTCH, stroke, bark.at(side, right, up, 1 / 32.0)), "a stroke of the axe");
            for (final double astray : true_ ? new double[0] : ASTRAY) {
                if (step(NOTCH).state() != StepState.PENDING) return;
                taken(StintApi.stints().trace(player, tree(s), NOTCH, stroke, bark.at(side, right, from > Bark.FLOOR ? up + astray : up - astray, 1 / 32.0)), "a stroke of the axe");
            }
        }
    }

    void press() {
        taken(act(BACK_CUT, SawStep.Hold.PRESSED), "a hold of the saw");
    }

    /** How much of the hinge the back cut has left, as every client and outcome is told it. */
    double hinge() {
        return step(BACK_CUT).numbers().getOrDefault(Worked.HINGE, 1.0);
    }

    void letGo() {
        taken(act(BACK_CUT, SawStep.Hold.LET_GO), "letting go of the saw");
    }

    /** Saws until the trunk creaks and lets go, so many ticks of the cut being done already. */
    void sawToTheCreak(final int done, final Runnable then) {
        press();
        s.later(Saw.whole(Trunk.at(s.level, s.base).orElseThrow().radius()) - done - Saw.CREAKS + HEEDS, () -> {
            letGo();
            then.run();
        });
    }

    void give(final int wedges) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(PollardItems.FELLING_WEDGE.get(), wedges));
    }

    int wedges() {
        return player.getInventory().countItem(PollardItems.FELLING_WEDGE.get());
    }

    void setWedge(final int n) {
        act(SET_WEDGES, new WedgesStep.Place(n));
    }

    void strike(final int n) {
        StintApi.stints().strike(player, tree(s), DRIVE, WedgesStep.key(n));
    }

    int wear() {
        final ItemStack axe = player.getMainHandItem();
        s.check(axe.is(Items.IRON_AXE), "the axe is gone");
        return axe.getDamageValue();
    }
}
