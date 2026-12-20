package dev.acemagex.heddle.timed;

import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.TimedEnd;
import dev.acemagex.heddle.api.TimedHit;
import dev.acemagex.heddle.api.TimedInputHandler;
import dev.acemagex.heddle.api.TimedResults;
import dev.acemagex.heddle.api.TimedTarget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.level.block.Blocks;

/**
 * The timed input handler {@code heddle:test_beat}, registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}) for the test
 * world's headless rows (suite/heddle/docs/testing.md, H16): applies to stone only, writes each call into {@link #LOG}
 * as one line (hit 3, result 3 HIT, end COUNTED_OUT), which the rows read. Internal.
 */
public final class TestTimedHandler implements TimedInputHandler {

    /** Every call, oldest first; a row clears it before it starts. */
    public static final List<String> LOG = Collections.synchronizedList(new ArrayList<>());

    /** Whether engaged answers true (a row turns it off to see a hit refused). */
    public static volatile boolean engaged = true;

    /** Engaged while a pickaxe is in the main hand (and a row has not turned it off). */
    @Override
    public boolean engaged(final dev.acemagex.heddle.api.TimedState state) {
        return engaged && state.player().getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES);
    }

    @Override
    public boolean applies(final TimedTarget target) {
        return target.state().is(Blocks.STONE);
    }

    @Override
    public void hit(final TimedHit hit) {
        add("hit " + hit.beat());
    }

    @Override
    public void results(final TimedResults results) {
        for (final BeatResult r : results.results()) add("result " + r.beat() + " " + r.kind());
    }

    @Override
    public void ended(final TimedEnd end) {
        add("end " + end.why());
    }

    /** Into the list (at most 500 lines kept) and the server's log, which the author's check reads. */
    private static void add(final String line) {
        synchronized (LOG) {
            if (LOG.size() >= 500) LOG.remove(0);
            LOG.add(line);
        }
        OUT.info("Heddle test_beat: {}", line);
    }

    private static final org.slf4j.Logger OUT = com.mojang.logging.LogUtils.getLogger();

    /**
     * The real time a client's beat clock reads ({@code System.nanoTime}), for the test world's rows that play the
     * client's part on real time (H21): KubeJS's class filter refuses {@code java.lang.System} (its classfilter.txt denies
     * {@code java.lang} but for a few classes) and {@code net.minecraft.Util} (B-136).
     */
    public static long nanos() {
        return System.nanoTime();
    }

    /** The log as one line, for a row's message. */
    public static String text() {
        synchronized (LOG) {
            return String.join(", ", LOG);
        }
    }
}
