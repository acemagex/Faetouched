package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * {@code /heddle calibrate} (B-138), a client command for ordinary play: {@code sound} and {@code sight} run a
 * calibration round ({@link CalibrationRound}), {@code stop} ends one, {@code reset} puts both leads back to 0, and
 * with no word it shows the current leads. A round does not start while a timed input runs (a strike would take the
 * taps). Holds the running round and hands it the frames, the GUI and the attack key. Client thread. Internal.
 */
final class CalibrateCommand {

    private final TimedClient timed;
    private CalibrationRound round;
    private final LastTap lastTap = new LastTap();

    CalibrateCommand(final TimedClient timed) {
        this.timed = timed;
    }

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, "heddlecalibrate", Commands.literal("calibrate").executes(this::show)
                .then(Commands.literal("sound").executes(c -> start(c, CalibrationRound.Mode.SOUND)))
                .then(Commands.literal("sight").executes(c -> start(c, CalibrationRound.Mode.SIGHT)))
                .then(Commands.literal("stop").executes(this::stop))
                .then(Commands.literal("reset").executes(this::reset)));
    }

    private int show(final CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSystemMessage(Component.literal("[calibrate] sound_lead_ms " + ClientConfig.soundLeadNanos() / 1_000_000
                + ", cue_lead_ms " + ClientConfig.cueLeadNanos() / 1_000_000 + ", judge_centre_ms " + ClientConfig.judgeCentreNanos() / 1_000_000
                + " (/heddle calibrate sound, sight, reset; the calibration sets the first two)"));
        return 1;
    }

    private int start(final CommandContext<CommandSourceStack> ctx, final CalibrationRound.Mode mode) {
        if (timed.running().isPresent()) {
            ctx.getSource().sendFailure(Component.literal("[calibrate] a beat is running (Tempo striking): turn it off first"));
            return 0;
        }
        lastTap.clear();
        round = new CalibrationRound(mode, System.nanoTime());
        ctx.getSource().sendSystemMessage(Component.literal("[calibrate] " + (mode == CalibrationRound.Mode.SOUND
                ? "listen: the first 3 beats are to find the beat, then tap the attack key with each sound, " + CalibrationRound.TAPS + " taps"
                : "watch the square: the first 3 beats are to find the beat, then tap the attack key with each yellow flash, " + CalibrationRound.TAPS + " taps")));
        return 1;
    }

    private int stop(final CommandContext<CommandSourceStack> ctx) {
        if (round != null) round.stop();
        round = null;
        ctx.getSource().sendSystemMessage(Component.literal("[calibrate] stopped; the leads are as they were"));
        return 1;
    }

    private int reset(final CommandContext<CommandSourceStack> ctx) {
        ClientConfig.setSoundLeadMs(0);
        ClientConfig.setCueLeadMs(0);
        ctx.getSource().sendSystemMessage(Component.literal("[calibrate] sound_lead_ms and cue_lead_ms back to 0"));
        return 1;
    }

    void frame() {
        if (round == null) return;
        if (Minecraft.getInstance().player == null) {
            round = null;
            return;
        }
        // a timed input started or resumed mid-round would take the same taps as strikes: the round ends, unchanged
        if (timed.running().isPresent()) {
            round.stop();
            round = null;
            CalibrationRound.say(Component.literal("[calibrate] stopped: a beat started (Tempo striking); the leads are as they were"));
            return;
        }
        final long now = System.nanoTime();
        round.frame(now);
        if (round.done()) {
            // a round ended by its last beat, not a tap: a player still tapping along gets the same moment's grace
            round = null;
            lastTap.mark(now);
        }
    }

    void gui(final RenderGuiEvent.Post e) {
        if (round != null) round.render(e.getGuiGraphics());
    }

    void mouse(final InputEvent.MouseButton.Pre e) {
        if (round != null && CalibrationRound.attackPress(e)) tap(System.nanoTime());
    }

    void key(final InputEvent.Key e) {
        if (round != null && CalibrationRound.attackPress(e)) tap(System.nanoTime());
    }

    /** A tap; the round's last tap is marked, so its own attack trigger, posted later in the tick, is swallowed too (0.11.0). */
    private void tap(final long now) {
        round.tap(now);
        if (round.done()) {
            round = null;
            lastTap.mark(now);
        }
    }

    /** While a round runs, and just after its last tap, the attack key only taps: no mining, no hitting, no swing. */
    void attack(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        if (round != null || lastTap.swallow(System.nanoTime())) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }
}
