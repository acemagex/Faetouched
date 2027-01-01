package dev.acemagex.nock.stick;

import dev.acemagex.nock.rules.Grade;

/** What stands beside the bow for a moment, for the one who works it. Sent by its place in this list. */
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
    BUSY(false, 30),
    /** By the string: it is strung only once it bears a full draw. */
    ROUGH(false, 50),
    /** By the string: the loop slipped off, for the tip had not come to it. */
    LOOSE(true, 40),
    /** By the grip: the bow has its string, and bends evenly. */
    STRUNG(false, 50),
    /** The same, and it bends a little unevenly. */
    STRUNG_NEARLY(false, 50),
    /** The same, and it bends unevenly. */
    STRUNG_CROOKED(false, 50),
    /** By the grip: it has, but was bent well past it. */
    STRAINED(true, 60),
    /** By the string: the bow is finished, and takes nothing but a string. */
    WANTS_STRING(false, 50),
    /** By the grip: a finished bow has a string again. */
    RESTRUNG(false, 50);

    /** Told in red. */
    public final boolean warns;
    public final int ticks;

    Word(final boolean warns, final int ticks) {
        this.warns = warns;
        this.ticks = ticks;
    }

    /** That a bow has its string, and how true it is. */
    static Word strung(final Grade grade) {
        return switch (grade) {
            case TRUE -> STRUNG;
            case NEARLY -> STRUNG_NEARLY;
            case CROOKED -> STRUNG_CROOKED;
        };
    }

    public String key() {
        return "nock.word." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Whether it stands by the part it was said of. */
    public boolean ofPart() {
        return this == THIN || this == KNIFE;
    }

    /** Whether it stands by the grip: there is no bow any more. */
    public boolean ofGrip() {
        return this == CRACKED || this == STRUNG || this == STRUNG_NEARLY || this == STRUNG_CROOKED || this == STRAINED || this == RESTRUNG;
    }
}
