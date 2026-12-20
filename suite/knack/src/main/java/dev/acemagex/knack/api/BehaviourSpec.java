package dev.acemagex.knack.api;

import java.util.Objects;
import java.util.Set;

/**
 * What a behaviour reads from a knack file besides its settings, fixed at registration. Made with
 * {@link #builder(ActivationKind)}; immutable. Since 0.1.0.
 */
public final class BehaviourSpec {

    private final ActivationKind activation;
    private final RunningKind running;
    private final Set<CostWhen> costs;
    private final Set<String> sounds;
    private final Set<String> cues;
    private final boolean passive;

    private BehaviourSpec(final Builder b) {
        this.activation = b.activation;
        this.running = b.running;
        this.costs = Set.copyOf(b.costs);
        this.sounds = Set.copyOf(b.sounds);
        this.cues = Set.copyOf(b.cues);
        this.passive = b.passive == null ? b.activation == ActivationKind.NONE : b.passive;
    }

    public static Builder builder(final ActivationKind activation) {
        return new Builder(Objects.requireNonNull(activation, "activation"));
    }

    public ActivationKind activation() {
        return activation;
    }

    /** Default {@link RunningKind#PLAIN}; only for {@code START} and {@code TOGGLE}. */
    public RunningKind running() {
        return running;
    }

    /** The {@code "when"} values a knack file may give; default none (a file with a cost is then refused). */
    public Set<CostWhen> costs() {
        return costs;
    }

    /** The keys its {@code "sounds"} may hold; default none. */
    public Set<String> sounds() {
        return sounds;
    }

    /** The keys its {@code "cues"} may hold; default none. */
    public Set<String> cues() {
        return cues;
    }

    /** Whether it may sit in a passive slot; default: {@code activation() == NONE}. */
    public boolean passive() {
        return passive;
    }

    @Override
    public String toString() {
        return "BehaviourSpec[" + activation + ", " + running + ", costs " + costs + ", sounds " + sounds + ", cues " + cues + (passive ? ", passive" : "") + "]";
    }

    /** One setter per field, then {@link #build()}. */
    public static final class Builder {
        private final ActivationKind activation;
        private RunningKind running = RunningKind.PLAIN;
        private Set<CostWhen> costs = Set.of();
        private Set<String> sounds = Set.of();
        private Set<String> cues = Set.of();
        private Boolean passive;

        private Builder(final ActivationKind activation) {
            this.activation = activation;
        }

        public Builder running(final RunningKind kind) {
            this.running = Objects.requireNonNull(kind, "kind");
            return this;
        }

        public Builder costs(final Set<CostWhen> when) {
            this.costs = Set.copyOf(when);
            return this;
        }

        public Builder sounds(final Set<String> keys) {
            this.sounds = Set.copyOf(keys);
            return this;
        }

        public Builder cues(final Set<String> keys) {
            this.cues = Set.copyOf(keys);
            return this;
        }

        public Builder passive(final boolean canBePassive) {
            this.passive = canBePassive;
            return this;
        }

        /** Throws when a behaviour that is never activated asks for a running kind other than PLAIN. */
        public BehaviourSpec build() {
            if (activation == ActivationKind.NONE && running != RunningKind.PLAIN) {
                throw new IllegalStateException("a behaviour that is never activated starts no run: its running kind stays PLAIN");
            }
            return new BehaviourSpec(this);
        }
    }
}
