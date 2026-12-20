package dev.acemagex.cantrip.engine;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Every creature's break meter [contract 2.13], on game time, kept in memory beside {@link Statuses}; the core saves both
 * with the entity. A meter fills by what hits land; full, its creature is broken for a window; then the same meter again,
 * after a pause. This class keeps state only: the {@link Battle} says what fills it, raises the events and runs the
 * display's outcomes.
 */
public final class Breaks {

    /** A creature's own numbers: the meter's size in points, the window and the pause in ticks. */
    public record Rule(int size, int window, int lockout) { }

    /** One creature's meter. {@code brokenUntil} is 0 when it is not broken; {@code fillsFrom}: when it may fill again. */
    private static final class State {
        int fill;
        int step;
        long lastFill;
        long brokenUntil;
        long fillsFrom;
        int lockout;
        final Set<UUID> fired = new HashSet<>();
    }

    private final Map<UUID, State> states = new TreeMap<>();

    /** A meter's size [contract 2.13]: a share of the maximum health, rounded up, at least 1. */
    public static int size(final double maxHealth, final int share) {
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.ceil(maxHealth * share / 100 - Rounding.HAIR)));
    }

    /** What a hit fills: what it lands, and on a weakness so many percent more, rounded up. */
    public static int fills(final int landed, final boolean onWeakness, final int weaknessFill) {
        return onWeakness ? (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(landed * (100L + weaknessFill), 100L)) : landed;
    }

    public boolean broken(final UUID who, final long now) {
        final State s = states.get(who);
        return s != null && s.brokenUntil > now;
    }

    public int fill(final UUID who) {
        final State s = states.get(who);
        return s == null ? 0 : s.fill;
    }

    /** Fills a meter; whether that broke the creature. Nothing fills while it is broken, nor in the pause after. */
    boolean fill(final UUID who, final int points, final Rule rule, final long now) {
        if (points <= 0) return false;
        final State s = states.computeIfAbsent(who, k -> new State());
        if (s.brokenUntil > now || now < s.fillsFrom) return false;
        s.fill = (int) Math.min(rule.size(), (long) s.fill + points);
        s.lastFill = now;
        if (s.fill < rule.size()) return false;
        s.brokenUntil = now + rule.window();
        s.lockout = rule.lockout();
        s.fired.clear();
        return true;
    }

    /** Which of {@code steps} equal steps a meter stands at, if that changed since it was last asked; else -1. */
    int crossed(final UUID who, final int size, final int steps) {
        final State s = states.get(who);
        if (s == null) return -1;
        final int at = (int) Math.min(steps, (long) s.fill * steps / size);
        if (at == s.step) return -1;
        s.step = at;
        return at;
    }

    /** Whether a player's break effect has fired on this break. */
    boolean fired(final UUID who, final UUID player) {
        final State s = states.get(who);
        return s != null && s.fired.contains(player);
    }

    void fire(final UUID who, final UUID player) {
        states.get(who).fired.add(player);
    }

    /** Ends a break whose window has run out: the meter empties and its pause begins when the window ended. Whether it did. */
    boolean settle(final UUID who, final long now) {
        final State s = states.get(who);
        if (s == null || s.brokenUntil == 0 || s.brokenUntil > now) return false;
        s.fillsFrom = s.brokenUntil + s.lockout;
        s.brokenUntil = 0;
        s.fill = 0;
        s.step = 0;
        s.fired.clear();
        return true;
    }

    /** The step a meter's display stands at. */
    int step(final UUID who) {
        final State s = states.get(who);
        return s == null ? 0 : s.step;
    }

    /** What there is of a meter, each time as ticks from now; nothing for one with nothing in it. A break that ends this very
     *  tick keeps its last, so that its end is still run where it is taken up. */
    Optional<Kept.Meter> keep(final UUID who, final long now) {
        final State s = states.get(who);
        if (s == null || s.fill == 0 && s.brokenUntil == 0 && now >= s.fillsFrom) return Optional.empty();
        return Optional.of(new Kept.Meter(s.fill, s.step, (int) Math.min(Integer.MAX_VALUE, now - s.lastFill), s.brokenUntil == 0 ? 0 : (int) Math.max(1, s.brokenUntil - now),
                s.brokenUntil == 0 ? (int) Math.max(0, s.fillsFrom - now) : 0, s.lockout, s.fired));
    }

    /** Puts a kept meter back; one begun meanwhile stands. */
    void takeUp(final UUID who, final Kept.Meter kept, final long now) {
        if (states.containsKey(who)) return;
        final State s = new State();
        s.fill = kept.fill();
        s.step = kept.step();
        s.lastFill = now - kept.idle();
        s.brokenUntil = kept.broken() > 0 ? now + kept.broken() : 0;
        s.fillsFrom = now + kept.pause();
        s.lockout = kept.lockout();
        s.fired.addAll(kept.fired());
        states.put(who, s);
    }

    /** Empties a meter that nothing has filled for {@code decay} ticks; whether there was anything in it. */
    boolean decayed(final UUID who, final int decay, final long now) {
        final State s = states.get(who);
        if (decay <= 0 || s == null || s.brokenUntil != 0 || s.fill == 0 || now - s.lastFill < decay) return false;
        s.fill = 0;
        return true;
    }

    /** Every creature with a meter begun, by UUID. */
    List<UUID> tracked() {
        return List.copyOf(states.keySet());
    }

    /** Forgets a creature (dead, gone); whether it was broken. */
    boolean forget(final UUID who) {
        final State s = states.remove(who);
        return s != null && s.brokenUntil != 0;
    }

    /** Drops the meters that hold nothing any more: empty, unbroken and past their pause. */
    void trim(final long now) {
        states.values().removeIf(s -> s.fill == 0 && s.brokenUntil == 0 && now >= s.fillsFrom);
    }

    int size() {
        return states.size();
    }
}
