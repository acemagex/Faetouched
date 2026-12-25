package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * The memory step's rules, pure (docs/api-sketch-0.3.md, section 4): drawing a sequence from a pool of anchors, the
 * showing's timetable on the world's game time (the same on every client), judging an answer, and the score. No game
 * state: a plain test runs it.
 */
public final class Recall {

    /** Whether an anchor may flash twice in a sequence. */
    public enum Repeats { NEVER, APART, ANY }

    /** What an answer is judged against: a face (any point of the flashed face counts) or a point (within a radius). */
    public enum Judge { FACE, POINT }

    /** What a miss does: the attempt ends there, or goes on to the end. */
    public enum OnMiss { END, CONTINUE }

    private Recall() {
    }

    /**
     * A sequence of {@code length} indexes into a pool of {@code pool} anchors: with {@code NEVER} each at most once (the
     * length cut to the pool), with {@code APART} never the same twice in a row, with {@code ANY} freely. Empty for an
     * empty pool; with {@code APART} and a pool of one, that one anchor once.
     */
    public static int[] draw(final int pool, final int length, final Repeats repeats, final Random random) {
        if (pool <= 0 || length <= 0) return new int[0];
        if (repeats == Repeats.NEVER) {
            final List<Integer> left = new ArrayList<>();
            for (int i = 0; i < pool; i++) left.add(i);
            final int n = Math.min(length, pool);
            final int[] out = new int[n];
            for (int k = 0; k < n; k++) out[k] = left.remove(random.nextInt(left.size()));
            return out;
        }
        if (repeats == Repeats.APART && pool == 1) return new int[] {0};
        final int[] out = new int[length];
        for (int k = 0; k < length; k++) {
            int i = random.nextInt(pool);
            if (repeats == Repeats.APART && k > 0 && i == out[k - 1]) i = (i + 1 + random.nextInt(pool - 1)) % pool;
            out[k] = i;
        }
        return out;
    }

    /** The game time flash {@code k} starts. */
    public static long flashStart(final long show, final int k, final int flash, final int gap) {
        return show + (long) k * (flash + gap);
    }

    /** The game time the showing ends (the last flash's end): answers are taken from then. */
    public static long showEnd(final long show, final int n, final int flash, final int gap) {
        return n <= 0 ? show : flashStart(show, n - 1, flash, gap) + flash;
    }

    /**
     * A frame's game time. The partial tick is cast first: a long plus a float is a float, which loses the fraction in an
     * old world (from 2^23 ticks) and then steps by 2 ticks (from 2^24).
     */
    public static double time(final long gameTime, final float partialTick) {
        return gameTime + (double) partialTick;
    }

    /** Which flash is lit at a game time (ticks with the partial tick), or -1 between flashes, before and after. */
    public static int litAt(final double time, final long show, final int n, final int flash, final int gap) {
        if (n <= 0 || time < show) return -1;
        final double since = time - show;
        final int k = (int) Math.floor(since / (flash + gap));
        if (k >= n) return -1;
        return since - (double) k * (flash + gap) < flash ? k : -1;
    }

    /**
     * Whether a click at {@code hit} answers a flash at {@code at} rightly: on the flashed block (any of its faces: "blocks
     * flash", the author's words), or within {@code radius} of the flashed point.
     */
    public static boolean right(final Judge judge, final Anchor.Face at, final Anchor.Face hit, final double radius) {
        if (judge == Judge.FACE) return at.pos().equals(hit.pos());
        final Vec3 a = at.world();
        return a.distanceTo(hit.world()) <= radius + 1e-9;
    }

    /** Whether the attempt is over: every flash answered, or (ending at a miss) a wrong answer given. */
    public static boolean over(final List<Boolean> answers, final int n, final OnMiss onMiss) {
        if (answers.size() >= n) return true;
        return onMiss == OnMiss.END && answers.contains(Boolean.FALSE);
    }

    /**
     * Whether a take-up shows the sequence again (the author's R7: the attempt stays open, the showing not repeated): only
     * when nothing has been answered and nobody held the stint as its showing began (it began as its holder left).
     */
    public static boolean showAgain(final boolean answered, final boolean seen) {
        return !answered && !seen;
    }

