package dev.acemagex.pollard.rules;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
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
    },

    /** A place is a number of blocks from the butt. */
    LENGTHS {
        @Override
        public List<Integer> places(final Timber log) {
            return IntStream.range(1, log.length()).boxed().toList();
        }

        @Override
        public Optional<Timber.Cut> cut(final Timber log, final int place) {
            return log.limbs().isEmpty() ? log.across(place) : Optional.empty();
        }

        @Override
        public int meant(final Timber log, final Vec3 lies, final int now) {
            if (log.length() < 2) return 0;
            return Math.clamp(Math.round(lies.x * log.toward().getStepX() + lies.z * log.toward().getStepZ()), 1, log.length() - 1);
        }
    };

    private static final double STAYS = 0.25;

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

    /** What is to be done to a log now; none when it is one trimmed length. */
    public static Optional<Cuts> next(final Timber log) {
        for (final Cuts cuts : values()) if (!cuts.places(log).isEmpty()) return Optional.of(cuts);
        return Optional.empty();
    }
}
