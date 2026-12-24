package dev.acemagex.nock.rules;

/**
 * How true a bow or a sheaf of arrows was made, in the three words a player reads. Every step of the making hands it on. It says no more than the
 * figures it stands for, which are what a shot goes by. No game class.
 */
public enum Grade {

    TRUE, NEARLY, CROOKED;

    /** Halfway between the bow that strays the most and the one that strays the least. */
    private static final double NEARLY_FROM = (Shot.CROOKED + Shot.TRUE) / 2;

    /** Of a bow, by how alike its limbs bend. */
    public static Grade of(final double trueness) {
        if (trueness >= Shot.TRUE) return TRUE;
        return trueness >= NEARLY_FROM ? NEARLY : CROOKED;
    }

    /** Of a bow, in the language file. */
    public String key() {
        return switch (this) {
            case TRUE -> "nock.bow.grade_true";
            case NEARLY -> "nock.bow.grade_nearly";
            case CROOKED -> "nock.bow.grade_crooked";
        };
    }
}
