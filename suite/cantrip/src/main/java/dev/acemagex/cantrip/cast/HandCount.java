package dev.acemagex.cantrip.cast;

import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.Charges;
import dev.acemagex.cantrip.cast.Messages.FaceCharges;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.Messages.LoadoutView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a client shows of its player's staff [the sketch of 0.4.0, section 5]: what the server last told it, less its own
 * presses that have no answer yet. It works out no rule; a guess that was wrong is put right by the answer. Times are the
 * client's own ticks. Names no game and no client, so it is tested plainly.
 */
public final class HandCount {

    /** What the client believes of a press. {@code KEEP}: it will wait its turn. {@code WAIT}: in the recovery, and a button held
     *  down rather than pressed: nothing to send yet. */
    public enum Guess { CAST, KEEP, WAIT, NO_CHARGE, COOLDOWN, NO_SPELL }

    /** One press on its way. {@code shown}: its cast has been shown already. */
    private static final class Sent {
        final int face;
        final long at;
        boolean shown;
        boolean kept;
        boolean done;

        Sent(final int face, final long at, final boolean shown) {
            this.face = face;
            this.at = at;
            this.shown = shown;
        }
    }

    /** A button held down sends again only when this little is left, so nothing is cast after it is let go. */
    static final int HELD = 4;

    private LoadoutView view = LoadoutView.NONE;
    private Charges told = new Charges(List.of(), 0);
    private long toldAt;
    private final Map<Integer, Sent> sent = new LinkedHashMap<>();
    private final long[] readyAt = new long[16];
    private long recoversAt;
    private int presses;
    private Bar bar;

    /** A held spell under way, as this client shows it: from {@code since}, for {@code hold.ticks()}. */
    public record Bar(int press, int face, long since, Messages.Hold hold) {
        /** How much of it has gone, 0 to 1. */
        public float gone(final double now) {
            return (float) Math.max(0, Math.min(1, (now - since) / hold.ticks()));
        }
    }

    public Optional<Bar> bar() {
        return Optional.ofNullable(bar);
    }

    /** A press begins a held spell, as far as this client knows. */
    public void hold(final int press, final int face, final long now) {
        if (bar != null && bar.press() == press) return;                                  // begun at the press, and now the server says so too
        face(face).flatMap(FaceView::hold).ifPresent(h -> bar = new Bar(press, face, now, h));
    }

    /** Its button is up, or the server says it is over: nothing is held any more. */
    public void letGo(final int press) {
        if (bar != null && bar.press() == press) bar = null;
    }

    public void clear() {
        view = LoadoutView.NONE;
        told = new Charges(List.of(), 0);
        sent.clear();
        recoversAt = 0;
        bar = null;
        java.util.Arrays.fill(readyAt, 0);
    }

    public void loadout(final LoadoutView v) {
        view = v;
    }

    public List<FaceView> faces() {
        return view.faces();
    }

    /** The staff's wood's colour, as {@code Shows.Hues} holds it. */
    public int wood() {
        return view.wood();
    }

    public Optional<FaceView> face(final int i) {
        return i >= 0 && i < view.faces().size() ? Optional.of(view.faces().get(i)) : Optional.empty();
    }

    /** The server's count: presses it has answered are in it now. */
    public void charges(final Charges c, final long now) {
        told = c;
        toldAt = now;
        sent.values().removeIf(s -> s.done);
        recoversAt = now + c.recovery();
        for (int i = 0; i < c.faces().size() && i < readyAt.length; i++) readyAt[i] = now + c.faces().get(i).readyIn();
        for (final Sent s : sent.values()) if (s.shown && !s.kept) begin(s.face, now);      // not in it yet
    }

    private void begin(final int face, final long now) {
        face(face).ifPresent(f -> {
            recoversAt = Math.max(recoversAt, now + f.recovery());
            readyAt[face] = Math.max(readyAt[face], now + f.cooldown());
        });
    }

    private Optional<FaceCharges> count(final int face) {
        return face >= 0 && face < told.faces().size() ? Optional.of(told.faces().get(face)) : Optional.empty();
    }

    public int current(final int face) {
        final long mine = sent.values().stream().filter(s -> s.face == face && s.shown && !s.kept).count();
        return (int) Math.max(0, count(face).map(FaceCharges::current).orElse(0) - mine);
    }

    public int max(final int face) {
        return count(face).map(FaceCharges::max).orElse(0);
    }

    public int readyIn(final int face, final long now) {
        return (int) Math.max(0, readyAt[face] - now);
    }

    public int recovery(final long now) {
        return (int) Math.max(0, recoversAt - now);
    }

    /** Ticks to the next charge, -1 for none coming, -2 for once out of combat. */
    public int nextIn(final int face, final long now) {
        final int n = count(face).map(FaceCharges::nextIn).orElse(-1);
        return n < 0 ? n : (int) Math.max(0, n - (now - toldAt));
    }

    /** Whether a press on this face waits its turn. */
    public boolean keeps(final int face) {
        return sent.values().stream().anyMatch(s -> s.face == face && s.kept && !s.done);
    }

