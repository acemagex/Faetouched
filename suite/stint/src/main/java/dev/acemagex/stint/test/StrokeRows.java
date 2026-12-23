package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.api.StrokeView;
import dev.acemagex.stint.step.TracePicks;
import dev.acemagex.stint.step.TraceStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Stint 0.16.0's rows for a trace of one stroke: what begins it, and that each of its ends ends it once. The files are
 * {@code stint:test/stroke} (one line down a block's north face, done within 20 ticks) and {@code stint:test/stroke_after} (the
 * same line traced as ever, then once more in one stroke) and {@code stint:test/stroke_optional} (two such lines, each optional
 * and before a required step). Every report goes in where Heddle hands Stint a player's, as their
 * client makes it. Run and logged as {@link CarveRows}' are. Internal: test only.
 */
final class StrokeRows {

    private static final List<String> ROWS = List.of("stroke-old", "stroke-held", "stroke-release", "stroke-away", "stroke-time", "stroke-screen", "stroke-logout", "stroke-waits", "trace-optional");
    private static final TracePicks PICKS = new TracePicks();
    private static final int WITHIN = 20;
    /** The line, in blocks above the block's foot. */
    private static final double TOP = 0.9;
    private static final double FOOT = 0.2;
    private static boolean listening;
    private static final List<Resolved> RESOLVED = new ArrayList<>();
    private static int players;

    /** A trace that resolved, and when. */
    private record Resolved(TargetIdentity on, StepView step, StepReason reason, long at) { }

