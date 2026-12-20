package dev.acemagex.heddle.timed;

import java.util.Locale;

/**
 * One judged press in B-138's timing readout: every moment as a System.nanoTime reading (Long.MIN_VALUE: not seen),
 * and what it prints. Each offset is the press minus the moment, in milliseconds: positive when the press came after
 * it. The moments after the press (the click sent, the server's receipt, the break seen) are the other way round, the
 * moment minus the press, so they read as delays. Plain logic, tested without a game. Internal.
 *
 * @param beat          the beat aimed at, as the client judged it
 * @param hit           the client's judgement: inside the window (sent as a hit) or not (a mistimed press)
 * @param press         when the key or button went down (the input event, so to within a frame)
 * @param beatAt        when that beat falls on the client's beat clock (exact)
 * @param frameStart    the first frame the cue was drawn in its window colour for that beat
 * @param frameEnd      the last such frame
 * @param sound         when the client asked for that beat's sound
 * @param sent          when the hit was sent (the game tick after the press); MIN_VALUE for a mistimed press
 * @param received      when the server received it (same game only)
 * @param serverVerdict the server's verdict: "accepted", the reason it refused, or null when not known
 * @param serverOffsetMs where the server's own clock stood against the beat when the hit arrived (NaN: not known)
 * @param brokeSeen     when the client first saw the block gone
 */
public record TimingPress(long beat, boolean hit, long press, long beatAt, long frameStart, long frameEnd, long sound, long sent,
        long received, String serverVerdict, double serverOffsetMs, long brokeSeen) {

    public static final long NONE = Long.MIN_VALUE;

    /** The names of the moments, in the order they print. */
    public static final String[] MOMENTS = { "beat", "frame", "sound", "sent", "server", "break" };

    public double vsBeat() {
        return TimingStats.ms(press, beatAt);
    }

    public double vsFrameStart() {
        return TimingStats.ms(press, frameStart);
    }

    public double vsFrameEnd() {
        return TimingStats.ms(press, frameEnd);
    }

    /** The press against the middle of the yellow frame as drawn. */
    public double vsFrameMiddle() {
        return frameStart == NONE || frameEnd == NONE ? Double.NaN : TimingStats.ms(press, frameStart) - TimingStats.ms(frameEnd, frameStart) / 2;
    }

    public double vsSound() {
        return TimingStats.ms(press, sound);
    }

    public double sentAfter() {
        return TimingStats.ms(sent, press);
    }

    public double receivedAfter() {
        return TimingStats.ms(received, press);
    }

    public double brokeAfter() {
        return TimingStats.ms(brokeSeen, press);
    }

    /** Adds this press to the running figures, one value per moment. */
    public void addTo(final TimingStats stats) {
        stats.add("beat", vsBeat());
        stats.add("frame", vsFrameMiddle());
        stats.add("sound", vsSound());
        stats.add("sent", sentAfter());
        stats.add("server", receivedAfter());
        stats.add("break", brokeAfter());
    }

    /** The chat line: "b37 HIT | beat +18 | frame +19 (yellow +118..-80) | sound -9 | sent +31 | server +33 accepted (srv +30) | break +81". */
    public String line() {
        final StringBuilder b = new StringBuilder();
        b.append('b').append(beat).append(hit ? " HIT" : " MISS");
        b.append(" | beat ").append(TimingStats.signed(vsBeat()));
        b.append(" | frame ").append(TimingStats.signed(vsFrameMiddle()))
                .append(" (yellow ").append(TimingStats.signed(vsFrameStart())).append("..").append(TimingStats.signed(vsFrameEnd())).append(')');
        b.append(" | sound ").append(TimingStats.signed(vsSound()));
        if (hit) {
            b.append(" | sent ").append(TimingStats.signed(sentAfter()));
            b.append(" | server ").append(received == NONE ? "-" : TimingStats.signed(receivedAfter()))
                    .append(' ').append(serverVerdict == null ? "?" : serverVerdict);
            if (Double.isFinite(serverOffsetMs)) b.append(" (srv ").append(TimingStats.signed(serverOffsetMs)).append(')');
            b.append(" | break ").append(TimingStats.signed(brokeAfter()));
        }
        return b.toString();
    }

    /** The log file's header line, matching {@link #csvRow}. */
    public static String csvHeader() {
        return "beat,client,press_vs_beat_ms,press_vs_frame_middle_ms,press_vs_frame_start_ms,press_vs_frame_end_ms,press_vs_sound_ms,"
                + "sent_after_press_ms,server_after_press_ms,server_verdict,server_clock_vs_beat_ms,break_seen_after_press_ms";
    }

    public String csvRow() {
        return String.join(",", Long.toString(beat), hit ? "hit" : "mistimed", f(vsBeat()), f(vsFrameMiddle()), f(vsFrameStart()), f(vsFrameEnd()),
                f(vsSound()), f(sentAfter()), f(receivedAfter()), serverVerdict == null ? "" : '"' + serverVerdict.replace("\"", "'") + '"',
                f(serverOffsetMs), f(brokeAfter()));
    }

    private static String f(final double ms) {
        return Double.isFinite(ms) ? String.format(Locale.ROOT, "%.1f", ms) : "";
    }
}
