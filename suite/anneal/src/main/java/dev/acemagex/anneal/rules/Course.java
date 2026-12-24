package dev.acemagex.anneal.rules;

/**
 * How a piece's temperature runs from one stored reading, as a function of the ticks since: worked out, never stepped, so
 * one long gap gives what many short ones give, and the server and every client give the same. Pure; no game.
 */
public sealed interface Course {

    /** The temperature this many ticks after the reading. */
    double at(double ticks);

    /** Where it stops rising and starts falling (or the other way), in ticks after the reading; NaN when it never turns. */
    double turn();

    /** In still air: fast while bright, slowly while dull. */
    record Cooling(double from, double air, double slow) implements Course {
        @Override
        public double at(final double ticks) {
            return air + (from - air) * StrictMath.exp(-ticks / slow);
        }

        @Override
        public double turn() {
            return Double.NaN;
        }
    }

    /**
     * In a hearth: the piece follows a fire that stands at {@code steady} and is {@code extra} degrees hotter just now, the
     * extra fading over {@code fade} ticks, the piece following over {@code soak}.
     */
    record Heating(double from, double steady, double soak, double extra, double fade) implements Course {
        private boolean even() {
            return Math.abs(fade - soak) < 1e-6 * soak;
        }

        private double share() {
            return extra * fade / (fade - soak);
        }

        @Override
        public double at(final double ticks) {
            final double soaked = StrictMath.exp(-ticks / soak);
            if (even()) return steady + (from - steady + extra * ticks / soak) * soaked;
            return steady + (from - steady - share()) * soaked + share() * StrictMath.exp(-ticks / fade);
        }

        @Override
        public double turn() {
            if (extra <= 0) return Double.NaN;
            if (even()) return soak - (from - steady) * soak / extra;
            final double ratio = -share() * soak / ((from - steady - share()) * fade);
            if (!(ratio > 0)) return Double.NaN;
            return StrictMath.log(ratio) / (1 / fade - 1 / soak);
        }
    }

    /**
     * How many of the whole ticks 1 to {@code ticks} after the reading are hotter than {@code limit}. Whole ticks, so the
     * count over a gap is the sum of the counts over its parts. A course turns once at most, and between turns it only rises
     * or only falls, so each part is found by halving, however long the gap.
     */
    static long above(final Course course, final double limit, final long ticks) {
        if (ticks <= 0) return 0;
        final double turn = course.turn();
        final long split = Double.isNaN(turn) || turn <= 1 ? 1 : turn >= ticks ? ticks : (long) Math.floor(turn);
        return oneWay(course, limit, 1, split) + (split < ticks ? oneWay(course, limit, split + 1, ticks) : 0);
    }

    private static long oneWay(final Course course, final double limit, final long first, final long last) {
        final boolean atFirst = course.at(first) > limit;
        final boolean atLast = course.at(last) > limit;
        if (atFirst == atLast) return atFirst ? last - first + 1 : 0;
        long same = first;
        long other = last;
        while (other - same > 1) {
            final long mid = same + (other - same) / 2;
            if (course.at(mid) > limit == atFirst) same = mid;
            else other = mid;
        }
        return atFirst ? same - first + 1 : last - other + 1;
    }
}
