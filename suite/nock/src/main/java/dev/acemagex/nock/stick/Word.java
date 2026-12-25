package dev.acemagex.nock.stick;

/** What stands beside the bow for a moment, seen by everyone near. Sent by its place in this list. */
public enum Word {
    /** By the string: let go. */
    CREAKS(true, 30),
    /** By the string: it no longer bears the notch it was held at. */
    SLIPPED(true, 50),
    /** By the string: the limbs hold a full draw. */
    FULL(false, 60),
    /** By the grip: the bow broke. */
    CRACKED(true, 60),
    /** By a part: no more wood may come off. */
    THIN(true, 40),
    /** By a part: it takes a knife. */
    KNIFE(false, 40),
    /** By the string: somebody is drawing it. */
    BUSY(false, 30);

    /** Told in red. */
    public final boolean warns;
    public final int ticks;

    Word(final boolean warns, final int ticks) {
        this.warns = warns;
        this.ticks = ticks;
    }

    public String key() {
        return "nock.word." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Whether it stands by the part it was said of. */
    public boolean ofPart() {
        return this == THIN || this == KNIFE;
    }
}
