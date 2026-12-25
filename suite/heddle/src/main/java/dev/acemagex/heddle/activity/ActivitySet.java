package dev.acemagex.heddle.activity;

import dev.acemagex.heddle.api.ActivityAnchor;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.heddle.api.WhenOutranked;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One player's running activities and the arbiter's rules over them (api-sketch-0.7.md, section 5), with no game in
 * it, so plain tests run it whole: conflicts by claim and priority, pause and resume in order, end times, time-outs,
 * and ends by a rule. Every change comes back as a list of events for the caller to tell the owners. Server thread.
 * Internal.
 */
public final class ActivitySet {

    /** A registered kind. */
    public record Kind(ResourceLocation id, ActivityRules rules, ActivityListener listener) {
        public Kind {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(rules, "rules");
            Objects.requireNonNull(listener, "listener");
        }
    }

    public enum Type { PAUSED, RESUMED, ENDED }

    /** One change: what happened to an activity, what caused it, why it ended, its owner's own word for that (0.21.0), and its {@link Live#changes} then. */
    public record Event(Type type, Live activity, @Nullable Live by, @Nullable EndReason reason, @Nullable String note, long changes) {
        Event(final Type type, final Live activity, @Nullable final Live by, @Nullable final EndReason reason) {
            this(type, activity, by, reason, null);
        }

        Event(final Type type, final Live activity, @Nullable final Live by, @Nullable final EndReason reason, @Nullable final String note) {
            this(type, activity, by, reason, note, activity.changes);
        }

        /**
         * Whether this is still so: an owner told of a change earlier in the same list may have begun or ended an activity,
         * and what that paused, resumed or ended was told at once. An end is always so.
         */
        public boolean stands() {
            return type == Type.ENDED || activity.changes == changes;
        }
    }

    public enum Status { STARTED, ALREADY_RUNNING, REFUSED_ONE_AT_A_TIME, REFUSED_CLAIMED }

    public record Begin(Status status, @Nullable Live activity, @Nullable Live blocking, List<Event> events) { }

    /** A running activity. Its handle, if the caller made one, rides along. */
    public static final class Live {
        public final Kind kind;
        public final String key;
        public final long begun;
        public final OptionalLong ends;
        public final Optional<ActivityAnchor> anchor;
        /** Its own idle time and distance, in place of its kind's (0.21.0). */
        final OptionalInt idle;
        final OptionalDouble reach;
        boolean paused;
        long pausedSeq;
        long lastTouched;
        boolean running = true;
        /** Counts every pause, resume and end, so a caller can tell whether an activity changed since an event. */
        long changes;
        Optional<CompoundTag> timed;
        public Object handle;

        Live(final Kind kind, final String key, final long begun, final OptionalLong ends, final Optional<ActivityAnchor> anchor, final OptionalInt idle,
                final OptionalDouble reach, final Optional<CompoundTag> timed, final long now) {
            this.kind = kind;
            this.key = key;
            this.begun = begun;
            this.ends = ends;
            this.anchor = anchor;
            this.idle = idle;
            this.reach = reach;
            this.timed = timed;
            this.lastTouched = now;
        }

        public boolean paused() {
            return paused;
        }

        /** The idle time it ends by: its own, or its kind's. */
        OptionalInt idleTicks() {
            return idle.isPresent() ? idle : kind.rules().idleTicks();
        }

        /** The distance it ends by: its own, or its kind's. */
        OptionalDouble maxDistance() {
            return reach.isPresent() ? reach : kind.rules().maxDistance();
        }

        public boolean running() {
            return running;
        }

        public long changes() {
            return changes;
        }

        public void touch(final long now) {
            lastTouched = now;
        }

        public Optional<CompoundTag> timed() {
            return timed.map(CompoundTag::copy);
        }

        public void setTimed(final Optional<CompoundTag> spec) {
            timed = spec.map(CompoundTag::copy);
        }

        ActivityEntry entry() {
            return new ActivityEntry(kind.id(), key, paused, begun, ends, anchor, timed, idle, reach);
        }

