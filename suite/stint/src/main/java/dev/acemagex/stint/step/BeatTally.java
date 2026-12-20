package dev.acemagex.stint.step;

/**
 * The beat's tally (docs/api-sketch-0.2.md, section 4.2), pure: one byte per beat, numbered as Heddle numbers a run's
 * beats from 0 across pauses and restarts ({@code BeatLedger}). A beat is recorded once; the score is the share hit
 * (the author's B3), every beat not hit counting as missed.
 */
public final class BeatTally {

    public static final byte UNPLAYED = 0;
    public static final byte HIT = 1;
    public static final byte MISSED = 2;

    private BeatTally() {
    }

    /** Records a beat once: false when it is out of range or already recorded. */
    public static boolean record(final byte[] beats, final long beat, final byte what) {
        if (beat < 0 || beat >= beats.length || beats[(int) beat] != UNPLAYED) return false;
        beats[(int) beat] = what;
        return true;
    }

    /** A hit Heddle took: counted only where it struck the right block (any member, or the beat's notch). */
    public static boolean hit(final byte[] beats, final long beat, final boolean rightBlock) {
        return record(beats, beat, rightBlock ? HIT : MISSED);
    }

    public static int hits(final byte[] beats) {
        int n = 0;
        for (final byte b : beats) if (b == HIT) n++;
        return n;
    }

    public static int resolved(final byte[] beats) {
        int n = 0;
        for (final byte b : beats) if (b != UNPLAYED) n++;
        return n;
    }

    /** The score: hits over the count, 0 for no beats. */
    public static double share(final byte[] beats) {
        return beats.length == 0 ? 0 : (double) hits(beats) / beats.length;
    }
}