    /**
     * What a press would come to, as far as the client knows.
     *
     * @param fresh  a press, not a button held down
     * @param buffer the last ticks of a cooldown in which a press is kept
     * @param free   in creative: no charge is needed
     */
    public Guess guess(final int face, final long now, final boolean fresh, final int buffer, final boolean free) {
        if (face(face).flatMap(FaceView::spell).isEmpty()) return Guess.NO_SPELL;
        // While one is held every other press waits as it does for the recovery, whatever the server has said of that so far.
        if (bar != null) return fresh && face != bar.face() ? Guess.KEEP : Guess.WAIT;
        final int recovery = recovery(now);
        final int ready = readyIn(face, now);
        if (!free && current(face) <= 0) {
            // Nothing to cast now, whatever comes: it is sent, and never shown, where a charge may be there by its turn.
            if (!coming(face, now, Math.max(recovery, ready <= buffer ? ready : 0))) return Guess.NO_CHARGE;
            return fresh ? Guess.KEEP : Guess.WAIT;
        }
        if (ready > Math.max(buffer, recovery)) return Guess.COOLDOWN;
        if (waiting()) return fresh ? Guess.KEEP : Guess.WAIT;                             // theirs is the next turn, whatever the bar says
        final int waits = Math.max(recovery, ready);
        if (waits == 0) return Guess.CAST;
        return fresh || waits <= HELD ? Guess.KEEP : Guess.WAIT;
    }

    /** Whether a charge may be there when a press has waited its turn, or has reached the server: that one says, not the client. */
    private boolean coming(final int face, final long now, final int waits) {
        final int next = nextIn(face, now);
        return next >= 0 && next <= Math.max(waits, 2);
    }

    /** A press goes out; its number. {@code shown}: its cast is shown now. */
    public int press(final int face, final boolean shown, final long now) {
        final int n = ++presses;
        sent.put(n, new Sent(face, now, shown));
        if (shown) begin(face, now);
        return n;
    }

    /** Ticks after which a press with no answer is taken for lost; one the server said it keeps may wait longer. */
    static final int LOST = 100;
    static final int KEPT_LOST = 1_200;

    /** Once a tick: a press whose answer never came (they died as it was under way) is let go, as if refused. */
    public void lapse(final long now) {
        for (final Map.Entry<Integer, Sent> e : List.copyOf(sent.entrySet())) {
            // While it is held its answer is still to come; past its end it is let go like any other.
            if (bar != null && bar.press() == e.getKey() && now - bar.since() <= (long) bar.hold().ticks() + LOST) continue;
            if (now - e.getValue().at > (e.getValue().kept ? KEPT_LOST : LOST)) answer(e.getKey(), Answer.DROPPED, now);
        }
    }

    /** Whether a press is in the row before a new one: sent or kept, and not cast yet. */
    private boolean waiting() {
        return sent.values().stream().anyMatch(s -> !s.done && (s.kept || !s.shown));
    }

    /** The face a press was on, while it still counts here; -1 for one that does not. */
    public int faceOf(final int press) {
        return sent.containsKey(press) ? sent.get(press).face : -1;
    }

    /**
     * The answer to a press.
     *
     * @return the face to show a cast of now: one that was cast and has not been shown yet
     */
    public Optional<Integer> answer(final int press, final Answer a, final long now) {
        if (a != Answer.CHANNEL) letGo(press);                                             // first: a stream's press has long been counted and let go
        final Sent s = sent.get(press);
        if (s == null) return Optional.empty();
        switch (a) {
            case CHANNEL -> {
                hold(press, s.face, now);
                s.kept = false;
                if (face(s.face).flatMap(FaceView::hold).filter(Messages.Hold::stream).isEmpty()) return Optional.empty();      // a wind-up: nothing is cast yet
                return cast(s, now);                                                      // a stream has begun with a cast, and its charge is gone
            }
            case KEPT -> {
                s.kept = true;
                return Optional.empty();
            }
            case CAST -> {
                return cast(s, now);
            }
            default -> {
                sent.remove(press);
                if (s.shown) {                                                            // a guess that was wrong: back to what was told
                    final long gone = now - toldAt;
                    recoversAt = now + Math.max(0, told.recovery() - gone);
                    readyAt[s.face] = now + Math.max(0, count(s.face).map(FaceCharges::readyIn).orElse(0) - gone);
                    for (final Sent other : sent.values()) if (other.shown && !other.kept) begin(other.face, now);
                }
                return Optional.empty();
            }
        }
    }

    private Optional<Integer> cast(final Sent s, final long now) {
        final boolean show = !s.shown;
        s.shown = true;
        s.kept = false;
        s.done = true;                                                                    // it counts until the server's count comes, which has it
        begin(s.face, now);
        return show ? Optional.of(s.face) : Optional.empty();
    }

    /** The next face with a spell on it, going {@code by} steps of one; the same where there is no other. */
    public int next(final int from, final int by) {
        final int n = view.faces().size();
        for (int i = 1; i <= n; i++) {
            final int at = Math.floorMod(from + by * i, n);
            if (view.faces().get(at).spell().isPresent()) return at;
        }
        return from;
    }
}
