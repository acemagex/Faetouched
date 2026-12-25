package dev.acemagex.stint.client;

import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.work.Workpiece.Next;
import java.util.Optional;
import java.util.UUID;

/**
 * Which words stand beside a piece of work the player looks at (0.22.0): that a right-click starts it, or takes it up again,
 * and while they carve, that the chip can be changed. Each is gone once it is done. Rules only, asked by {@link BesideWork}.
 */
final class WorkWords {

    enum Say { NOTHING, START, GO_ON, SIZE }

    /**
     * What a client knows of the work looked at.
     *
     * @param piece whether it is a workpiece, and not blocks of the world
     * @param next what the server says a right-click does there while no stint is on it
     * @param inPlay whether a stint is under way on it
     * @param carving whether a carving of that stint has begun and is not done
     * @param waiting whether a carving is what comes next and has not begun, for want of its tool, say
     * @param mine whether this player works it
     * @param others whether somebody else does
     */
    record Work(boolean piece, Next next, boolean inPlay, boolean carving, boolean waiting, boolean mine, boolean others) {

        static Work of(final Optional<Next> next, final Optional<ClientRecord> record, final UUID player) {
            final Optional<ClientRecord> r = record.filter(x -> !x.released());
            final boolean mine = r.filter(x -> x.holders().contains(player)).isPresent();
            // a step's shown data reaches a client from its beginning on
            final boolean carving = r.stream().flatMap(x -> x.steps().stream())
                    .anyMatch(s -> s.type().equals(CarveStep.ID) && s.state() == StepState.PENDING && s.shown().isPresent());
            final boolean waiting = r.stream().flatMap(x -> x.steps().stream()).filter(s -> s.state() == StepState.PENDING).findFirst()
                    .filter(s -> s.type().equals(CarveStep.ID) && s.shown().isEmpty()).isPresent();
            return new Work(next.isPresent(), next.orElse(Next.NOTHING), r.isPresent(), carving, waiting, mine, !mine && r.filter(x -> !x.holders().isEmpty()).isPresent());
        }
    }

    private WorkWords() {
    }

    /**
     * With no stint there, a workpiece says what the server told of it. Blocks of the world say nothing until their carving has
     * begun: a client is not told that a target file is for them.
     *
     * @param lifting whether a right-click would lift the piece off, sneaking with an empty hand: then it does neither, while
     *                the wheel goes on changing the chip
     */
    static Say of(final Work w, final boolean sizeKnown, final boolean lifting) {
        final Say say = of(w, sizeKnown);
        return lifting && say != Say.SIZE ? Say.NOTHING : say;
    }

    private static Say of(final Work w, final boolean sizeKnown) {
        if (!w.inPlay()) return switch (w.next()) {
            case NOTHING -> Say.NOTHING;
            case START -> Say.START;
            case GO_ON -> Say.GO_ON;
        };
        if (w.others()) return Say.NOTHING;
        // it begins at the next right-click, whoever holds it
        if (w.waiting()) return Say.GO_ON;
        if (w.mine()) return w.carving() && !sizeKnown ? Say.SIZE : Say.NOTHING;
        return w.piece() || w.carving() ? Say.GO_ON : Say.NOTHING;
    }
}
