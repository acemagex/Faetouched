package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.api.client.ClientTimedInput;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import java.util.Optional;

/**
 * Two HUD pieces registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}), for the author's check of the HUD row
 * (suite/heddle/docs/testing.md, section 4): {@code heddle:test_bar}, a bar that empties smoothly every 5 seconds of
 * game time, shown only after {@code /heddle test draw hud on} (0.17.1, B-200); and {@code heddle:test_beat_square}, a square keeping time with the running timed input (green in
 * its window), shown only while one runs. Internal.
 */
final class TestHudPieces {

    private static final BeatCueColours COLOURS = new BeatCueColours(0xC0FFFFFF, 0xFF40FF40, 0xFFFF4040, 6);

    private TestHudPieces() {
    }

    /** 0.17.1: whether the bar is shown; off at every launch. Client thread. */
    static boolean barShown;

    static final class Bar implements HudPiece {
        @Override
        public boolean visible(final HudQuery query) {
            return barShown;
        }

        @Override
        public int width(final HudQuery query) {
            return 40;
        }

        @Override
        public int height(final HudQuery query) {
            return 5;
        }

        @Override
        public void render(final HudFrame f) {
            final double t = (f.player().level().getGameTime() % 100) + f.delta().getGameTimeDeltaPartialTick(false);
            final int fill = (int) Math.round(40 * (1 - t / 100.0));
            f.graphics().fill(f.x(), f.y(), f.x() + 40, f.y() + 5, 0x80000000);
            f.graphics().fill(f.x(), f.y(), f.x() + fill, f.y() + 5, 0xFF40C0FF);
        }
    }

    static final class BeatSquare implements HudPiece {
        private ClientTimedInput last;
        private BeatCue cue;

        @Override
        public boolean visible(final HudQuery query) {
            return HeddleClientApi.timedInput().isPresent();
        }

        @Override
        public int width(final HudQuery query) {
            return 9;
        }

        @Override
        public int height(final HudQuery query) {
            return 9;
        }

        @Override
        public void render(final HudFrame f) {
            final Optional<ClientTimedInput> in = HeddleClientApi.timedInput();
            if (in.isEmpty()) return;
            if (in.get() != last) {
                last = in.get();
                cue = new BeatCue(last, COLOURS);
            }
            final int argb = cue.argb(f.delta().getGameTimeDeltaPartialTick(false));
            f.graphics().fill(f.x(), f.y(), f.x() + 9, f.y() + 9, 0x80000000);
            f.graphics().fill(f.x() + 1, f.y() + 1, f.x() + 8, f.y() + 8, argb | 0x60000000);
        }
    }
}
