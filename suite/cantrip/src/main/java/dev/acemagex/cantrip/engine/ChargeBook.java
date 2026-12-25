package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Defs;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * One staff's charges and cooldowns [contract 2.7; sketch 6.4]. **The charges live on the staff** (the author,
 * 2026-12-12: "They are stored on the staff."): M2b keeps this book's state in the staff's component, so it travels with
 * the staff to another bearer, and two staves keep two books. The maximum is not stored: it is the resolved spell's stat
 * at the moment of use, for whoever bears the staff (their statuses included).
 *
 * <p><b>Charges are kept as charges spent</b> (choice 8.17, the author's (a), 2026-12-12): current = clamp(max − spent,
 * 0, max). A raised maximum adds; a lowered one keeps the debt, so a status that raises it, ended and begun again at 0 charges,
 * makes nothing. A recharge pays debt first. While a spell is full it has no next recharge time; the first spend below full
 * sets one (the check's B3). The player's recovery and combat time are its {@link Tempo}, not the staff's.
 */
public final class ChargeBook {

    /** One spell's state: charges spent, the time of its next time recharge (or -1), the time it is ready again. */
    public record SpellState(int spent, long nextRecharge, long readyAt) {
        static final SpellState FRESH = new SpellState(0, -1, 0);
    }

    public enum Refusal { NO_CHARGE, COOLDOWN }

    private final Map<ResourceLocation, SpellState> spells = new TreeMap<>();

    /** A book as a staff carries it. */
    public static ChargeBook of(final Map<ResourceLocation, SpellState> state) {
        final ChargeBook b = new ChargeBook();
        b.spells.putAll(state);
        return b;
    }

    public SpellState state(final ResourceLocation spell) {
        return spells.getOrDefault(spell, SpellState.FRESH);
    }

    /** A copy: what it holds now. */
    public Map<ResourceLocation, SpellState> state() {
        return java.util.Collections.unmodifiableMap(new TreeMap<>(spells));
    }

    public int current(final ResourceLocation spell, final int max) {
        return Math.max(0, Math.min(max, max - state(spell).spent()));
    }

    /** Why a paid cast of this spell is refused by the staff now, if it is (the player's recovery is checked apart). */
    public Optional<Refusal> check(final ResourceLocation spell, final int max, final long now) {
        final SpellState s = state(spell);
        if (now < s.readyAt()) return Optional.of(Refusal.COOLDOWN);
        if (current(spell, max) <= 0) return Optional.of(Refusal.NO_CHARGE);
        return Optional.empty();
    }

    /** A paid cast: one charge spent, the cooldown started, the next time recharge set if it had none. */
    public void spend(final ResourceLocation spell, final int cooldown, final Optional<Defs.TimeAvenue> time, final boolean inCombat, final long now) {
        final SpellState s = state(spell);
        long next = s.nextRecharge();
        if (next < 0 && time.isPresent()) next = time.get().inCombat() || !inCombat ? now + time.get().every() : Long.MAX_VALUE;
        spells.put(spell, new SpellState(s.spent() + 1, next, now + cooldown));
    }

    /** A cast that spends nothing (creative): its cooldown alone. */
    public void cool(final ResourceLocation spell, final int cooldown, final long now) {
        final SpellState s = state(spell);
        spells.put(spell, new SpellState(s.spent(), s.nextRecharge(), now + cooldown));
    }

    /**
     * The time avenue for one spell, each tick: while its next recharge time has come and the spell is below full, pay
     * {@code amount} of debt. Out of combat only, unless the avenue says otherwise; combat restarts the count from when
     * it ends.
     */
    public void tick(final ResourceLocation spell, final int max, final Optional<Defs.TimeAvenue> time, final boolean combat, final long now) {
        if (time.isEmpty()) return;
        final Defs.TimeAvenue t = time.get();
        SpellState s = state(spell);
        if (current(spell, max) >= max) {
            if (s.nextRecharge() >= 0) spells.put(spell, new SpellState(s.spent(), -1, s.readyAt()));
            return;
        }
        if (!t.inCombat()) {
            if (combat) {
                if (s.nextRecharge() != Long.MAX_VALUE) spells.put(spell, new SpellState(s.spent(), Long.MAX_VALUE, s.readyAt()));
                return;
            }
            if (s.nextRecharge() == Long.MAX_VALUE || s.nextRecharge() < 0) {
                spells.put(spell, new SpellState(s.spent(), now + t.every(), s.readyAt()));
                return;
            }
        } else if (s.nextRecharge() == Long.MAX_VALUE || s.nextRecharge() < 0) {                    // held by a fight, under the file as it was
            spells.put(spell, new SpellState(s.spent(), now + t.every(), s.readyAt()));
            return;
        }
        while (now >= s.nextRecharge() && current(spell, max) < max) {
            final int spent = Math.max(0, s.spent() - t.amount());
            final boolean full = Math.max(0, Math.min(max, max - spent)) >= max;
            s = new SpellState(spent, full ? -1 : s.nextRecharge() + t.every(), s.readyAt());
            spells.put(spell, s);
            if (full) break;
        }
    }

    /** A restore avenue (rest, site, an item, a trigger): pays debt by the amount, or all of it. */
    public void restore(final ResourceLocation spell, final int max, final boolean all, final int amount) {
        final SpellState s = state(spell);
        final int spent = all ? 0 : Math.max(0, s.spent() - amount);
        final boolean full = max - spent >= max;
        spells.put(spell, new SpellState(spent, full ? -1 : s.nextRecharge(), s.readyAt()));
    }

    /**
     * The staff passes to another bearer (or comes back to its own after a while). Its times are kept on the bearer's own
     * clock, and every player's clock is their own (it stands still while they are away), so each wait is carried over as
     * the time it had left. {@code fromNow} is the clock of the bearer the staff left, read when it left them (M2b keeps it
     * in the staff's component with the book); {@code toNow} is the new bearer's clock when they take it up.
     *
     * <p>Each set time (the next recharge, the time the spell is ready again) moves by {@code toNow − fromNow}, but never
     * to before {@code toNow}: a wait that had already run out stays run out, due at once on the new clock, and so the
     * result never depends on what the new bearer's clock reads. A spell with no next recharge (-1) or one held by combat
     * ({@code Long.MAX_VALUE}) keeps that mark. A recharge overdue by several periods (a spell out of the staff's
     * slots is not ticked) pays one at once and the rest one period apart from then: unlike a staff that stayed put,
     * it does not catch up every overdue period at the hand-over.
     */
    public void handOver(final long fromNow, final long toNow) {
        final long shift = toNow - fromNow;                // no early exit at 0: the lower limit still applies to a wait already run out
        spells.replaceAll((spell, s) -> new SpellState(s.spent(),
                s.nextRecharge() < 0 || s.nextRecharge() == Long.MAX_VALUE ? s.nextRecharge() : Math.max(toNow, s.nextRecharge() + shift),
                Math.max(toNow, s.readyAt() + shift)));
    }

    /** Respawn by the spell's profile: keep, all (spent 0) or empty (spent = max). */
    public void respawn(final ResourceLocation spell, final int max, final Defs.Respawn rule) {
        final SpellState s = state(spell);
        switch (rule) {
            case KEEP -> { }
            case ALL -> spells.put(spell, new SpellState(0, -1, s.readyAt()));
            case EMPTY -> spells.put(spell, new SpellState(Math.max(s.spent(), max), s.nextRecharge(), s.readyAt()));
        }
    }
}
