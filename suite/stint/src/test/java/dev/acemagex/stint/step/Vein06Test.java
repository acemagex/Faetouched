package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Stint 0.6.0's looks and the answer's note (B-172; docs/data-formats-veins-core.md): the spectrum, the fade, the rising note,
 * the whole flash, the dots, which answers are highlighted, and the settings that carry them.
 */
class Vein06Test {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld"));

    private static RecallStep.Settings recall(final String json) {
        return new RecallStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "memory")).getOrThrow();
    }

    private static boolean refused(final String json) {
        return new RecallStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "memory")).error().isPresent();
    }

    @Test
    void theSpectrumRunsRedToVioletEvenlyOnAWhiteBase() {
        final int white = 0x80FFFFFF;
        assertEquals(0x80FF0000, Recall.spectrum(white, 0, 1), "one flash is red, its alpha kept");
        assertEquals(0x80FF0000, Recall.spectrum(white, 0, 7), "the first is red");
        assertEquals(0x8000FF40, Recall.spectrum(white, 3, 7), "the middle of seven: 135 degrees, green leaning cyan");
        assertEquals(0x808000FF, Recall.spectrum(white, 6, 7), "the last is violet (270 degrees), not red again");
        assertEquals(0x808000FF, Recall.spectrum(white, 1, 2), "two flashes: red then violet");
        // control: a base colour's own hue is replaced, its alpha kept
        assertEquals(0xFFFF0000, Recall.spectrum(0xFF123456, 0, 3));
    }

    @Test
    void aFlashFadesInOnItsCurve() {
        // a flash of 10 ticks fading over 60% of them (6 ticks), exponent 3
        assertEquals(0F, Recall.fade(0, 10, 0.6, 3), 1e-6, "dark as it lights");
        assertEquals(0.125F, Recall.fade(3, 10, 0.6, 3), 1e-6, "half way: (1/2)^3, not 1/2");
        assertEquals(1F, Recall.fade(6, 10, 0.6, 3), 1e-6, "full at the share");
        assertEquals(1F, Recall.fade(9, 10, 0.6, 3), 1e-6, "and after it");
        assertEquals(1F, Recall.fade(0, 10, 0, 3), 1e-6, "no fade: lit at once");
        assertEquals(1F, Recall.fade(-1, 10, 0.6, 3), 1e-6, "nothing lit");
        assertEquals(0.5F, Recall.fade(3, 10, 0.6, 1), 1e-6, "control: exponent 1 is a straight line");
    }

    @Test
    void howLongTheLitFlashHasBeenLit() {
        // three flashes of 10 ticks with 6 between, from tick 100
        assertEquals(0, Recall.litFor(100, 100, 3, 10, 6, -1), 1e-9);
        assertEquals(4.5, Recall.litFor(104.5, 100, 3, 10, 6, -1), 1e-9);
        assertEquals(-1, Recall.litFor(112, 100, 3, 10, 6, -1), 1e-9, "between flashes");
        assertEquals(2, Recall.litFor(118, 100, 3, 10, 6, -1), 1e-9, "the second flash, lit at 116");
        final long period = Recall.period(3, 10, 6, 40);
        assertEquals(3, Recall.litFor(100 + period + 3, 100, 3, 10, 6, 40), 1e-9, "a looping showing's next pass");
    }

    @Test
    void eachRightAnswerPlaysAStepHigher() {
        final float base = 0.7071F;
        assertEquals(base, Recall.answerPitch(base, 0, 2), 1e-4, "the first");
        assertEquals(base * Math.pow(2, 2 / 12.0), Recall.answerPitch(base, 1, 2), 1e-4, "two semitones up");
        assertEquals(1.0, Recall.answerPitch(base, 3, 2), 1e-3, "six semitones up from 0.7071 is 1");
        assertEquals(1.4142, Recall.answerPitch(base, 6, 2), 1e-3, "the seventh: an octave up");
        assertEquals(Recall.MAX_PITCH, Recall.answerPitch(1.5F, 1, 12), 1e-6, "kept within the game's pitches");
        assertEquals(base, Recall.answerPitch(base, 5, 0), 1e-6, "a step of 0 stays put");
    }

    @Test
    void aPointFlashIsAFreePointJustOffItsFaceOnEverySide() {
        final BlockPos pos = new BlockPos(10, 64, -7);
        for (final Direction d : Direction.values()) {
            for (final float[] uv : new float[][] {{0.5F, 0.5F}, {0F, 0F}, {1F, 1F}}) {
                final Anchor.Face f = new Anchor.Face(pos, d, uv[0], uv[1]);
                final Anchor.Point p = Recall.flashAnchor(OVERWORLD, f);
                assertEquals(pos.relative(d), BlockPos.containing(p.pos()), "the light is read in the block in front of the " + d + " face");
                assertEquals(Vec3.atLowerCornerOf(d.getNormal()), p.normal().orElseThrow(), "turned as the face");
                assertTrue(p.pos().distanceTo(f.world()) < 0.01, "on the face's point");
                assertEquals(OVERWORLD, p.dimension());
            }
        }
    }

    @Test
    void aDotSitsOnEachNotchAndNeverStartsBelowZero() {
        final List<Drawing.Mark> m = Recall.dotMarks(List.of(0.03F, 2F, 5F), 0.12F, 0x99FFFFFF, 64);
        assertEquals(3, m.size(), "one a notch");
        assertEquals(0F, m.get(0).at(), 1e-6, "a notch near the start begins at 0, not below");
        assertEquals(1.94F, m.get(1).at(), 1e-5, "centred on its notch");
        assertEquals(0.12F, m.get(1).length(), 1e-6);
        assertEquals(0x99FFFFFF, m.get(2).argb());
        assertEquals(2, Recall.dotMarks(List.of(1F, 2F, 3F), 0.1F, 1, 2).size(), "at most max");
    }

    @Test
    void onlyANewRightAnswerIsHighlighted() {
        final List<Boolean> rights = List.of(true, false, true);
        assertEquals(List.of(), Recall.newRights(3, rights), "a first sight knows every answer: nothing old fires");
        assertEquals(List.of(2), Recall.newRights(2, rights), "the new right one");
        assertEquals(List.of(), Recall.newRights(1, List.of(true, false)), "a new wrong answer fires nothing");
        assertEquals(List.of(0, 2), Recall.newRights(0, rights), "control: from none, every right one");
        assertEquals(2, Recall.rightCount(rights));
    }

    @Test
    void theLooksAreReadAndNoneIsTheDefault() {
        assertEquals(RecallStep.Looks.NONE, recall("{ \"length\": 4 }").looks(), "0.5.0's look exactly");
        final RecallStep.Looks l = recall("{ \"length\": 4, \"sound_pitch\": 1.5, \"answer_sound\": { \"id\": \"minecraft:block.note_block.bell\", \"pitch\": 0.75, \"step\": 3 },"
                + " \"fade_in\": { \"share\": 0.4, \"exponent\": 2 }, \"spectrum\": true, \"highlight\": { \"colour\": 305419896, \"ticks\": 20 },"
                + " \"dots\": { \"colour\": -1, \"length\": 0.2 }, \"outline\": { \"colour\": \"flash\" } }").looks();
        assertEquals(1.5F, l.soundPitch(), 1e-6);
        assertEquals(ResourceLocation.parse("minecraft:block.note_block.bell"), l.answerSound().orElseThrow().id());
        assertEquals(0.75F, l.answerSound().orElseThrow().pitch(), 1e-6);
        assertEquals(3, l.answerSound().orElseThrow().step());
        assertEquals(new RecallStep.Fade(0.4F, 2F), l.fade().orElseThrow());
        assertTrue(l.spectrum());
        assertEquals(new RecallStep.Highlight(0x12345678, 20), l.highlight().orElseThrow());
        assertEquals(new RecallStep.Dots(-1, 0.2F), l.dots().orElseThrow());
        assertTrue(l.outlineFlash());
        // the defaults inside each object
        final RecallStep.Looks d = recall("{ \"length\": 4, \"hit_colour\": 1234, \"answer_sound\": { \"id\": \"minecraft:block.note_block.bell\" }, \"fade_in\": {}, \"highlight\": {},"
                + " \"dots\": { \"colour\": 7 } }").looks();
        assertEquals(1F, d.answerSound().orElseThrow().pitch(), 1e-6);
        assertEquals(2, d.answerSound().orElseThrow().step());
        assertEquals(new RecallStep.Fade(0.6F, 3F), d.fade().orElseThrow());
        assertEquals(new RecallStep.Highlight(1234, 16), d.highlight().orElseThrow(), "the hit colour by default");
        assertEquals(0.12F, d.dots().orElseThrow().length(), 1e-6);
        assertFalse(d.outlineFlash());
    }

    @Test
    void badLooksAreRefused() {
        assertTrue(refused("{ \"length\": 4, \"answer_sound\": { \"pitch\": 1 } }"), "an answer sound with no id");
        assertTrue(refused("{ \"length\": 4, \"answer_sound\": { \"id\": \"mypack:" + "a".repeat(RecallStep.MAX_ID - 6) + "\" } }"), "an id past 64 characters");
        assertTrue(refused("{ \"length\": 4, \"answer_sound\": { \"id\": \"minecraft:block.note_block.bell\", \"volume\": 2 } }"), "an unknown key");
        assertTrue(refused("{ \"length\": 4, \"answer_sound\": { \"id\": \"minecraft:block.note_block.bell\", \"step\": 13 } }"), "a step past an octave");
        assertTrue(refused("{ \"length\": 4, \"answer_sound\": \"minecraft:block.note_block.bell\" }"), "not an object");
        assertTrue(refused("{ \"length\": 4, \"sound_pitch\": 2.5 }"), "a pitch past 2");
        assertTrue(refused("{ \"length\": 4, \"fade_in\": { \"exponent\": 9 } }"), "an exponent past 8");
        assertTrue(refused("{ \"length\": 4, \"fade_in\": { \"share\": 0 } }"), "a share of 0");
        assertTrue(refused("{ \"length\": 4, \"highlight\": { \"ticks\": 3 } }"), "a highlight under 4 ticks");
        assertTrue(refused("{ \"length\": 4, \"dots\": { \"length\": 0.1 } }"), "dots with no colour");
        assertTrue(refused("{ \"length\": 4, \"dots\": { \"colour\": 1, \"length\": 0.6 } }"), "dots past half a block");
        assertTrue(refused("{ \"length\": 4, \"spectrum\": \"yes\" }"), "a spectrum that is no boolean");
        assertTrue(refused("{ \"length\": 4, \"outline\": { \"colour\": \"gold\" } }"), "an outline colour that is neither a colour nor flash");
        // controls: each at its bounds loads
        assertFalse(refused("{ \"length\": 4, \"answer_sound\": { \"id\": \"mypack:" + "a".repeat(RecallStep.MAX_ID - 7) + "\", \"pitch\": 0.5, \"step\": 12 },"
                + " \"sound_pitch\": 2, \"fade_in\": { \"share\": 1, \"exponent\": 8 }, \"highlight\": { \"ticks\": 60 }, \"dots\": { \"colour\": 1, \"length\": 0.04 } }"));
        assertFalse(refused("{ \"length\": 4, \"fade_in\": { \"share\": 0.05, \"exponent\": 1 }, \"highlight\": { \"ticks\": 4 }, \"dots\": { \"colour\": 1, \"length\": 0.5 } }"));
    }

    @Test
    void theLooksReachTheShownDataButTheNoteDoesNot() {
        final RecallStep.Settings s = recall("{ \"length\": 4, \"sound_pitch\": 1.25, \"answer_sound\": { \"id\": \"minecraft:block.note_block.bell\" },"
                + " \"fade_in\": { \"share\": 0.4, \"exponent\": 2 }, \"spectrum\": true, \"highlight\": { \"colour\": 305419896, \"ticks\": 20 },"
                + " \"dots\": { \"colour\": 7, \"length\": 0.2 }, \"outline\": { \"colour\": \"flash\" } }");
        final CompoundTag t = new CompoundTag();
        RecallStep.putLooks(t, s.looks());
        assertEquals(1.25F, t.getFloat("pitch"), 1e-6);
        assertEquals(0.4F, t.getFloat("fade"), 1e-6);
        assertEquals(2F, t.getFloat("fade_exp"), 1e-6);
        assertTrue(t.getBoolean("spectrum"));
        assertEquals(0x12345678, t.getInt("hl"));
        assertEquals(20, t.getByte("hl_ticks"));
        assertEquals(7, t.getInt("dots"));
        assertEquals(0.2F, t.getFloat("dots_len"), 1e-6);
        assertTrue(t.getBoolean("outline_flash"));
        assertFalse(t.toString().contains("note_block"), "the answer note is the server's, never shown");
        // control: no looks write nothing
        final CompoundTag none = new CompoundTag();
        RecallStep.putLooks(none, RecallStep.Looks.NONE);
        assertTrue(none.isEmpty());
    }
}
