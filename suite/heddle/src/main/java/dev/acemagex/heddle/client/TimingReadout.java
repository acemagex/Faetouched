package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.timed.TimingEcho;
import dev.acemagex.heddle.timed.TimingPress;
import dev.acemagex.heddle.timed.TimingStats;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * B-138's timing readout on the client (suite/heddle/docs/timing-readout.md), on while the client setting
 * {@code timing.timing_readout} is: for each judged press, how far it was from the beat on the client's clock, from the
 * cue's window colour as drawn (its first and last frame), from the beat's sound as asked for, and how long the click
 * took to be sent, to reach the server (in the same game) and to show the block gone. One chat line per press once its
 * moments are in, a running summary every 10 presses ({@code /heddle timing} at any time), and a row per press in
 * {@code heddle-timing/timing-<when>.csv} in the game folder. Client thread. Internal.
 */
final class TimingReadout {

    private static final Logger LOG = LogUtils.getLogger();
    /** How long after its beat a press waits for its moments (the yellow frame's end, the server, the break). */
    private static final long SETTLE_NANOS = 600_000_000L;
    private static final int KEEP_BEATS = 64;

    private final TimingStats stats = new TimingStats();
    /** Per run (wire) and beat: [first frame in the window colour, last such frame, the sound asked for]. */
    private final Map<Integer, Map<Long, long[]>> beats = new HashMap<>();
    private final List<Pending> pending = new ArrayList<>();
    private Writer log;
    private Path logPath;
    private boolean logFailed;
    private int printed;

    private static final class Pending {
        final int wire;
        final long beat;
        final boolean hit;
        final long press;
        final long beatAt;
        final long sent;
        final BlockPos pos;
        long brokeSeen = TimingPress.NONE;

        Pending(final int wire, final long beat, final boolean hit, final long press, final long beatAt, final long sent, final BlockPos pos) {
            this.wire = wire;
            this.beat = beat;
            this.hit = hit;
            this.press = press;
            this.beatAt = beatAt;
            this.sent = sent;
            this.pos = pos;
        }
    }

    boolean on() {
        return ClientConfig.timingReadout();
    }

    private long[] slot(final int wire, final long beat) {
        final Map<Long, long[]> m = beats.computeIfAbsent(wire, w -> new HashMap<>());
        if (m.size() > KEEP_BEATS) m.keySet().removeIf(b -> b < beat - KEEP_BEATS / 2);
        return m.computeIfAbsent(beat, b -> new long[] {TimingPress.NONE, TimingPress.NONE, TimingPress.NONE});
    }

    /** A frame drawn with a run's cue in its window colour for this beat (as BeatCue decides it). */
    void frameInWindow(final int wire, final long beat, final long nanos) {
        final long[] s = slot(wire, beat);
        if (s[0] == TimingPress.NONE) s[0] = nanos;
        s[1] = nanos;
    }

    /** The client asked for a beat's sound. */
    void sound(final int wire, final long beat, final long nanos) {
        final long[] s = slot(wire, beat);
        if (s[2] == TimingPress.NONE) s[2] = nanos;
    }

    /** A judged press: sent is when its hit went to the server (MIN_VALUE for a mistimed press). */
    void press(final int wire, final long beat, final boolean hit, final long press, final long beatAt, final long sent, final BlockPos pos) {
        pending.add(new Pending(wire, beat, hit, press, beatAt, sent, pos == null ? null : pos.immutable()));
    }

    void forget(final int wire) {
        beats.remove(wire);
    }

    /** Each frame: a pending hit's block, seen gone; a press whose moments are in, printed. */
    void frame(final long now) {
        if (pending.isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        for (final Iterator<Pending> it = pending.iterator(); it.hasNext();) {
            final Pending p = it.next();
            if (p.hit && p.brokeSeen == TimingPress.NONE && p.pos != null && mc.level != null && mc.level.getBlockState(p.pos).isAir()) p.brokeSeen = now;
            if (now - Math.max(p.press, p.beatAt) < SETTLE_NANOS) continue;
            it.remove();
            finish(p);
        }
    }

    private void finish(final Pending p) {
        // looked up, never made: a run that stopped inside the settle time was forgotten, and its beats stay forgotten
        final Map<Long, long[]> run = beats.get(p.wire);
        final long[] found = run == null ? null : run.get(p.beat);
        final long[] s = found != null ? found : new long[] {TimingPress.NONE, TimingPress.NONE, TimingPress.NONE};
        long received = TimingPress.NONE;
        String verdict = null;
        double serverOffset = Double.NaN;
        if (p.hit) {
            final var echo = TimingEcho.take(p.wire, p.beat);
            if (echo.isPresent()) {
                received = echo.get().receivedNanos();
                verdict = echo.get().verdict() == null ? "accepted" : "refused: " + echo.get().verdict();
                serverOffset = echo.get().serverOffsetTicks() * 50;
            }
        }
        final TimingPress t = new TimingPress(p.beat, p.hit, p.press, p.beatAt, s[0], s[1], s[2], p.sent, received, verdict, serverOffset, p.brokeSeen);
        t.addTo(stats);
        say(Component.literal("[timing] " + t.line()).withStyle(p.hit ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        if (++printed % 10 == 0) say(Component.literal("[timing] mean " + stats.summary()).withStyle(ChatFormatting.YELLOW));
        write(t);
    }

    String summary() {
        return stats.summary();
    }

    void reset() {
        stats.reset();
        printed = 0;
    }

    Path logPath() {
        return logPath;
    }

    private static void say(final Component line) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.gui.getChat().addMessage(line);
    }

    /** One row in the session's file, with the shifts in force, so the author's numbers carry their settings. */
    private void write(final TimingPress t) {
        if (logFailed) return;
        try {
            if (log == null) {
                final Path dir = FMLPaths.GAMEDIR.get().resolve("heddle-timing");
                Files.createDirectories(dir);
                logPath = dir.resolve("timing-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv");
                log = Files.newBufferedWriter(logPath, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                log.write(TimingPress.csvHeader() + ",cue_lead_ms,sound_lead_ms,sound_on_frame,judge_centre_ms\n");
            }
            log.write(t.csvRow() + "," + ClientConfig.cueLeadNanos() / 1_000_000 + "," + ClientConfig.soundLeadNanos() / 1_000_000 + ","
                    + ClientConfig.soundOnFrame() + "," + ClientConfig.judgeCentreNanos() / 1_000_000 + "\n");
            log.flush();
        } catch (final IOException e) {
            logFailed = true;
            LOG.error("Heddle: the timing readout could not write its file; chat lines go on", e);
        }
    }
}
