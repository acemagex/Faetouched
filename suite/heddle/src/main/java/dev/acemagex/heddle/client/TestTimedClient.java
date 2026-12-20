package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.BlockCues;
import dev.acemagex.heddle.api.client.ClientBeat;
import dev.acemagex.heddle.api.client.ClientJudged;
import dev.acemagex.heddle.api.client.ClientTimedState;
import dev.acemagex.heddle.api.client.ClientTimedTarget;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import dev.acemagex.heddle.api.client.TimedInputClientHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.Logger;

/**
 * The client half of the test timed input {@code heddle:test_beat}, registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on})
 * for the author's check (suite/heddle/docs/testing.md, section 4): applies to stone; a quiet tick on each beat; a beat
 * cue on the stone looked at, red after a mistimed press; each judged press written to the client's log. Internal.
 */
final class TestTimedClient implements TimedInputClientHandler {

    private static final Logger LOG = LogUtils.getLogger();
    private static final BeatCueColours COLOURS = new BeatCueColours(0x90FFFFFF, 0xC040FF40, 0xC0FF4040, 6);

    private final BlockCues cues;
    private CueHandle shown;
    private BeatCue colour;

    TestTimedClient(final BlockCues cues) {
        this.cues = cues;
    }

    /** Engaged while a pickaxe is in the main hand, as on the server. */
    @Override
    public boolean engaged(final ClientTimedState state) {
        return state.player().getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES);
    }

    @Override
    public boolean applies(final ClientTimedTarget target) {
        return target.state().is(Blocks.STONE);
    }

    @Override
    public void started(final ClientTimedState state) {
        colour = new BeatCue(state.input(), COLOURS);
        LOG.info("Heddle test_beat (client): started, period {} ticks, window {}", state.input().beat().periodTicks(), state.input().beat().windowTicks());
    }

    @Override
    public void resumed(final ClientTimedState state) {
        started(state);
    }

    @Override
    public void beat(final ClientBeat beat) {
        beat.player().playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.3F, 1.0F);
    }

    @Override
    public void tick(final ClientTimedState state) {
        final HitResult hit = Minecraft.getInstance().hitResult;
        if (colour != null && engaged(state) && hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK && state.player().level().getBlockState(b.getBlockPos()).is(Blocks.STONE)) {
            if (shown == null || !shown.shown()) shown = cues.show(new BlockCue(b.getBlockPos(), new CueFaces.LookedAt(), colour));
            else shown.move(b.getBlockPos(), new CueFaces.LookedAt());
        } else {
            hide();
        }
    }

    @Override
    public void judged(final ClientJudged judged) {
        final BeatResult r = judged.result();
        if (r.kind() == BeatResult.Kind.MISTIMED && colour != null) colour.miss();
        LOG.info("Heddle test_beat (client): beat {} {} by {} ticks", r.beat(), r.kind(), String.format("%.2f", r.offsetTicks().orElse(Double.NaN)));
    }

    @Override
    public void stopped(final ClientTimedState state) {
        hide();
        LOG.info("Heddle test_beat (client): stopped");
    }

    @Override
    public void paused(final ClientTimedState state) {
        hide();
    }

    private void hide() {
        if (shown != null) shown.remove();
        shown = null;
    }
}