    private StrokeRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        if (!listening) {
            NeoForge.EVENT_BUS.addListener(StepResolvedEvent.class, e -> {
                if (e.step().type().equals(TraceStep.ID)) RESOLVED.add(new Resolved(e.record().identity(), e.step(), e.reason(), Stint.engine().now()));
            });
        }
        listening = true;
        final Smith s = new Smith(level, CarveRows.place(level, 70 + at), row, switch (row) {
            case "stroke-old", "stroke-held" -> Blocks.TUFF_BRICKS;
            case "trace-optional" -> Blocks.CHISELED_TUFF_BRICKS;
            default -> Blocks.POLISHED_TUFF;
        });
        final String why = switch (row) {
            case "stroke-old" -> old(s);
            case "stroke-held" -> held(s);
            case "stroke-release" -> release(s);
            case "stroke-away" -> away(s);
            case "stroke-time" -> time(s);
            case "stroke-screen" -> screen(s);
            case "stroke-logout" -> logout(s);
            case "trace-optional" -> optional(s);
            default -> waits(s);
        };
        if (CarveRows.GOING_ON.equals(why)) return true;
        if (why == null) CarveRows.ok(row);
        else CarveRows.fail(row, why);
        return true;
    }

    /** One block with a line on it, and the player before it. */
    private static final class Smith {
        final ServerLevel level;
        final BlockPos pos;
        final String row;
        FakePlayer p;
        TargetIdentity on;

        Smith(final ServerLevel level, final BlockPos pos, final String row, final Block block) {
            this.level = level;
            this.pos = pos;
            this.row = row;
            level.setBlock(pos, block.defaultBlockState(), 3);
            RESOLVED.clear();
            enter();
        }

        /** Somebody new steps up to it and takes it up: a player who logged out is never the same one again. */
        void enter() {
            players++;
            p = FakePlayerFactory.get(level, new GameProfile(new UUID(0x5717a7e500004000L, 0x8000000000005000L + players), "stint_stroke_" + players));
            final Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 0, -2);
            p.moveTo(at.x, at.y, at.z, 0F, 0F);
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            on = CarveRows.mark(Stint.engine(), p, pos, Direction.NORTH).map(RecordView::identity).orElse(on);
        }

        long now() {
            return Stint.engine().now();
        }

        Optional<StepView> step(final String id) {
            return Stint.engine().get(on).flatMap(r -> CarveRows.step(r, id));
        }

        boolean open(final String id) {
            return step(id).map(StepView::state).orElse(null) == StepState.PENDING;
        }

        boolean begun(final String id) {
            return step(id).flatMap(StepView::stroke).filter(s -> s.began().isPresent()).isPresent();
        }

        void report(final PickPhase phase, final int stroke, final PickSample... samples) {
            PICKS.picked(new PickEvent(p, new PickReport(TracePicks.SCENE, on, "f.0", PickButton.USE, phase, stroke, List.of(samples))));
        }

        void press(final int stroke) {
            report(PickPhase.PRESS, stroke, at(TOP, 0));
        }

        /** The ray down the line, from one height to another, a sample every twentieth of a block. */
        void draw(final int stroke, final double from, final double to) {
            for (double y = from; y >= to - 1e-9; y -= 0.05) report(PickPhase.SAMPLES, stroke, at(y, 100));
        }

        void release(final int stroke) {
            report(PickPhase.RELEASE, stroke, at(FOOT, 200));
        }

        /** The north face's u runs from +x to -x, v from top to bottom. */
        PickSample at(final double y, final int millis) {
            return new PickSample(Optional.of(new Anchor.Face(pos, Direction.NORTH, 0.5F, (float) (1 - y))), Direction.NORTH, 0, millis);
        }

        /** The step after a line is done: it asks for nothing more. */
        boolean done(final String id) {
            return StintApi.stints().act(p, on, id, new TestOpen.Score(1)) instanceof ActResult.Taken;
        }

        void logOut() {
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
        }

        /** Null when the one stroke ended so, once, passing its step with a score between these, and its word was told; else what is wrong. */
        String ended(final StrokeEnd how, final StepReason reason, final double least, final double most) {
            final List<Resolved> all = RESOLVED.stream().filter(r -> r.on().equals(on) && r.step().stroke().isPresent()).toList();
            if (all.size() != 1) return "the stroke ended " + all.size() + " times: " + all;
            final StepView step = all.get(0).step();
            if (step.state() != StepState.PASSED || !step.stroke().get().end().equals(Optional.of(how)) || all.get(0).reason() != reason) return "not ended as " + how + " with " + reason + ": " + all;
            final double score = step.score().orElse(-1);
            if (score < least || score > most) return "score " + score + ", expected " + least + " to " + most;
            final String told = Stint.takeRefusalForTest(p.getScoreboardName());
            final String word = how.word().map(Component::getString).orElse("none");
            if (!told.equals(word)) return "the player was told \"" + told + "\", not \"" + word + "\"";
            return word.startsWith("stint.") ? "its word is in no language file: " + word : null;
        }
    }

    private static String later(final Smith s, final int ticks, final Supplier<String> next) {
        CarveRows.later(s.row, ticks, next);
        return CarveRows.GOING_ON;
    }

    /** A trace with no "stroke" takes any number of them, let go or cancelled, and no time ends it. */
    private static String old(final Smith s) {
        if (!s.open("first")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.6);
        s.report(PickPhase.SAMPLES, 1, PickSample.miss(120));
        s.release(1);
        return later(s, WITHIN + 5, () -> {
            s.report(PickPhase.SAMPLES, 1, PickSample.miss(1300));
            if (!s.open("first")) return "a stroke that was let go ended a trace of many: " + RESOLVED;
            final StepView first = s.step("first").orElseThrow();
            if (first.stroke().isPresent() || first.deadline().isPresent()) return "a trace of many strokes has one of its own: " + first;
            s.press(2);
            s.report(PickPhase.CANCEL, 2, s.at(TOP, 50));
            if (!s.open("first")) return "a cancelled stroke ended a trace of many: " + RESOLVED;
            s.press(3);
            s.draw(3, 0.65, FOOT);
            if (s.open("first") || RESOLVED.size() != 1) return "what was drawn in two strokes did not pass it: " + RESOLVED;
            final Resolved r = RESOLVED.get(0);
            return r.reason() == StepReason.PASSED && r.step().score().orElse(0) >= 0.95 ? null : "it passed as " + r;
        });
    }

    /** A button already down as the step opens begins nothing; the next press does. */
    private static String held(final Smith s) {
        if (!s.open("first")) return "its first trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, FOOT);
        if (s.open("first") || !s.open("second")) return "the first line did not lead to the second: " + RESOLVED;
        s.draw(1, TOP, FOOT);
        if (!s.open("second") || s.begun("second")) return "a button held since before began the stroke: " + s.step("second");
        s.release(1);
        if (!s.open("second") || s.begun("second")) return "letting go of an older stroke counted for this one: " + s.step("second");
        s.press(2);
        if (!s.begun("second")) return "a fresh press did not begin it: " + s.step("second");
        s.draw(2, TOP, FOOT);
        return s.ended(StrokeEnd.COVERED, StepReason.PASSED, 0.95, 1);
    }

    /** Let go half way: it passes with half, and no second stroke is taken. */
    private static String release(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.55);
        if (!s.open("line")) return "it ended before the button came up: " + RESOLVED;
        s.release(1);
        s.release(1);
        s.press(2);
        s.draw(2, TOP, FOOT);
        s.release(2);
        return s.ended(StrokeEnd.RELEASED, StepReason.PASSED, 0.4, 0.65);
    }

    /** A slip over an edge is not looking away; four ticks off the line's block are. */
    private static String away(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.7);
        return later(s, 2, () -> {
            s.report(PickPhase.SAMPLES, 1, PickSample.miss(100));
            if (!s.open("line")) return "a slip of two ticks ended it: " + RESOLVED;
            s.draw(1, 0.65, 0.6);
            return later(s, 3, () -> {
                s.report(PickPhase.SAMPLES, 1, PickSample.miss(250));
                if (!s.open("line")) return "a second slip, the line seen in between, ended it: " + RESOLVED;
                return later(s, 2, () -> {
                    s.report(PickPhase.SAMPLES, 1, PickSample.miss(350), PickSample.miss(360));
                    s.release(1);
                    return s.ended(StrokeEnd.LOOKED_AWAY, StepReason.PASSED, 0.3, 0.6);
                });
            });
        });
    }

    /** Its time is the server's: a client that says a minute has passed does not end it, and one that says none has does not stretch it. */
    private static String time(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        final long pressed = s.now();
        s.draw(1, TOP, 0.75);
        return later(s, WITHIN - 1, () -> {
            s.report(PickPhase.SAMPLES, 1, s.at(0.7, 60_000));
            if (!s.open("line")) return "a client's own time ended it: " + RESOLVED;
            s.report(PickPhase.SAMPLES, 1, s.at(0.65, 1));
            CarveRows.once(s.row, () -> !s.open("line"), () -> {
                s.report(PickPhase.SAMPLES, 1, s.at(0.6, 2));
                s.release(1);
                final String why = s.ended(StrokeEnd.OUT_OF_TIME, StepReason.DEADLINE_PASSED, 0.25, 0.5);
                if (why != null) return why;
                final long took = RESOLVED.get(0).at() - pressed;
                return took == WITHIN ? null : "it ended after " + took + " ticks of the server, not " + WITHIN;
            });
            return CarveRows.GOING_ON;
        });
    }

    /** A screen opened in front of the player: Heddle's client cancels the stroke, and they are still there. */
    private static String screen(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.55);
        s.report(PickPhase.CANCEL, 1, s.at(0.55, 300));
        s.release(1);
        return s.ended(StrokeEnd.INTERRUPTED, StepReason.PASSED, 0.4, 0.65);
    }

    /** A logout ends it once, whether Heddle's cancel or the end of the session comes first (at a logout the one, at a death the other). */
    private static String logout(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.55);
        s.p.disconnect();
        s.report(PickPhase.CANCEL, 1, s.at(0.55, 300));
        s.logOut();
        final String first = s.ended(StrokeEnd.LEFT, StepReason.PASSED, 0.4, 0.65);
        if (first != null) return "the cancel first: " + first;
        final Smith t = new Smith(s.level, s.pos, s.row, Blocks.POLISHED_TUFF);
        if (!t.open("line")) return "its trace is not open again: " + CarveRows.lastStart;
        t.press(1);
        t.draw(1, TOP, 0.55);
        t.p.disconnect();
        t.logOut();
        t.report(PickPhase.CANCEL, 1, t.at(0.55, 300));
        final String second = t.ended(StrokeEnd.LEFT, StepReason.LEFT, 0.4, 0.65);
        return second == null ? null : "the session first: " + second;
    }

    /** An optional line is skipped as the next required step is done, a stroke on it with it, and that stroke is nothing to the next line. */
    private static String optional(final Smith s) {
        if (!s.open("line") || !s.open("go")) return "its line and the step after it are not open together: " + CarveRows.lastStart;
        s.press(1);
        s.draw(1, TOP, 0.55);
        if (!s.begun("line") || !s.done("go")) return "the step after the line could not be done with a stroke on the line: " + s.step("line");
        final List<Resolved> skipped = RESOLVED.stream().filter(r -> r.step().id().equals("line")).toList();
        if (skipped.size() != 1 || skipped.get(0).step().state() != StepState.SKIPPED || skipped.get(0).step().score().isPresent()) return "the line was not skipped, once: " + skipped;
        s.draw(1, 0.5, FOOT);
        s.release(1);
        if (!s.open("after") || s.begun("after")) return "a stroke on the line before counted for the next: " + s.step("after");
        return later(s, WITHIN + 5, () -> {
            if (RESOLVED.stream().filter(r -> r.step().id().equals("line")).count() != 1) return "the time of a skipped line ran out all the same: " + RESOLVED;
            s.press(2);
            s.draw(2, TOP, FOOT);
            final StepView after = s.step("after").orElseThrow();
            if (after.state() != StepState.PASSED || !after.stroke().flatMap(StrokeView::end).equals(Optional.of(StrokeEnd.COVERED))) return "the next line was not drawn: " + after;
            if (!s.done("end") || Stint.engine().get(s.on).isPresent()) return "the stint did not end: " + Stint.engine().get(s.on);
            return s.level.getBlockState(s.pos).is(Blocks.CHISELED_TUFF_BRICKS) ? null : "what it stood on is gone: " + s.level.getBlockState(s.pos);
        });
    }

    /** Left before it began, the line waits whole for whoever comes next. */
    private static String waits(final Smith s) {
        if (!s.open("line")) return "its trace is not open: " + CarveRows.lastStart;
        s.p.disconnect();
        s.logOut();
        if (!s.open("line") || s.begun("line") || !RESOLVED.isEmpty()) return "leaving before the stroke began changed it: " + RESOLVED;
        return later(s, WITHIN + 5, () -> {
            if (!s.open("line")) return "its time ran before anyone pressed: " + RESOLVED;
            s.enter();
            s.press(1);
            s.draw(1, TOP, FOOT);
            return s.ended(StrokeEnd.COVERED, StepReason.PASSED, 0.95, 1);
        });
    }
}
