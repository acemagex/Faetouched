package dev.acemagex.instinct.core.group;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;

/**
 * Whose turn it is to strike one prey, for every group that hunts it (docs/engine.md, "Groups"). Blows come in rounds:
 * the first, then others at least {@code between} ticks after the last, as long as their weights fit the room; then a
 * pause in which no blow falls. One that fills the room keeps the round open until it is over. Whoever wants a turn says
 * so each tick, and the best opening gets it: a worse one waits
 * even where the best is only too early. One given and not yet begun may go to a better one; one begun is kept to its end.
 * Whoever let a turn lapse, or had the last round to itself, comes after everyone else.
 */
public final class Turns {
    /** A wish to strike now: whose, with what, by which group's rules, how good the opening is and how far off it is. */
    public record Wish(UUID who, Group.Attack attack, Group group, double room, double score, double gap) {
    }

    private static final class Turn {
        Wish wish;
        final int given;
        int blow = -1; // the tick it falls; -1 until it begins

        Turn(final Wish wish, final int given) {
            this.wish = wish;
            this.given = given;
        }
    }

    private static final Comparator<Wish> BEST = Comparator.comparingDouble((Wish w) -> -w.score()).thenComparingDouble(Wish::gap).thenComparing(Wish::who);

    private final DoubleSupplier chance;
    private final Map<UUID, Wish> wishes = new LinkedHashMap<>();
    private final Map<UUID, Turn> turns = new LinkedHashMap<>();
    private double used;
    private int count;
    private int lastBlow;
    private Group lastGroup;
    private final Map<UUID, Integer> lapsed = new HashMap<>(); // who let a turn lapse, and until when others go first
    private UUID filled; // who has this round to itself
    private UUID filledLast;
    private boolean broken; // an attack was broken off: nobody joins this round any more
    private int quietUntil = Integer.MIN_VALUE;
    private int now = Integer.MIN_VALUE;

    /** {@code chance} draws from 0 up to 1, for how long each pause is. */
    public Turns(final DoubleSupplier chance) {
        this.chance = chance;
    }

    /** It would strike now if it might. Holds until the next {@link #tick}; of two attacks it wishes for, the better counts. */
    public void wish(final Wish w) {
        wishes.merge(w.who(), w, (a, b) -> BEST.compare(a, b) <= 0 ? a : b);
    }

    /** The attack it may begin now, or null. */
    public Group.Attack given(final UUID who) {
        return mine(who) ? turns.get(who).wish.attack() : null;
    }

    /** Whether it may begin its attack: a turn is given to it, and not begun. */
    public boolean mine(final UUID who) {
        final Turn t = turns.get(who);
        return t != null && t.blow < 0;
    }

    /** Whether its attack is under way. */
    public boolean striking(final UUID who) {
        final Turn t = turns.get(who);
        return t != null && t.blow >= 0;
    }

    /** Whoever has the turn for an attack that fills the room, from when it is given until it is over, or null. */
    public UUID alone() {
        for (final Turn t : turns.values()) if (t.wish.attack().weight() == Group.ALL) return t.wish.who();
        return null;
    }

    /** It begins the attack it was given; false when it has no turn to begin. */
    public boolean begin(final UUID who) {
        if (!mine(who)) return false;
        final Turn t = turns.get(who);
        t.blow = now + t.wish.attack().blowAt();
        used += t.wish.attack().weight();
        count++;
        if (t.wish.attack().weight() == Group.ALL) filled = who;
        return true;
    }

    /**
     * Its attack is over, however it ended. One broken off before its blow counts as a blow at that moment and nobody joins
     * its round after it, so whoever breaks an attack has earned the pause.
     */
    public void end(final UUID who) {
        final Turn t = turns.remove(who);
        if (t == null || t.blow < 0) return;
        if (t.blow > now) {
            broken = true;
            turns.values().removeIf(x -> x.blow < 0);
        }
        fell(t, Math.min(t.blow, now));
    }

    /** A turn it has not begun goes back; one begun is left to its end. */
    public void takeBack(final UUID who) {
        wishes.remove(who);
        if (mine(who)) turns.remove(who);
    }

    /** Once a tick, before anyone acts: ends a round, and gives what turns there are. */
    public void tick(final int t) {
        now = t;
        lapsed.values().removeIf(until -> until <= now);
        turns.values().removeIf(x -> {
            if (x.blow >= 0 || now - x.given < x.wish.group().beginWithin) return false;
            lapsed.put(x.wish.who(), now + x.wish.group().beginWithin);
            return true;
        });
        final boolean coming = turns.values().stream().anyMatch(x -> x.blow >= now);
        for (final Turn x : turns.values()) if (x.blow >= 0 && x.blow < now) fell(x, x.blow);
        if (count > 0 && !coming && !turns.containsKey(filled) && now >= lastBlow + lastGroup.between) {
            turns.values().removeIf(x -> x.blow < 0); // too late for this round
            final int pause = lastGroup.pause.at(chance.getAsDouble());
            // an attack that goes on until next to nothing is left of the shortest pause, a hold say, earns it as it ends
            quietUntil = pause + (filled != null && now > lastBlow + lastGroup.pause.least() - lastGroup.between ? now : lastBlow);
            used = 0;
            count = 0;
            broken = false;
            filledLast = filled;
            filled = null;
        }
        final List<Wish> wanting = new ArrayList<>(wishes.values());
        wishes.clear();
        wanting.sort(Comparator.comparing((Wish w) -> yields(w.who())).thenComparing(BEST));
        for (final Wish w : wanting) { // whoever waits to begin is judged by what it sees now
            final Turn held = turns.get(w.who());
            if (held != null && held.blow < 0 && fits(w)) held.wish = w;
        }
        for (final Wish w : wanting) {
            if (count == 0 && now + w.attack().blowAt() < quietUntil) break; // only too early: the worse ones wait with it
            consider(w);
        }
    }

    /** Whether it goes after everyone who does not. */
    private boolean yields(final UUID who) {
        return lapsed.containsKey(who) || who.equals(filledLast);
    }

    /** One turn at most waits to be begun: the next blow's time hangs on when that one begins. */
    private void consider(final Wish w) {
        if (turns.containsKey(w.who()) || !fits(w)) return;
        Turn waiting = null;
        for (final Turn x : turns.values()) if (x.blow < 0) waiting = x;
        if (waiting != null) {
            final boolean first = !yields(w.who()) && yields(waiting.wish.who());
            if (!first && (yields(w.who()) || w.score() <= waiting.wish.score())) return;
            turns.remove(waiting.wish.who());
        }
        turns.put(w.who(), new Turn(w, now));
    }

    private boolean fits(final Wish w) {
        final int blow = now + w.attack().blowAt();
        if (blow < quietUntil) return false;
        if (count == 0) return true;
        if (broken || w.attack().weight() == Group.ALL || used + w.attack().weight() > w.room() + 1e-6) return false;
        int last = lastBlow;
        for (final Turn x : turns.values()) last = Math.max(last, x.blow);
        return blow >= last + w.group().between;
    }

    private void fell(final Turn t, final int at) {
        if (lastGroup == null || at >= lastBlow) {
            lastBlow = at;
            lastGroup = t.wish.group();
        }
    }
}
