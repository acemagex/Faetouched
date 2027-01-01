package dev.acemagex.wicket.door;

import java.util.Arrays;

/**
 * How far a chosen world is on its way, as a part of the whole time it takes. It goes as fast as what is left of that time says,
 * so a wrong guess makes it faster or slower, but it never stands still, jumps or goes back. What each part takes is known from
 * the worlds before; of the land it is also seen how much is there.
 */
public final class Pace {

    /** What is done for a world, in order. */
    public enum Part { READING, STARTING, JOINING, LAND }

    private static final int PARTS = Part.values().length;
    /** Seconds for each part in a pack of about 280 mods, with {@link #CHUNKS} of land: of a world that was played before, and of a new one. */
    private static final double[] USUAL_OLD = {5, 2.5, 0.3, 2.5}, USUAL_NEW = {5, 8, 1, 35};
    private static final double CHUNKS = 1089;
    /** Once a part has taken longer than it should, it is taken to need this much more of what it took already. */
    private static final double MORE = 0.4;
    /** With this much of the land there its own speed is believed, and nothing else. */
    private static final double SURE = 0.25;
    /** Seconds from the last piece of land until the way is open. */
    private static final double LAST = 0.6;
    /** Never less is left than this. */
    private static final double LEAST = 0.1;
    /** The longest step that is taken at once: after a hitch it goes on from where it stood. */
    private static final double LONGEST = 0.1;
    private static final double END = 0.99999;

    private final double[] old = USUAL_OLD.clone(), made = USUAL_NEW.clone();
    private final double[] took = new double[PARTS];
    private Part part = Part.READING;
    private boolean isNew;
    private double at, whole = CHUNKS;
    /** How much of the square in view really comes: a mod may send another shape than the game does. */
    private double filled = 1;
    /** How many chunks there were the last time, and for how long no other has come. */
    private int seen;
    private double quiet;

    public void begin() {
        Arrays.fill(took, 0);
        part = Part.READING;
        isNew = false;
        at = 0;
        seen = 0;
        quiet = 0;
    }

    /** What it is at. Nothing goes back to an earlier part. */
    public void reaches(final Part now, final boolean newWorld) {
        if (now.ordinal() > part.ordinal()) part = now;
        isNew = newWorld;
    }

    /**
     * A moment later.
     *
     * @param seconds since the last time
     * @param land    how many chunks are there
     * @param all     how many are in view
     * @return how far it is, 0 to 1 and never 1
     */
    public double step(final double seconds, final int land, final double all) {
        if (seconds <= 0) return at;
        took[part.ordinal()] += seconds;
        whole = Math.max(1, all);
        quiet = land == seen ? quiet + seconds : 0;
        seen = land;
        double left = part == Part.LAND ? land(land) : unseen(usual(part), took[part.ordinal()]), rest = 0;
        for (int i = part.ordinal() + 1; i < PARTS; i++) rest += usual(Part.values()[i]);
        left += rest * slower();
        at = Math.min(END, at + (1 - at) * Math.min(0.5, Math.min(seconds, LONGEST) / Math.max(left, LEAST)));
        return at;
    }

    /** How much slower than usual it has been so far. What is still to come will hardly be quicker than that. */
    private double slower() {
        double is = 0, was = 0;
        for (int i = 0; i <= part.ordinal(); i++) {
            if (took[i] == 0) continue;
            is += took[i];
            was += usual(Part.values()[i]);
        }
        return Math.max(1, is / was);
    }

    /** It is there, with so many chunks: the next one is expected to take as long as this one and those before. */
    public void arrived(final int land) {
        filled = Math.clamp(land / whole, 0.5, 1);
        final double[] usual = isNew ? made : old;
        for (int i = 0; i < PARTS; i++) {
            // a part that was passed over says nothing, as the reading of a world that was just made
            if (took[i] > 0) usual[i] = (usual[i] + took[i] * (i == Part.LAND.ordinal() ? CHUNKS / whole : 1)) / 2;
        }
    }

    private double usual(final Part p) {
        final double u = (isNew ? made : old)[p.ordinal()];
        return p == Part.LAND ? u * whole / CHUNKS : u;
    }

    private static double unseen(final double usual, final double took) {
        return Math.max(usual - took, took * MORE);
    }

    private double land(final int there) {
        final double share = Math.clamp(there / (whole * filled), 0, 1), t = took[Part.LAND.ordinal()], guess = unseen(usual(Part.LAND), t);
        if (share == 0) return guess;
        final double sure = Math.min(1, share / SURE);
        return sure * (t * (1 - share) / share + (share < 1 ? LAST : unseen(LAST, quiet))) + (1 - sure) * guess;
    }
}