        @Override
        public String toString() {
            return kind.id() + "/" + key + (paused ? " (paused)" : "");
        }
    }

    private final List<Live> live = new ArrayList<>();
    private long pauseCounter;

    /** The running activities, in the order begun. */
    public List<Live> live() {
        return List.copyOf(live);
    }

    public Optional<Live> find(final ResourceLocation kind, final String key) {
        for (final Live a : live) if (a.kind.id().equals(kind) && a.key.equals(key)) return Optional.of(a);
        return Optional.empty();
    }

    /** The saved form of the running set. */
    public ActivityEntry.Entries entries() {
        return new ActivityEntry.Entries(live.stream().map(Live::entry).toList());
    }

    /**
     * A set made again from saved entries, at login. An entry whose kind is no longer registered is left out and
     * reported to {@code gone}. Every restored activity counts as touched now.
     */
    public static ActivitySet restore(final List<ActivityEntry> entries, final Function<ResourceLocation, Kind> kinds, final long now,
            final java.util.function.Consumer<ActivityEntry> gone) {
        final ActivitySet set = new ActivitySet();
        for (final ActivityEntry e : entries) {
            final Kind kind = kinds.apply(e.kind());
            if (kind == null) {
                gone.accept(e);
                continue;
            }
            if (set.find(e.kind(), e.key()).isPresent()) continue;
            final Live a = new Live(kind, e.key(), e.begun(), e.ends(), e.anchor(), e.idle(), e.reach(), e.timed(), now);
            if (e.paused()) {
                a.paused = true;
                a.pausedSeq = ++set.pauseCounter;
            }
            set.live.add(a);
        }
        return set;
    }

    /** Begins an activity under its kind's own idle time and distance. */
    public Begin begin(final Kind kind, final String key, final Optional<ActivityAnchor> anchor, final OptionalLong ends, final long now) {
        return begin(kind, key, anchor, ends, OptionalInt.empty(), OptionalDouble.empty(), now);
    }

    /** Begins an activity (the rules in api-sketch-0.7.md, section 5, "Conflicts"); an idle time or a distance given here is this activity's own. */
    public Begin begin(final Kind kind, final String key, final Optional<ActivityAnchor> anchor, final OptionalLong ends, final OptionalInt idle,
            final OptionalDouble reach, final long now) {
        final Optional<Live> same = find(kind.id(), key);
        if (same.isPresent()) return new Begin(Status.ALREADY_RUNNING, same.get(), null, List.of());
        if (kind.rules().oneAtATime()) {
            for (final Live a : live) {
                if (a.kind.id().equals(kind.id())) return new Begin(Status.REFUSED_ONE_AT_A_TIME, null, a, List.of());
            }
        }
        final List<Live> outranked = new ArrayList<>();
        for (final Live a : live) {
            if (!a.kind.rules().sharesClaimWith(kind.rules())) continue;
            // a paused activity of equal or higher priority still holds its claim: it waits to resume, and a lower
            // newcomer must not slip in ahead of it; a lower paused one simply stays paused
            if (a.kind.rules().priority() >= kind.rules().priority()) return new Begin(Status.REFUSED_CLAIMED, null, a, List.of());
            if (!a.paused) outranked.add(a);
        }
        final Live started = new Live(kind, key, now, ends, anchor, idle, reach, Optional.empty(), now);
        final List<Event> events = new ArrayList<>();
        for (final Live a : outranked) {
            if (a.kind.rules().whenOutranked() == WhenOutranked.PAUSE) {
                a.paused = true;
                a.changes++;
                a.pausedSeq = ++pauseCounter;
                events.add(new Event(Type.PAUSED, a, started, null));
            } else {
                a.running = false;
                a.changes++;
                live.remove(a);
                events.add(new Event(Type.ENDED, a, started, EndReason.OUTRANKED));
            }
        }
        live.add(started);
        events.addAll(resumePass(now));
        return new Begin(Status.STARTED, started, null, events);
    }

    /** Ends one activity, then resumes what nothing still conflicts with. */
    public List<Event> end(final Live a, final EndReason reason, final long now) {
        return end(a, reason, null, now);
    }

