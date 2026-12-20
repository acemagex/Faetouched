package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The beat (window edges, offsets, validation), the beat cue's colours, the test command's colour parsing, and the
 *  cue's quads lifted off their faces (api-sketch-0.7.md, sections 7 and 8). No game needed. */
class BeatCueTest {

    private static final Beat BEAT = new Beat(8, 2);
    private static final BeatCueColours COLOURS = new BeatCueColours(0xC82255FF, 0xE0FFC400, 0xE0FF2020, 4);

    @Test
    void beatWindowEdgesAreInclusive() {
        assertTrue(BEAT.inWindow(3.0));
        assertTrue(BEAT.inWindow(3.25));          // 2 ticks after: the edge
        assertTrue(BEAT.inWindow(2.75));          // 2 ticks before
        assertFalse(BEAT.inWindow(3.26));
        assertFalse(BEAT.inWindow(3.5));
        assertEquals(4, BEAT.nearest(3.6));
        assertEquals(-1.0, BEAT.offsetTicks(2.875), 1e-9);
    }

    @Test
    void beatIsValidated() {
        assertThrows(IllegalArgumentException.class, () -> new Beat(1.5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Beat(8, -1));
        assertThrows(IllegalArgumentException.class, () -> new Beat(8, 4));       // windows would touch
        assertThrows(IllegalArgumentException.class, () -> new Beat(Double.NaN, 1));
        new Beat(2, 0.9);
    }

    @Test
    void cueIsTheWindowColourInsideTheWindow() {
        final BeatCue cue = new BeatCue(p -> 0, BEAT, COLOURS);
        assertEquals(COLOURS.window(), cue.colourAt(5.0));
        assertEquals(COLOURS.window(), cue.colourAt(5.25));
        assertEquals(COLOURS.window(), cue.colourAt(4.75));
    }

    @Test
    void cueFadesInBetweenWindows() {
        final BeatCue cue = new BeatCue(p -> 0, BEAT, COLOURS);
        final int full = COLOURS.fadeTo() >>> 24;
        // just past a window: transparent; half way: half; just before the next window: the full alpha
        assertEquals(0, cue.colourAt(5.25 + 1e-9) >>> 24);
        assertEquals(Math.round(full * 0.5), cue.colourAt(5.5) >>> 24);
        assertEquals(full, cue.colourAt(5.75 - 1e-9) >>> 24);
        assertEquals(COLOURS.fadeTo() & 0xFFFFFF, cue.colourAt(5.5) & 0xFFFFFF);
    }

    @Test
    void aMissShowsTheMissColourForItsTicks() {
        final double[] now = {5.5};
        final BeatCue cue = new BeatCue(p -> now[0], BEAT, COLOURS);
        cue.miss();                                     // nothing drawn yet: no moment to start from, so nothing
        cue.argb(0);
        assertEquals(COLOURS.fadeTo() & 0xFFFFFF, cue.argb(0) & 0xFFFFFF);
        cue.miss();                                     // from 5.5 for 4 ticks: until 6.0
        assertEquals(COLOURS.miss(), cue.argb(0));
        now[0] = 5.99;
        assertEquals(COLOURS.miss(), cue.argb(0));
        now[0] = 6.01;
        assertEquals(COLOURS.window(), cue.argb(0));
    }

    @Test
    void argbIsParsedStrictly() {
        assertEquals(0xCC2255FF, CueCommand.parseArgb("CC2255FF"));
        assertEquals(0xCC2255FF, CueCommand.parseArgb("#cc2255ff"));
        assertEquals(0x80FFFFFF, CueCommand.parseArgb("0x80FFFFFF"));
        assertNull(CueCommand.parseArgb("2255FF"));
        assertNull(CueCommand.parseArgb("GG2255FF"));
        assertNull(CueCommand.parseArgb("+FFFFFFF"));
        assertNull(CueCommand.parseArgb("-FFFFFFF"));
    }

    @Test
    void everyFaceIsLiftedOutward() {
        for (final Direction face : Direction.values()) {
            final float[][] c = CueGeometry.corners(face);
            assertEquals(4, c.length);
            final int axis = face.getAxis().ordinal();       // X, Y, Z
            final float expected = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + CueGeometry.LIFT : -CueGeometry.LIFT;
            for (final float[] v : c) assertEquals(expected, v[axis], 1e-6, face + " corner off its plane");
        }
    }

    /** The constructor over a running timed input reads its beat and its clock (section 7): the cue and the judging agree. */
    @Test
    void aCueOverATimedInputKeepsItsTime() {
        final double[] phase = {3.0};
        final dev.acemagex.heddle.api.client.ClientTimedInput input = new dev.acemagex.heddle.api.client.ClientTimedInput() {
            @Override
            public net.minecraft.resources.ResourceLocation kind() {
                return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heddle", "test_beat");
            }

            @Override
            public String ownerKey() {
                return "k";
            }

            @Override
            public Beat beat() {
                return BEAT;
            }

            @Override
            public net.minecraft.nbt.CompoundTag data() {
                return new net.minecraft.nbt.CompoundTag();
            }

            @Override
            public boolean paused() {
                return false;
            }

            @Override
            public double phase(final float partialTick) {
                return phase[0];
            }
        };
        final BeatCue cue = new BeatCue(input, COLOURS);
        assertEquals(COLOURS.window(), cue.argb(0.5F), "on the beat: the window colour");
        phase[0] = 3.5;
        assertEquals(cue.colourAt(3.5), cue.argb(0.5F), "between beats: the fade, read from the input's phase");
        cue.miss();
        assertEquals(COLOURS.miss(), cue.argb(0.5F));
    }
}
