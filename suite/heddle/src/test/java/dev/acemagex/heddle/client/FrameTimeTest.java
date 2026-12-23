package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PropMove;
import dev.acemagex.heddle.api.PropPose;
import org.junit.jupiter.api.Test;

/** The game time a frame is drawn at, in a world old enough that a float no longer holds a fraction of a tick. */
class FrameTimeTest {

    /** About 11 and a half days of play: a float moves in steps of 2 here. */
    private static final long OLD_WORLD = 20_000_001L;

    @Test
    void aFrameKeepsItsPartialTickInAnOldWorld() {
        assertEquals(OLD_WORLD + 0.5, ClientFrames.time(OLD_WORLD, 0.5F));
        assertEquals(OLD_WORLD + 0.75, ClientFrames.time(OLD_WORLD, 0.75F));
        assertEquals(OLD_WORLD, ClientFrames.time(OLD_WORLD, 0));
    }

    @Test
    void aPropMovesAsSmoothlyInAnOldWorldAsInANewOne() {
        final PropMove young = new PropMove(PropPose.DEFAULT, 0, 4, Ease.LINEAR);
        final PropMove old = new PropMove(PropPose.DEFAULT, OLD_WORLD, 4, Ease.LINEAR);
        for (int tick = 0; tick < 4; tick++) {
            for (float partial = 0; partial < 1; partial += 0.25F) {
                assertEquals(young.share(ClientFrames.time(tick, partial)), old.share(ClientFrames.time(OLD_WORLD + tick, partial)),
                        "tick " + tick + " and " + partial);
            }
        }
    }
}
