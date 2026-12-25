package dev.acemagex.pollard.rules;

/**
 * How well a tree was felled, as its wood keeps it: all of its log's, whatever is cut off. It never says how much wood there
 * is, and plain wood does all that wood is for. Few on purpose, since logs of two grades do not stack.
 */
public enum Soundness {

    /** Chopped, or sawn right through: wood like any other. */
    PLAIN,
    /** Let down on its hinge, over a notch. */
    SOUND,
    /** The same, with both cuts of the notch true to their lines. */
    CLEAR;

    /** The share of its strokes that kept to the lines, for a notch that counts as true. A placeholder until the author has played it. */
    public static final double TRUE = 0.9;

    /** What the work on a tree makes of its wood. */
    public static Soundness of(final Worked worked) {
        if (worked.notch().isEmpty() || worked.hinge() <= 0) return PLAIN;
        return worked.trueness() >= TRUE ? CLEAR : SOUND;
    }
}
