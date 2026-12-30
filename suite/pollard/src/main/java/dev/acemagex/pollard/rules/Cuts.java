package dev.acemagex.pollard.rules;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The two ways a lying log is cut up: first its limbs come off, then its stem goes into lengths. Each names the places it cuts at by a number of 1 or more. */
public enum Cuts {

    /** A place is the number of a limb. */
    LIMBS {
        @Override
        public List<Integer> places(final Timber log) {
            return log.limbs();
        }

        @Override
        public Optional<Timber.Cut> cut(final Timber log, final int place) {
            return log.limb(place);
        }

        /** The nearest limb. The one being cut stays it until another is clearly nearer, or a hand that shakes would go from one to the other. */
        @Override
        public int meant(final Timber log, final Vec3 lies, final int now) {
            int meant = 0;
            double nearest = Double.MAX_VALUE;
            for (final int limb : places(log)) {
                final Optional<Timber.Cut> cut = cut(log, limb);
                if (cut.isEmpty()) continue;
                final double far = log.lying(cut.get().at()).distanceTo(lies) - (limb == now ? STAYS : 0);
                if (far >= nearest) continue;
                nearest = far;
                meant = limb;
            }
            return meant;
        }

        @Override
        public Vec3 seen(final Timber log, final Vec3 eye, final Vec3 lies) {
            Vec3 seen = lies;
            for (final int limb : places(log)) seen = cut(log, limb).map(cut -> grip(log, cut)).flatMap(foot -> foot.clip(eye, lies)).filter(nearerThan(eye, seen)).orElse(seen);
            return seen;
        }
    },

    /** A place is a number of blocks from the butt, or {@link #ALONG}. */
    LENGTHS {
        @Override
        public List<Integer> places(final Timber log) {
            return IntStream.range(1, log.length()).boxed().toList();
        }

        @Override
        public Optional<Timber.Cut> cut(final Timber log, final int place) {
            if (!log.limbs().isEmpty()) return Optional.empty();
            return place == ALONG ? Optional.of(log.along()) : log.across(place);
        }

        @Override
        public int meant(final Timber log, final Vec3 lies, final int now) {
            if (log.length() < 2) return 0;
            return Math.clamp(Math.round(lies.x * log.toward().getStepX() + lies.z * log.toward().getStepZ()), 1, log.length() - 1);
        }

        @Override
        public Vec3 seen(final Timber log, final Vec3 eye, final Vec3 lies) {
            return lies;
        }
    };

    /** The place of a split along the grain, all along the stem: no log is this long. It is meant by what a hand holds, never by where it points. */
    public static final int ALONG = 1024;
    /** How far off the bark a crosshair is still on the wood. */
    public static final double CLEAR = 0.05;
    private static final double STAYS = 0.25;
    /** How far out along a limb it can be taken hold of. */
    private static final double GRIP = 0.6;

    /** Where it may be cut; nowhere when this is done with. */
    public abstract List<Integer> places(Timber log);

    /** The cut at a place, none where there is nothing to cut. */
    public abstract Optional<Timber.Cut> cut(Timber log, int place);

    /**
     * The place somebody means who points here; 0 when there is none.
     *
     * @param lies a point of the lying log
     * @param now  the place that is being cut, 0 for none
     */
    public abstract int meant(Timber log, Vec3 lies, int now);

    /**
     * What somebody sees who looks from an eye to a point of the lying log: the foot of a limb that is in between, or that
     * point. Heddle asks the part a hold began on first, so a hold may tell of the stem behind the limb that is looked at.
     */
    public abstract Vec3 seen(Timber log, Vec3 eye, Vec3 lies);

    /** The foot of a limb on the lying log, thick enough to point at. */
    public static AABB grip(final Timber log, final Timber.Cut cut) {
        final Vec3 foot = log.lying(cut.at());
        return new AABB(foot, foot.relative(log.lying(cut.grows()), GRIP)).inflate(cut.radius() / 16.0 + CLEAR);
    }

    private static Predicate<Vec3> nearerThan(final Vec3 eye, final Vec3 other) {
        return point -> point.distanceToSqr(eye) < other.distanceToSqr(eye);
    }

    /** What is to be done to a log now; none when it is one trimmed length. */
    public static Optional<Cuts> next(final Timber log) {
        for (final Cuts cuts : values()) if (!cuts.places(log).isEmpty()) return Optional.of(cuts);
        return Optional.empty();
    }
}
