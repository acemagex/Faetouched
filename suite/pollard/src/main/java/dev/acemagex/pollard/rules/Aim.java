package dev.acemagex.pollard.rules;

import java.util.Objects;
import net.minecraft.core.Direction;

/**
 * A tree aimed by its notch: which way it goes over once the back cut is made, and what it takes to get it there. Every
 * figure is a placeholder until the author has played it.
 *
 * @param lean     how the tree leans
 * @param toward   the side the notch is on: where the tree should fall
 * @param trueness how well both cuts of the notch kept to their lines, 0 to 1
 */
public record Aim(Lean lean, Direction toward, double trueness) {

    /** A tree that leans no further away from the notch than this still tips towards it. */
    public static final double TIPS = 1;
    /** What the roughest notch holds against a lean to the side, in degrees. */
    public static final double ROUGH_HOLDS = 2;
    /** What a true one holds. */
    public static final double TRUE_HOLDS = 6;
    /** What one wedge lifts, in degrees. */
    public static final double WEDGE_LIFTS = 1.5;
    /** One wedge alone would leave nothing to drive evenly. */
    public static final int LEAST_WEDGES = 2;

    public Aim {
        Objects.requireNonNull(lean, "lean");
        if (toward.getAxis().isVertical()) throw new IllegalArgumentException("a notch is on a side, not " + toward);
        if (!(trueness >= 0 && trueness <= 1)) throw new IllegalArgumentException("a notch's trueness is 0 to 1, not " + trueness);
    }

    /** How far the tree leans away from the notch, in degrees; below 0 when it leans towards it. */
    public double against() {
        return -lean.degrees() * (lean.east() * toward.getStepX() + lean.south() * toward.getStepZ());
    }

    /** How far it leans to the notch's right (seen by one who looks the way it should fall), in degrees; below 0 to the left. */
    public double aside() {
        final Direction right = toward.getClockWise();
        return lean.degrees() * (lean.east() * right.getStepX() + lean.south() * right.getStepZ());
    }

    /** How much lean to a side this notch holds, in degrees. */
    public double holds() {
        return ROUGH_HOLDS + (TRUE_HOLDS - ROUGH_HOLDS) * trueness;
    }

    /** How strongly its lean still pulls it round to a side: 1 with the roughest notch, 0 once the notch holds it (or where it never leaned that far). */
    public double pulled() {
        final double most = Math.abs(aside()) - ROUGH_HOLDS;
        return most <= 0 ? 0 : Math.max(0, (Math.abs(aside()) - holds()) / most);
    }

    /** The side its lean pulls it round to where the notch does not hold it. */
    public Direction round() {
        return aside() > 0 ? toward.getClockWise() : toward.getCounterClockWise();
    }

    /** Where it goes over while the hinge is whole: where it was aimed, or round to the side its lean pulls it to. */
    public Direction falls() {
        return Math.abs(aside()) <= holds() ? toward : round();
    }

    /** Where it goes over once the hinge is sawn through: the way it leans, whatever the notch says. */
    public Direction fallsLoose() {
        return lean.toward();
    }

    /** The wedges it takes to tip it once the back cut is made: none when it tips by itself, and none when its lean pulls it round. */
    public int wedges() {
        final double lift = against() - TIPS;
        if (lift <= 0 || falls() != toward) return 0;
        return Math.max(LEAST_WEDGES, (int) Math.ceil(lift / WEDGE_LIFTS));
    }
}
