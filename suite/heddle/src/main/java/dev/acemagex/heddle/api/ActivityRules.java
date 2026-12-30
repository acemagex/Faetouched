package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind of activity's rules, fixed when it is registered ({@link RegisterHeddleEvent#activityKind}). Made with
 * {@link #builder()}; immutable.
 *
 * <p><b>Priority bands,</b> a rule every suite mod follows: 0 to 9 for activities that claim nothing; 10 to 19 for a
 * knack's mode (Knack's strike mode is 10); 20 to 29 for a stint's session (20). A mod outside these bands says why on
 * its page.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md).
 */
public final class ActivityRules {

    private final int priority;
    private final Set<ResourceLocation> claims;
    private final WhenOutranked whenOutranked;
    private final Keep onDeath;
    private final Keep onLogout;
    private final Keep onChangeDimension;
    private final Keep onReload;
    private final boolean survivalOnly;
    private final OptionalInt idleTicks;
    private final OptionalDouble maxDistance;
    private final boolean oneAtATime;

    private ActivityRules(final Builder b) {
        this.priority = b.priority;
        this.claims = Set.copyOf(b.claims);
        this.whenOutranked = b.whenOutranked;
        this.onDeath = b.onDeath;
        this.onLogout = b.onLogout;
        this.onChangeDimension = b.onChangeDimension;
        this.onReload = b.onReload;
        this.survivalOnly = b.survivalOnly;
        this.idleTicks = b.idleTicks;
        this.maxDistance = b.maxDistance;
        this.oneAtATime = b.oneAtATime;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Higher outranks lower on a shared claim; default 0. */
    public int priority() {
        return priority;
    }

    /** What it claims; default none, so it conflicts with nothing. */
    public Set<ResourceLocation> claims() {
        return claims;
    }

    /** Default {@link WhenOutranked#PAUSE}. */
    public WhenOutranked whenOutranked() {
        return whenOutranked;
    }

    /** Default {@link Keep#END}. */
    public Keep onDeath() {
        return onDeath;
    }

    /** Default {@link Keep#END}. */
    public Keep onLogout() {
        return onLogout;
    }

    /** Default {@link Keep#END}. */
    public Keep onChangeDimension() {
        return onChangeDimension;
    }

    /** What a reload of the server's data does; default {@link Keep#KEEP}. */
    public Keep onReload() {
        return onReload;
    }

    /** Refused unless the player's game mode is exactly survival (not adventure), and ended on leaving it; default false. */
    public boolean survivalOnly() {
        return survivalOnly;
    }

    /** End when not touched ({@link Activity#touch()}) for this many ticks of the player's clock; default none. */
    public OptionalInt idleTicks() {
        return idleTicks;
    }

    /** End when farther than this many blocks from the anchor, or in another dimension; default none. */
    public OptionalDouble maxDistance() {
        return maxDistance;
    }

    /** Only one activity of this kind per player, whatever its key; default false. */
    public boolean oneAtATime() {
        return oneAtATime;
    }

    /** Whether two kinds' rules claim a name in common. */
    public boolean sharesClaimWith(final ActivityRules other) {
        for (final ResourceLocation c : claims) if (other.claims.contains(c)) return true;
        return false;
    }

    /** Builds rules. Each setter returns this builder; a flag's setter takes no argument and sets it. */
    public static final class Builder {
        private int priority;
        private Set<ResourceLocation> claims = Set.of();
        private WhenOutranked whenOutranked = WhenOutranked.PAUSE;
        private Keep onDeath = Keep.END;
        private Keep onLogout = Keep.END;
        private Keep onChangeDimension = Keep.END;
        private Keep onReload = Keep.KEEP;
        private boolean survivalOnly;
        private OptionalInt idleTicks = OptionalInt.empty();
        private OptionalDouble maxDistance = OptionalDouble.empty();
        private boolean oneAtATime;

        private Builder() {
        }

        public Builder priority(final int priority) {
            this.priority = priority;
            return this;
        }

        public Builder claims(final Set<ResourceLocation> claims) {
            this.claims = Set.copyOf(Objects.requireNonNull(claims, "claims"));
            return this;
        }

        public Builder whenOutranked(final WhenOutranked whenOutranked) {
            this.whenOutranked = Objects.requireNonNull(whenOutranked, "whenOutranked");
            return this;
        }

        public Builder onDeath(final Keep keep) {
            this.onDeath = Objects.requireNonNull(keep, "keep");
            return this;
        }

        public Builder onLogout(final Keep keep) {
            this.onLogout = Objects.requireNonNull(keep, "keep");
            return this;
        }

        public Builder onChangeDimension(final Keep keep) {
            this.onChangeDimension = Objects.requireNonNull(keep, "keep");
            return this;
        }

        public Builder onReload(final Keep keep) {
            this.onReload = Objects.requireNonNull(keep, "keep");
            return this;
        }

        public Builder survivalOnly() {
            this.survivalOnly = true;
            return this;
        }

        public Builder idleTicks(final int ticks) {
            if (ticks < 1) throw new IllegalArgumentException("idle ticks are at least 1, not " + ticks);
            this.idleTicks = OptionalInt.of(ticks);
            return this;
        }

        public Builder maxDistance(final double blocks) {
            if (!Double.isFinite(blocks) || blocks < 0) throw new IllegalArgumentException("a distance is 0 or more blocks, not " + blocks);
            this.maxDistance = OptionalDouble.of(blocks);
            return this;
        }

        public Builder oneAtATime() {
            this.oneAtATime = true;
            return this;
        }

        public ActivityRules build() {
            return new ActivityRules(this);
        }
    }
}