    /** The same, with the owner's own word for why. */
    public List<Event> end(final Live a, final EndReason reason, @Nullable final String note, final long now) {
        if (!a.running || !live.contains(a)) return List.of();
        a.running = false;
        a.changes++;
        live.remove(a);
        final List<Event> events = new ArrayList<>();
        events.add(new Event(Type.ENDED, a, null, reason, note));
        events.addAll(resumePass(now));
        return events;
    }

    /** Ends every activity a rule picks, for one reason. */
    public List<Event> endWhere(final Predicate<Live> which, final EndReason reason, final long now) {
        final List<Event> events = new ArrayList<>();
        for (final Live a : live()) {
            if (a.running && which.test(a)) events.addAll(end(a, reason, now));
        }
        return events;
    }

    /** After a restore: resumes what nothing conflicts with any more (a pauser whose kind is gone, say). */
    public List<Event> settle(final long now) {
        return resumePass(now);
    }

    /** Marks every activity ended without telling anyone: the set is dropped (logout) and kept ones come back anew. */
    public void drop() {
        for (final Live a : live) a.running = false;
        live.clear();
    }

    /**
     * Each server tick: end times (paused activities included); and, when {@code timeouts} is true (once a second),
     * survival-only kinds outside survival ({@code survival} false: the game can set a mode with no event, at login),
     * and the idle and distance time-outs of activities not paused. {@code distance} gives the player's distance from an
     * anchor's centre, or NaN when the player is in another dimension.
     */
    public List<Event> tick(final long now, final boolean timeouts, final boolean survival, final ToDoubleFunction<ActivityAnchor> distance) {
        final List<Event> events = new ArrayList<>();
        for (final Live a : live()) {
            if (a.running && a.ends.isPresent() && now >= a.ends.getAsLong()) events.addAll(end(a, EndReason.EXPIRED, now));
        }
        if (!timeouts) return events;
        if (!survival) events.addAll(endWhere(a -> a.kind.rules().survivalOnly(), EndReason.GAME_MODE, now));
        for (final Live a : live()) {
            if (!a.running || a.paused) continue;
            final OptionalInt idle = a.idleTicks();
            final OptionalDouble reach = a.maxDistance();
            if (idle.isPresent() && now - a.lastTouched >= idle.getAsInt()) {
                events.addAll(end(a, EndReason.IDLE, now));
                continue;
            }
            if (reach.isPresent() && a.anchor.isPresent()) {
                final double d = distance.applyAsDouble(a.anchor.get());
                if (Double.isNaN(d) || d > reach.getAsDouble()) events.addAll(end(a, EndReason.TOO_FAR, now));
            }
        }
        return events;
    }

    /**
     * Resumes paused activities, highest priority first and then in the order paused. One resumes only when nothing
     * running shares a claim with it, and no paused one before it in that order (as high or higher) that stays paused
     * shares a claim with it: a paused higher activity holds its claims here as it does at begin, so a lower one never
     * resumes into a claim the higher one will want back. A resumed activity counts as touched now, so the time it
     * spent paused does not count against its idle time-out.
     */
    private List<Event> resumePass(final long now) {
        final List<Event> events = new ArrayList<>();
        final List<Live> paused = live.stream().filter(a -> a.paused)
                .sorted(Comparator.comparingInt((Live a) -> -a.kind.rules().priority()).thenComparingLong(a -> a.pausedSeq)).toList();
        final List<Live> waiting = new ArrayList<>();
        for (final Live p : paused) {
            boolean blocked = false;
            for (final Live a : live) {
                if (a != p && !a.paused && a.kind.rules().sharesClaimWith(p.kind.rules())) {
                    blocked = true;
                    break;
                }
            }
            for (final Live w : waiting) {
                if (!blocked && w.kind.rules().sharesClaimWith(p.kind.rules())) blocked = true;
            }
            if (blocked) {
                waiting.add(p);
            } else {
                p.paused = false;
                p.changes++;
                p.lastTouched = now;
                events.add(new Event(Type.RESUMED, p, null, null));
            }
        }
        return events;
    }
}
