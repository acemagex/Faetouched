package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.world.phys.Vec3;

/**
 * The server's checks on one player's picks before a handler hears them (api-sketch-0.10.md, section 4): the rate, the
 * stroke's order, its times, and each sample's place and reach. Pure: the caller hands it what the world says, so it
 * runs in a plain test. One per player; server thread. Internal.
 */
public final class PickGate {

    /** At most this many reports a second per player. */
    public static final int PER_SECOND = 40;
    /** Blocks added to a handler's reach for a face or zone point (vanilla's own slack). */
    public static final double SLACK = 1.0;
    /** Ticks of an entity's movement added to the slack for an entity point (the server's entity leads the client's). */
    public static final double ENTITY_LEAD_TICKS = 6;
    /** Milliseconds a stroke's client times may run ahead of the server's own count since its press. */
    public static final long TIME_SLACK_MS = 500;

    private final ArrayDeque<Long> recent = new ArrayDeque<>();
    /** The last report of the stroke pressed and not yet ended, or null. */
    private PickReport open;
    private long openNanos;
    private int lastMillis;

    /**
     * What the world says for one report: whether the handler is registered, the player may pick, the target is in the
     * player's level; the entity target's UUID if the target is an entity; the eye; the handler's reach; where an anchor
     * is now; how far an entity point's entity moved in its last tick; the time.
     */
    public record World(boolean handlerKnown, boolean playerCanPick, boolean targetInPlayersLevel, Optional<UUID> entityTarget, Vec3 eye,
                        double reach, Function<Anchor, Optional<Vec3>> place, Function<UUID, Double> movedLastTick, long nowNanos) { }

    /** The kinds of refusal, so a refusal is logged once per player and kind. */
    public enum Refusal { RATE, HANDLER, PLAYER, LEVEL, ORDER, TIME, ENTITY, PLACE, REACH }

    /** What a check gives: why the report was dropped (its kind and words), if it was; and a stroke the server ended for it (a new press). */
    public record Result(Optional<Refusal> kind, Optional<String> refused, Optional<PickReport> cancelled) {
        static Result refuse(final Refusal kind, final String why) {
            return new Result(Optional.of(kind), Optional.of(why), Optional.empty());
        }

        static Result pass(final Optional<PickReport> cancelled) {
            return new Result(Optional.empty(), Optional.empty(), cancelled);
        }
    }

    /**
     * Checks a report. A stroke's own last report that is refused still ends it, since the client's stroke is over: the
     * result then holds the cancel to hand its handler, beside the refusal.
     */
    public Result check(final PickReport r, final World w) {
        final Result result = judge(r, w);
        final boolean last = r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL;
        return result.refused().isPresent() && last && ofOpenStroke(r) ? new Result(result.kind(), result.refused(), cancelOpen()) : result;
    }

    /** Whether a stroke is open and this report is one of its own: the same number, scene, target, volume and button. */
    private boolean ofOpenStroke(final PickReport r) {
        return open != null && open.stroke() == r.stroke() && open.scene().equals(r.scene()) && open.target().equals(r.target())
                && open.volume().equals(r.volume()) && open.button() == r.button();
    }

    private Result judge(final PickReport r, final World w) {
        while (!recent.isEmpty() && w.nowNanos() - recent.peekFirst() > 1_000_000_000L) recent.pollFirst();
        if (recent.size() >= PER_SECOND) return Result.refuse(Refusal.RATE, "more than " + PER_SECOND + " picks a second");
        recent.addLast(w.nowNanos());
        if (!w.handlerKnown()) return Result.refuse(Refusal.HANDLER, "no pick handler " + r.scene());
        if (!w.playerCanPick()) return Result.refuse(Refusal.PLAYER, "the player cannot pick (dead or a spectator)");
        if (!w.targetInPlayersLevel()) return Result.refuse(Refusal.LEVEL, "the target is not in the player's level");
        final boolean click = r.phase() == PickPhase.CLICK;
        final boolean press = r.phase() == PickPhase.PRESS;
        // a stroke's later reports must be its own
        if (!press && !click && !ofOpenStroke(r)) return Result.refuse(Refusal.ORDER, "stroke " + r.stroke() + " was not pressed");
        // times: never back, and never ahead of the server's own count since the press (plus a slack)
        final long serverMs = press || click ? 0 : (w.nowNanos() - openNanos) / 1_000_000L;
        int last = press || click ? 0 : lastMillis;
        for (final PickSample s : r.samples()) {
            if (s.millis() < last) return Result.refuse(Refusal.TIME, "a sample's time goes back");
            if (s.millis() > serverMs + TIME_SLACK_MS) return Result.refuse(Refusal.TIME, "a sample's time runs ahead of the server's");
            last = s.millis();
        }
        for (final PickSample s : r.samples()) {
            if (s.at().isEmpty()) {
                // only a ray still held may be off the volume; without a point nothing here would check where the press was
                if (press || click) return Result.refuse(Refusal.PLACE, "a press with no point");
                continue;
            }
            final Anchor a = s.at().get();
            double slack = SLACK;
            if (a instanceof Anchor.EntityPoint e) {
                if (w.entityTarget().isPresent() && !w.entityTarget().get().equals(e.uuid())) return Result.refuse(Refusal.ENTITY, "a sample on another entity than the target");
                slack += ENTITY_LEAD_TICKS * Math.max(0, w.movedLastTick().apply(e.uuid()));
            }
            final Optional<Vec3> at = w.place().apply(a);
            if (at.isEmpty()) return Result.refuse(Refusal.PLACE, "a sample's place is not loaded");
            final double d = at.get().distanceTo(w.eye());
            if (d > w.reach() + slack) return Result.refuse(Refusal.REACH, String.format(Locale.ROOT, "a sample %.1f blocks away, past the reach %.1f", d, w.reach() + slack));
        }
        Optional<PickReport> cancelled = Optional.empty();
        if (click) {
            return Result.pass(cancelled);   // a click is a press alone: it opens no stroke
        } else if (press) {
            if (open != null) cancelled = Optional.of(cancelOf(open));
            open = r;
            openNanos = w.nowNanos();
            lastMillis = 0;
        } else if (r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL) {
            open = null;
        } else {
            open = r;
            lastMillis = last;
        }
        return Result.pass(cancelled);
    }

    /** Ends the open stroke for the server (logout, death, travel): the cancel to hand its handler, if one was open. */
    public Optional<PickReport> cancelOpen() {
        if (open == null) return Optional.empty();
        final PickReport c = cancelOf(open);
        open = null;
        return Optional.of(c);
    }

    /** The stroke open now, or -1. */
    public int open() {
        return open == null ? -1 : open.stroke();
    }

    private static PickReport cancelOf(final PickReport r) {
        final PickSample last = r.samples().get(r.samples().size() - 1);
        // 0.13.0: the last sample's chips were replayed when it came; the cancel carries none (the analyst's check 8 b)
        final PickSample bare = new PickSample(last.at(), last.face(), last.part(), last.millis());
        return new PickReport(r.scene(), r.target(), r.volume(), r.button(), PickPhase.CANCEL, r.stroke(), List.of(bare));
    }
}
