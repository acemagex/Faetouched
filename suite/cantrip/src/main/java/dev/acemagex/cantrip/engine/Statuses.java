package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * Every combatant's statuses and wards [contract 2.10; sketch 6.7], on game time. Combatants are visited by UUID and
 * each one's statuses by status ID, stacks by application time, so a seeded test sees one order (sketch D1). This class
 * keeps state only: the {@link Battle} raises the events, runs the pulses and the show outcomes.
 */
public final class Statuses {

    /** One application: when it ends (Long.MAX_VALUE: permanent), the record it was applied under, when. */
    public record Stack(long endsAt, CastRecord record, long appliedAt) {
        public boolean permanent() {
            return endsAt == Long.MAX_VALUE;
        }
    }

    /** One status on one combatant: its stacks, oldest first, and when it next pulses (-1: no pulse). */
    public record Active(ResourceLocation status, List<Stack> stacks, long nextPulse) {
        public Active {
            stacks = List.copyOf(stacks);
        }

        public Stack oldest() {
            return stacks.get(0);
        }
    }

    /** What an application did: whether the status was absent before (fresh), the stack counts before and after, and
     *  whether anything changed at all (a timed application on a permanent status changes nothing). */
    public record Applied(boolean fresh, int before, int after, boolean changed) { }

    /** One combatant's statuses, their version (raised on every change of its boons' set) and its wards. */
    private static final class Bearer {
        final Map<ResourceLocation, Active> statuses = new TreeMap<>();
        long version;
        int wards;
    }

    private final Map<UUID, Bearer> bearers = new TreeMap<>();
    /** The last version given out, to any bearer: a number never comes round again with other statuses behind it, though a
     *  bearer is forgotten and comes back, so what was worked out under one is never mistaken for the present. */
    private long versions;

    private Bearer bearer(final UUID who) {
        return bearers.computeIfAbsent(who, k -> new Bearer());
    }

    public Map<ResourceLocation, Active> of(final UUID who) {
        final Bearer b = bearers.get(who);
        return b == null ? Map.of() : java.util.Collections.unmodifiableMap(b.statuses);
    }

    public Optional<Active> get(final UUID who, final ResourceLocation status) {
        return Optional.ofNullable(of(who).get(status));
    }

    public long version(final UUID who) {
        final Bearer b = bearers.get(who);
        return b == null ? 0 : b.version;
    }

    public int wards(final UUID who) {
        final Bearer b = bearers.get(who);
        return b == null ? 0 : b.wards;
    }

    /** Gives wards; with {@code upTo}, only as many as bring the bearer to that number. Returns how many were given. */
    public int addWards(final UUID who, final int n, final java.util.OptionalInt upTo) {
        final int given = upTo.isPresent() ? Math.min(n, upTo.getAsInt() - wards(who)) : n;
        if (given <= 0) return 0;
        bearer(who).wards += given;
        return given;
    }

    /** Takes a status off whole; returns what was held, if anything. */
    public Optional<Active> remove(final UUID who, final ResourceLocation status) {
        final Bearer b = bearers.get(who);
        final Active was = b == null ? null : b.statuses.remove(status);
        if (was != null) b.version = ++versions;
        return Optional.ofNullable(was);
    }

    /** Spends one ward if there is one. */
    public boolean spendWard(final UUID who) {
        final Bearer b = bearers.get(who);
        if (b == null || b.wards <= 0) return false;
        b.wards--;
        return true;
    }

    /** Applies a status by its stacking mode. {@code duration}: ticks, or empty for permanent. */
    public Applied apply(final UUID who, final Defs.Status def, final CastRecord record, final long now, final java.util.OptionalInt duration) {
        final Bearer b = bearer(who);
        final Active cur = b.statuses.get(def.id());
        final long ends = duration.isPresent() ? now + duration.getAsInt() : Long.MAX_VALUE;
        final Stack add = new Stack(ends, record, now);
        final long firstPulse = def.pulse().map(p -> now + p.every()).orElse(-1L);
        if (cur == null) {
            b.statuses.put(def.id(), new Active(def.id(), List.of(add), firstPulse));
            b.version = ++versions;
            return new Applied(true, 0, 1, true);
        }
        final int before = cur.stacks().size();
        final boolean permanentNow = cur.stacks().stream().anyMatch(Stack::permanent);
        if (permanentNow && duration.isPresent()) return new Applied(false, before, before, false);
        final List<Stack> stacks = new ArrayList<>(cur.stacks());
        switch (def.stacking()) {
            case REFRESH -> {
                final Stack only = stacks.get(0);
                if (add.endsAt() > only.endsAt()) stacks.set(0, add);
                else return new Applied(false, before, before, false);
            }
            case EXTEND -> {
                final Stack only = stacks.get(0);
                final long ext = only.permanent() || add.permanent() ? Long.MAX_VALUE : only.endsAt() + (add.endsAt() - now);
                // one that extends itself is one deeper each time, or it would never end
                final boolean deeper = add.record().rootId() == only.record().rootId() && add.record().depth() > only.record().depth();
                stacks.set(0, new Stack(ext, deeper ? add.record() : only.record(), only.appliedAt()));
            }
            case STACK -> {
                stacks.add(add);
                while (stacks.size() > Math.max(1, def.maxStacks())) stacks.remove(0);
            }
            case REPLACE -> {
                stacks.clear();
                stacks.add(add);
            }
        }
        b.statuses.put(def.id(), new Active(def.id(), stacks, cur.nextPulse()));
        return new Applied(false, before, stacks.size(), true);
    }

