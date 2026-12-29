package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.engine.Battle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * One player's presses that wait for the recovery, or for the last of a cooldown [the sketch of 0.4.0, section 4]: one for
 * each face, in the order pressed, so a roll over four keys casts all four. Each is asked everything anew when its turn comes.
 * Names no game.
 *
 * @param <P> a press
 */
final class KeptPresses<P> {

    /** What stands against a press, if anything, and for how many ticks. */
    record Tried(Messages.Answer answer, int waits) { }

    private final Map<Integer, P> kept = new LinkedHashMap<>();

    /** Whether a press answered so is kept: the recovery always, since it is the player's own pace; a cooldown only for its
     *  last {@code buffer} ticks. */
    static boolean keeps(final Tried t, final int buffer) {
        return t.answer() == Messages.Answer.RECOVERY || t.answer() == Messages.Answer.COOLDOWN && t.waits() <= buffer;
    }

    /** Keeps a press for a face, at the end of the row; the one it takes the place of. */
    Optional<P> keep(final int face, final P press) {
        final Optional<P> was = Optional.ofNullable(kept.remove(face));
        kept.put(face, press);
        return was;
    }

    /** Lets a face's go: it has just been answered another way. */
    Optional<P> forget(final int face) {
        return Optional.ofNullable(kept.remove(face));
    }

    /** Lets go the one this says it of. */
    Optional<P> drop(final java.util.function.Predicate<P> which) {
        final Optional<P> found = kept.values().stream().filter(which).findFirst();
        found.ifPresent(kept.values()::remove);
        return found;
    }

    boolean isEmpty() {
        return kept.isEmpty();
    }

    /** Tries each in its order, once a tick: one that may go on waiting stays in its place, whatever else becomes of it is told. */
    void turn(final Function<P, Tried> attempt, final int buffer, final BiConsumer<P, Tried> told) {
        for (final Iterator<P> i = new ArrayList<>(kept.values()).iterator(); i.hasNext();) {
            final P p = i.next();
            final Tried t = attempt.apply(p);
            if (t.answer() == Messages.Answer.RECOVERY) return;                           // nobody else can cast either
            if (keeps(t, buffer)) continue;
            kept.values().remove(p);
            told.accept(p, t);
        }
    }

    /** The staff is put away: all go. */
    List<P> clear() {
        final List<P> all = List.copyOf(kept.values());
        kept.clear();
        return all;
    }

    static Messages.Answer of(final Battle.CastResult r) {
        return switch (r) {
            case CAST -> Messages.Answer.CAST;
            case NO_SPELL -> Messages.Answer.NO_SPELL;
            case NO_CHARGE -> Messages.Answer.NO_CHARGE;
            case COOLDOWN -> Messages.Answer.COOLDOWN;
            case RECOVERY -> Messages.Answer.RECOVERY;
            case SILENCED -> Messages.Answer.SILENCED;
            case TOO_SMALL -> Messages.Answer.TOO_SMALL;
            case DEAD, NOT_ALLOWED -> Messages.Answer.NOT_ALLOWED;
        };
    }
}
