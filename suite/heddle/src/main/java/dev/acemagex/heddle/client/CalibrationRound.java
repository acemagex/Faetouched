package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.timed.BeatClock;
import dev.acemagex.heddle.timed.Calibration;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * B-138's calibration on the client, for ordinary play (no test switch): {@code /heddle calibrate sound} plays a beat
 * you can only hear, {@code /heddle calibrate sight} one you can only see (a square above the crosshair in the
 * {@code /heddle cue} test's colours, blue fading in and gold in the window, centred on the beat as a block cue's is), and
 * you tap the attack key with it. After
 * {@link #LEAD_IN} beats to find it, each tap's offset from the nearest beat is counted until {@link #TAPS} taps or
 * {@link #MAX_BEATS} beats; {@link Calibration} drops slips, refuses a round too short or too uneven, and otherwise
 * sets {@code sound_lead_ms} or {@code cue_lead_ms} to the taps' mean, saved in the client settings. Only what you
 * hear or see moves; the judging stays on the beat. The round's own beat runs on the frame clock, with no server and
 * no lead, so it measures you and your devices from scratch. Taps are taken from the attack key's input event and the
 * attack itself is cancelled while a round runs. Client thread. Internal.
 */
final class CalibrationRound {

    enum Mode { SOUND, SIGHT }

    /**
     * The beat of a round: every 12 ticks (600 ms), a window of 2 either side. Slower than Tempo's 8 on purpose: a tap is
     * counted against the nearest beat, so a round can only measure offsets within half a period, and 300 ms covers the
     * settings' whole range of 250 (a remote desktop's or Bluetooth's delay included).
     */
    static final Beat BEAT = new Beat(12, 2);
    static final int LEAD_IN = 3;
    static final int TAPS = 24;
    static final int MAX_BEATS = 48;
    private static final int SIZE = 16;

    private final Mode mode;
    private final BeatClock clock;
    private final BeatCue square;
    private final Calibration taps = new Calibration();
    private boolean done;

    CalibrationRound(final Mode mode, final long nanos) {
        this.mode = mode;
        this.clock = new BeatClock(BEAT, 1, -1, nanos);
        this.square = new BeatCue(pt -> clock.phaseAt(System.nanoTime()), BEAT, new BeatCueColours(CueCommand.BLUE, CueCommand.GOLD, CueCommand.RED, 4));
    }

    Mode mode() {
        return mode;
    }

    boolean done() {
        return done;
    }

    /** Each frame: the clock, and in a sound round each beat's sound on the first frame after it. */
    void frame(final long now) {
        final Minecraft mc = Minecraft.getInstance();
        clock.advance(now, mc.isPaused());
        for (final long b : clock.passed(now)) {
            if (mode == Mode.SOUND) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F, 0.8F));
            if (b > MAX_BEATS) finish();
        }
    }

    /** The attack key went down at this moment: a tap, counted once the lead-in is over. */
    void tap(final long nanos) {
        if (done) return;
        final double ticks = clock.ticksAt(nanos);
        final long n = Math.round(ticks / BEAT.periodTicks());
        if (n <= LEAD_IN) return;
        taps.add((ticks - n * BEAT.periodTicks()) * 50);
        if (taps.count() >= TAPS) finish();
    }

    /** The square (a sight round) and a line saying what to do. */
    void render(final GuiGraphics g) {
        final Minecraft mc = Minecraft.getInstance();
        final int cx = g.guiWidth() / 2;
        final int cy = g.guiHeight() / 2;
        if (mode == Mode.SIGHT) {
            final int argb = square.argb(0);
            g.fill(cx - SIZE / 2, cy - 40 - SIZE / 2, cx + SIZE / 2, cy - 40 + SIZE / 2, argb);
        }
        final String what = mode == Mode.SOUND ? "Tap the attack key with each sound" : "Tap the attack key with each yellow flash";
        final String text = what + " (" + Math.min(taps.count(), TAPS) + "/" + TAPS + ")";
        g.drawCenteredString(mc.font, text, cx, cy - 64, 0xFFFFFFFF);
    }

    private void finish() {
        if (done) return;
        done = true;
        final Calibration.Result r = taps.result();
        final String which = mode == Mode.SOUND ? "sound_lead_ms" : "cue_lead_ms";
        if (!r.accepted()) {
            say(Component.literal("[calibrate] round refused: " + r.why() + ". Try again; " + which + " stays " + current()).withStyle(ChatFormatting.RED));
            return;
        }
        if (mode == Mode.SOUND) ClientConfig.setSoundLeadMs(r.leadMs());
        else ClientConfig.setCueLeadMs(r.leadMs());
        say(Component.literal(String.format(Locale.ROOT, "[calibrate] %s set to %d (your taps %+.0f ms from the beat, spread %.0f ms; %d kept, %d slips dropped)%s",
                which, r.leadMs(), r.meanMs(), r.spreadMs(), r.kept(), r.dropped(),
                ClientConfig.judgeCentreNanos() == 0 ? "" : "; note judge_centre_ms is " + ClientConfig.judgeCentreNanos() / 1_000_000
                        + ", which also moves the judged beat: set it to 0 unless you mean both")).withStyle(ChatFormatting.GREEN));
    }

    private int current() {
        return (int) ((mode == Mode.SOUND ? ClientConfig.soundLeadNanos() : ClientConfig.cueLeadNanos()) / 1_000_000);
    }

    /** Ends the round without a result. */
    void stop() {
        done = true;
    }

    static void say(final Component line) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.gui.getChat().addMessage(line);
    }

    /** Whether an input event is the attack key going down, in the world (no screen open). */
    static boolean attackPress(final int action, final boolean matches) {
        return action == InputConstants.PRESS && Minecraft.getInstance().screen == null && matches;
    }

    static boolean attackPress(final InputEvent.MouseButton.Pre e) {
        return attackPress(e.getAction(), Minecraft.getInstance().options.keyAttack.matchesMouse(e.getButton()));
    }

    static boolean attackPress(final InputEvent.Key e) {
        return attackPress(e.getAction(), Minecraft.getInstance().options.keyAttack.matches(e.getKey(), e.getScanCode()));
    }
}
