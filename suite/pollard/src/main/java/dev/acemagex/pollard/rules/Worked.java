package dev.acemagex.pollard.rules;

import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepView;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/**
 * What has been done to a tree by hand, read from its stint: the notch's side and how true it is, how much of the hinge is
 * left, and what it was sawn with. Which way the tree falls follows from this and from how it leans, and from nothing else.
 *
 * @param notch    the side the notch is on; none when no step has cut one
 * @param trueness the share of its strokes that kept to their lines, 0 to 1
 * @param hinge    the share of the hinge that is left, 1 to 0
 * @param fortune  the level of Fortune on the tool that made the back cut; none when no step has made one
 */
public record Worked(Optional<Direction> notch, double trueness, double hinge, OptionalInt fortune) {

    /** A tree nobody has worked on. */
    public static final Worked NOTHING = new Worked(Optional.empty(), 0, 1, OptionalInt.empty());

    /** The step type of the back cut. */
    public static final ResourceLocation SAW = ResourceLocation.fromNamespaceAndPath("pollard", "saw");
    /** What that step tells of the hinge. */
    public static final String HINGE = "hinge";
    /** What that step tells of its tool, once the cut is made. */
    public static final String FORTUNE = "fortune";

    private static final ResourceLocation TRACE = ResourceLocation.fromNamespaceAndPath("stint", "trace");
    private static final String FACE = "face";
    private static final String ACCURACY = "accuracy";

    public static Worked of(final RecordView stint) {
        Optional<Direction> notch = Optional.empty();
        double trueness = 0;
        double hinge = 1;
        OptionalInt fortune = OptionalInt.empty();
        for (final StepView step : stint.steps()) {
            if (step.type().equals(TRACE) && step.numbers().containsKey(FACE)) {
                notch = Optional.of(Direction.from3DDataValue(step.numbers().get(FACE).intValue())).filter(d -> d.getAxis().isHorizontal());
                trueness = Math.clamp(step.numbers().getOrDefault(ACCURACY, 0.0), 0, 1);
            } else if (step.type().equals(SAW)) {
                hinge = step.numbers().getOrDefault(HINGE, 1.0);
                if (step.numbers().containsKey(FORTUNE)) fortune = OptionalInt.of(step.numbers().get(FORTUNE).intValue());
            }
        }
        return new Worked(notch, trueness, hinge, fortune);
    }

    /** The way the tree goes over. */
    public Direction falls(final Lean lean) {
        return notch.filter(side -> hinge > 0).map(side -> new Aim(lean, side, trueness).falls()).orElse(lean.toward());
    }

    /** The wedges it takes first: none once the hinge is gone. */
    public int wedges(final Lean lean) {
        return notch.filter(side -> hinge > 0).map(side -> new Aim(lean, side, trueness).wedges()).orElse(0);
    }
}