    /** Removes stacks past their end; returns each status whose stack count changed, with its count now (0: ended). */
    public List<Change> expire(final long now) {
        final List<Change> out = new ArrayList<>();
        for (final Map.Entry<UUID, Bearer> e : bearers.entrySet()) {
            final Bearer b = e.getValue();
            for (final Active a : List.copyOf(b.statuses.values())) {
                final List<Stack> live = a.stacks().stream().filter(s -> s.endsAt() > now).toList();
                if (live.size() == a.stacks().size()) continue;
                if (live.isEmpty()) {
                    b.statuses.remove(a.status());
                    b.version = ++versions;
                } else {
                    b.statuses.put(a.status(), new Active(a.status(), live, a.nextPulse()));
                }
                out.add(new Change(e.getKey(), a.status(), a.stacks().size(), live.size(), a.oldest().record()));
            }
        }
        return out;
    }

    public record Change(UUID who, ResourceLocation status, int before, int after, CastRecord record) { }

    /** Statuses due to pulse now, in order; each one's next pulse moved on by its period. */
    public List<Due> duePulses(final long now, final java.util.function.Function<ResourceLocation, Optional<Defs.Status>> defs) {
        final List<Due> out = new ArrayList<>();
        for (final Map.Entry<UUID, Bearer> e : bearers.entrySet()) {
            for (final Active a : List.copyOf(e.getValue().statuses.values())) {
                if (a.nextPulse() < 0 || now < a.nextPulse()) continue;
                final Optional<Defs.Status> d = defs.apply(a.status());
                if (d.isEmpty() || d.get().pulse().isEmpty()) continue;
                e.getValue().statuses.put(a.status(), new Active(a.status(), a.stacks(), a.nextPulse() + d.get().pulse().get().every()));
                out.add(new Due(e.getKey(), a.status(), a.stacks().size(), a.oldest().record()));
            }
        }
        return out;
    }

    public record Due(UUID who, ResourceLocation status, int stacks, CastRecord record) { }

    /** What a combatant holds, each time as ticks from now. One due to end this very tick keeps its last, so that its end is
     *  still run where it is taken up. */
    Map<ResourceLocation, Kept.Status> keep(final UUID who, final long now) {
        final Map<ResourceLocation, Kept.Status> out = new TreeMap<>();
        for (final Active a : of(who).values()) {
            final List<Kept.Stack> stacks = a.stacks().stream().map(s -> new Kept.Stack(s.permanent() ? java.util.OptionalInt.empty()
                    : java.util.OptionalInt.of((int) Math.max(1, s.endsAt() - now)), (int) Math.min(Integer.MAX_VALUE, now - s.appliedAt()), s.record())).toList();
            out.put(a.status(), new Kept.Status(stacks, a.nextPulse() < 0 ? -1 : (int) Math.max(0, a.nextPulse() - now)));
        }
        return out;
    }

    /** Puts a kept status back, as it was; one the combatant has meanwhile been given stands. Whether it was put back. */
    boolean takeUp(final UUID who, final ResourceLocation status, final Kept.Status kept, final java.util.function.UnaryOperator<CastRecord> renumbered, final long now) {
        final Bearer b = bearer(who);
        if (kept.stacks().isEmpty() || b.statuses.containsKey(status)) return false;
        final List<Stack> stacks = kept.stacks().stream()
                .map(s -> new Stack(s.left().isPresent() ? now + s.left().getAsInt() : Long.MAX_VALUE, renumbered.apply(s.record()), now - s.age())).toList();
        b.statuses.put(status, new Active(status, stacks, kept.nextPulse() < 0 ? -1 : now + kept.nextPulse()));
        b.version = ++versions;
        return true;
    }

    /** Forgets a combatant (dead, gone). */
    public void forget(final UUID who) {
        bearers.remove(who);
    }

    /** Every combatant holding any status, by UUID. */
    public List<UUID> bearers() {
        return List.copyOf(bearers.keySet());
    }
}
