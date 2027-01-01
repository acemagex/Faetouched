package dev.acemagex.stint.client;

import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.work.Workpiece.Next;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Which words stand beside a piece of work the player looks at (0.22.0): that a right-click starts it, or takes it up again,
 * and while they carve, that the chip can be changed. Each is gone once it is done. Before all of them comes the tool the
 * carving asks for, while the player holds something else (0.24.0). Who only looks past reads none of it: words show at one's own
 * work and where one has just clicked, and the right-click also to who holds the tool that fits (0.33.0). Rules only, asked by
 * {@link BesideWork}.
 */
final class WorkWords {

    enum Say { NOTHING, START, GO_ON, SIZE, TOOL }

    /** What the player holds, beside what the work asks for: nothing asked, a tool that will do, or something else. */
    enum Hand { UNASKED, FITS, LACKS }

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
            final boolean carving = r.stream().flatMap(x -> x.steps().stream())
                    .anyMatch(s -> s.type().equals(CarveStep.ID) && s.state() == StepState.PENDING && HandRule.begun(s.shown()));
            final boolean waiting = r.stream().flatMap(x -> x.steps().stream()).filter(s -> s.state() == StepState.PENDING).findFirst()
                    .filter(s -> s.type().equals(CarveStep.ID) && !HandRule.begun(s.shown())).isPresent();
            return new Work(next.isPresent(), next.orElse(Next.NOTHING), r.isPresent(), carving, waiting, mine, !mine && r.filter(x -> !x.holders().isEmpty()).isPresent());
        }
    }

    private WorkWords() {
    }

    /**
     * What the work looked at asks of the hand (0.24.0), as the server sent it: the carving that is open, or that comes next in
     * the stint under way; with none under way, what a right-click on the piece would begin or go on with.
     */
    static List<String> tool(final Optional<List<String>> piece, final Optional<ClientRecord> record) {
        final Optional<ClientRecord> r = record.filter(x -> !x.released());
        if (r.isEmpty()) return piece.orElse(List.of());
        return r.get().steps().stream().filter(s -> s.type().equals(CarveStep.ID) && s.state() == StepState.PENDING)
                .map(ClientStep::shown).flatMap(Optional::stream).findFirst().map(HandRule::get).orElse(List.of());
    }

    /**
     * With no stint there, a workpiece says what the server told of it. Blocks of the world say nothing until their carving has
     * begun: a client is not told that a target file is for them.
     *
     * @param lifting whether a right-click would lift the piece off, sneaking with an empty hand: then it does neither, while
     *                the wheel goes on changing the chip
     * @param hand what the player holds, beside what {@link #tool} asks for: lacking it, that is what they need to know first
     * @param accessed whether they have clicked the work and not looked away since
     */
    static Say of(final Work w, final boolean sizeKnown, final boolean lifting, final Hand hand, final boolean accessed) {
        final Say say = of(w, sizeKnown, lifting, hand == Hand.LACKS);
        return accessed || w.mine() || hand == Hand.FITS && (say == Say.START || say == Say.GO_ON) ? say : Say.NOTHING;
    }

    private static Say of(final Work w, final boolean sizeKnown, final boolean lifting, final boolean lacks) {
        final Say say = of(w, sizeKnown);
        if (lacks && w.mine() && w.carving()) return Say.TOOL;
        if (lifting && say != Say.SIZE) return Say.NOTHING;
        return lacks && say != Say.NOTHING ? Say.TOOL : say;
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