    /** The faint glow on a flashed point's block (the author's R4): the flash's colour at a quarter of its opacity. */
    public static int faint(final int argb) {
        final int alpha = (argb >>> 24) / 4;
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    /**
     * A looping showing's period (0.4.0): one pass (the flashes and the gaps between them, as {@link #showEnd}) and then
     * {@code loopGap} ticks before the next; 0 for no flashes.
     */
    public static long period(final int n, final int flash, final int gap, final int loopGap) {
        return n <= 0 ? 0 : showEnd(0, n, flash, gap) + Math.max(0, loopGap);
    }

    /** The pass a game time falls in, from 0; always 0 for a showing that does not loop ({@code loopGap} below 0). */
    public static long pass(final double time, final long show, final int n, final int flash, final int gap, final int loopGap) {
        if (loopGap < 0 || n <= 0 || time < show) return 0;
        final long p = period(n, flash, gap, loopGap);
        return p <= 0 ? 0 : (long) Math.floor((time - show) / p);
    }

    /** The game time the pass a game time falls in began (the showing's start for one that does not loop). */
    public static long passStart(final double time, final long show, final int n, final int flash, final int gap, final int loopGap) {
        return show + pass(time, show, n, flash, gap, loopGap) * period(n, flash, gap, loopGap);
    }

    /**
     * Which flash is lit at a game time, for a showing that loops ({@code loopGap} at least 0: pass after pass, the gap
     * between them dark) or plays once ({@code loopGap} below 0, as {@link #litAt(double, long, int, int, int)}).
     */
    public static int litAt(final double time, final long show, final int n, final int flash, final int gap, final int loopGap) {
        if (loopGap < 0) return litAt(time, show, n, flash, gap);
        return litAt(time, passStart(time, show, n, flash, gap, loopGap), n, flash, gap);
    }

    /**
     * Whether a client still draws a showing (0.4.0): a looping one ({@code loopGap} at least 0) stops at the first
     * answer, the author's "until the first left click"; one that plays once ends by its own time, as in 0.3.x.
     */
    public static boolean drawn(final int loopGap, final boolean answered) {
        return loopGap < 0 || !answered;
    }

    /**
     * The pause a begun showing keeps in its state (0.4.0): the setting's for a looping one, -1 (none written) for one
     * that plays once, so a one-pass state is 0.3.x's and plays once.
     */
    public static int loopGapAtBegin(final boolean loop, final int loopGap) {
        return loop ? loopGap : -1;
    }

    /** How wide a flash's outline is drawn (0.5.0): the client draws Heddle's widths of the same names. */
    public enum Width { THIN, MEDIUM, THICK }

    /**
     * Which flash's block is outlined (0.5.0, B-171): the lit flash's while a flash is lit, the showing is drawn and the
     * step has an outline; -1 otherwise (between flashes, in the pause between passes, after the first answer, once a
     * one-pass showing has ended, or with no outline).
     */
    public static int outlined(final int lit, final boolean drawn, final boolean hasOutline) {
        return hasOutline && drawn && lit >= 0 ? lit : -1;
    }

    /** What a right-click asking for a replay does (0.4.0). */
    public enum ReplayAnswer { SILENT, REFUSED, REPLAYED }

    /**
     * A replay asked for: a looping showing needs none and says nothing (the author met "it cannot be shown again now"
     * on every other block of the vein); one that plays once replays while replays are left, the showing is over and
     * nothing is answered, and otherwise refuses, as in 0.3.x.
     */
    public static ReplayAnswer replay(final boolean looping, final boolean answered, final int replaysLeft, final long now, final long showEnd) {
        if (looping) return ReplayAnswer.SILENT;
        if (answered || replaysLeft <= 0 || now < showEnd) return ReplayAnswer.REFUSED;
        return ReplayAnswer.REPLAYED;
    }

    /** A flash as a client knows it: its showing's start and its index; {@link Long#MIN_VALUE} while none is lit. */
    public static long flashKey(final long show, final int lit) {
        return lit < 0 ? Long.MIN_VALUE : show * 64 + lit;
    }

    /** Whether a flash's sound plays: once a flash, as it lights, never again when it is only drawn again. */
    public static boolean sounds(final long flashKey, final long soundedLast) {
        return flashKey != Long.MIN_VALUE && flashKey != soundedLast;
    }

    // ---- 0.6.0 (B-172): the flash's looks and the answer's note, pure so the tests and mutants reach them ----------

    /** The last hue of a spectrum (0.6.0): violet, 270 degrees round from red. */
    public static final double SPECTRUM_END = 270;

    /**
     * Flash {@code i} of {@code n} in a spectrum (0.6.0, the author's "from red to violet, evenly spaced by the sequence
     * length"): fully saturated and bright, its hue {@link #SPECTRUM_END} x i / (n - 1) degrees, with {@code argb}'s alpha.
     * One flash is red. A plain hue swap would leave the default white white, so saturation and value are set too.
     */
    public static int spectrum(final int argb, final int i, final int n) {
        final double hue = n <= 1 ? 0 : SPECTRUM_END * Math.max(0, Math.min(i, n - 1)) / (n - 1);
        final double h = hue / 60;
        final int sector = (int) Math.floor(h) % 6;
        final double f = h - Math.floor(h);
        final double up = f;
        final double down = 1 - f;
        final double[] rgb = switch (sector) {
            case 0 -> new double[] {1, up, 0};
            case 1 -> new double[] {down, 1, 0};
            case 2 -> new double[] {0, 1, up};
            case 3 -> new double[] {0, down, 1};
            case 4 -> new double[] {up, 0, 1};
            default -> new double[] {1, 0, down};
        };
        final int r = (int) Math.round(rgb[0] * 255);
        final int g = (int) Math.round(rgb[1] * 255);
        final int b = (int) Math.round(rgb[2] * 255);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /**
     * How long the lit flash has been lit, in ticks (0.6.0), at a game time: -1 when none is lit. As {@link #litAt(double,
     * long, int, int, int, int)}, looping or not.
     */
    public static double litFor(final double time, final long show, final int n, final int flash, final int gap, final int loopGap) {
        final long start = loopGap < 0 ? show : passStart(time, show, n, flash, gap, loopGap);
        final int k = litAt(time, start, n, flash, gap);
        return k < 0 ? -1 : time - start - (double) k * (flash + gap);
    }

    /**
     * A flash's opacity as it fades in (0.6.0, the author's "fade in on an exponent curve"): {@code (t / (share x flash))
     * ^ exponent} over the first share of the flash's ticks, then 1; 1 at any time when there is no fade (share at or
     * below 0).
     */
    public static float fade(final double litFor, final int flash, final double share, final double exponent) {
        if (share <= 0 || litFor < 0) return 1;
        final double span = share * flash;
        if (span <= 0 || litFor >= span) return 1;
        return (float) Math.pow(Math.max(0, litFor) / span, exponent);
    }

    /** A colour with its alpha scaled by {@code by} (0 to 1). */
    public static int withAlpha(final int argb, final float by) {
        final int a = Math.round((argb >>> 24) * Math.max(0, Math.min(1, by)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** The lowest and highest pitch a sound plays at (the game's own clamp). */
    public static final float MIN_PITCH = 0.5F;
    public static final float MAX_PITCH = 2F;

    /**
     * The answer note's pitch for the {@code k}-th right answer, from 0 (0.6.0, the author's "an escalating pitch"):
     * {@code base x 2^(k x step / 12)}, {@code step} semitones a right answer, kept within the game's pitches.
     */
    public static float answerPitch(final float base, final int k, final int step) {
        final double p = base * Math.pow(2, Math.max(0, k) * (double) step / 12);
        return (float) Math.max(MIN_PITCH, Math.min(MAX_PITCH, p));
    }

    /** How far off its face a free-point flash sits (0.6.0): enough for the light to be read in the block in front. */
    public static final double LIFT = 0.001;

    /**
     * A flash at a face point drawn as a free point (0.6.0, point 7): Heddle clips a decal to its face only when it is
     * anchored on one, so a flash near an edge was cut off. The point lies {@link #LIFT} out along the face's normal, so
     * the block Heddle reads the light in is the one in front of the face on every side (on the face itself it read the
     * ore block on the north, west and down faces, which is dark); the normal turns the decal as the face's own frame. A
     * point on the face's edge (a web's corner) is kept {@link #LIFT} inside it too, or the light would be read in the
     * block beside the one in front.
     */
    public static Anchor.Point flashAnchor(final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, final Anchor.Face at) {
        final Vec3 n = Vec3.atLowerCornerOf(at.face().getNormal());
        final float lo = (float) LIFT;
        final float hi = 1 - lo;
        final Anchor.Face inside = new Anchor.Face(at.pos(), at.face(), Math.max(lo, Math.min(hi, at.u())), Math.max(lo, Math.min(hi, at.v())));
        return new Anchor.Point(dimension, inside.world().add(n.scale(LIFT)), java.util.Optional.of(n));
    }

    /**
     * The dots on a web (0.6.0, point 6): a mark {@code length} long at each notch, centred on it but never starting
     * below 0 (Heddle refuses a mark that does), in {@code argb}; at most {@code max}.
     */
    public static List<dev.acemagex.heddle.api.Drawing.Mark> dotMarks(final List<Float> notches, final float length, final int argb, final int max) {
        final List<dev.acemagex.heddle.api.Drawing.Mark> out = new ArrayList<>();
        for (final float at : notches) {
            if (out.size() >= max) break;
            out.add(new dev.acemagex.heddle.api.Drawing.Mark(Math.max(0, at - length / 2), length, argb));
        }
        return out;
    }

    /**
     * The answers to highlight (0.6.0, point 3): of the answers past the {@code seen} a client already knew, the right
     * ones. A client seeing the step for the first time passes {@code seen} equal to the count, so nothing old is
     * highlighted again; a wrong answer is never highlighted.
     */
    public static List<Integer> newRights(final int seen, final List<Boolean> rights) {
        final List<Integer> out = new ArrayList<>();
        for (int i = Math.max(0, seen); i < rights.size(); i++) if (Boolean.TRUE.equals(rights.get(i))) out.add(i);
        return out;
    }

    /** The right answers in a list, counted (which note a new right answer plays: the count before it). */
    public static int rightCount(final List<Boolean> rights) {
        int k = 0;
        for (final Boolean b : rights) if (Boolean.TRUE.equals(b)) k++;
        return k;
    }

    /** The score: right answers over the sequence's length (a flash never answered counts wrong); 0 for no sequence. */
    public static double score(final List<Boolean> answers, final int n) {
        if (n <= 0) return 0;
        int right = 0;
        for (final Boolean b : answers) if (Boolean.TRUE.equals(b)) right++;
        return (double) right / n;
    }
}
