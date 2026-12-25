package dev.acemagex.nock.rules;

import java.util.ArrayList;
import java.util.List;

/** Limbs for tests. */
final class Wood {

    static final Figures F = Figures.PLACEHOLDER;

    private Wood() {
    }

    static Limbs even(final double stiffness) {
        return with(stiffness, -1, 0);
    }

    /** Even limbs but for one part. */
    static Limbs with(final double stiffness, final int part, final double its) {
        final List<Double> out = new ArrayList<>();
        for (int i = 0; i < Limbs.PARTS; i++) out.add(i == part ? its : stiffness);
        return new Limbs(out);
    }

    static int flattest(final Limbs l) {
        int flat = 0;
        for (int i = 1; i < Limbs.PARTS; i++) if (l.bend(i) < l.bend(flat)) flat = i;
        return flat;
    }
}
