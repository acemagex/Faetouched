package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 0.13.0: the x-ray guide's target protocol against a recording stand-in (suite/heddle/docs/client-outlines.md; the analyst's
 * check, finding 1; a review of 715ea608, finding 5): the order of the steps, the restore through bindWrite whatever
 * fails, and the alpha floor's byte.
 */
class TargetProtocolTest {

    /** Records each call; may answer no target, or throw at one step. */
    private static final class Recorder implements TargetProtocol.Calls {
        final List<String> calls = new ArrayList<>();
        final Object bound;
        final String failAt;

        Recorder(final Object bound, final String failAt) {
            this.bound = bound;
            this.failAt = failAt;
        }

        private void step(final String name) {
            calls.add(name);
            if (name.equals(failAt)) throw new IllegalStateException("failed at " + name);
        }

        @Override
        public Object boundTarget() {
            calls.add("bound");
            return bound;
        }

        @Override
        public void prepareTarget() {
            step("prepare");
        }

        @Override
        public void clearAndBind() {
            step("clear");
        }

        @Override
        public void drawGuide() {
            step("draw");
        }

        @Override
        public void restore(final Object target) {
            calls.add("restore " + target);
        }

        @Override
        public void composite() {
            step("composite");
        }

        @Override
        public void resetState() {
            calls.add("reset");
        }
    }

    @Test
    void theSevenStepsRunInOrder() {
        final Recorder r = new Recorder("main", "");
        assertTrue(TargetProtocol.run(r));
        assertEquals(List.of("bound", "prepare", "clear", "draw", "restore main", "composite", "reset"), r.calls);
    }

    @Test
    void anUnknownFramebufferDoesNothing() {
        final Recorder r = new Recorder(null, "");
        assertFalse(TargetProtocol.run(r));
        assertEquals(List.of("bound"), r.calls, "nothing bound, nothing to restore, cull is drawn instead");
    }

    @Test
    void whateverFailsTheTargetBoundAtEntryIsBoundAgainAndTheStateReset() {
        for (final String at : List.of("prepare", "clear", "draw")) {
            final Recorder r = new Recorder("main", at);
            assertThrows(IllegalStateException.class, () -> TargetProtocol.run(r));
            assertTrue(r.calls.contains("restore main"), "restored after a failure at " + at);
            assertFalse(r.calls.contains("composite"), "nothing laid over the frame after a failure at " + at);
            assertEquals("reset", r.calls.get(r.calls.size() - 1));
        }
        final Recorder late = new Recorder("translucent", "composite");
        assertThrows(IllegalStateException.class, () -> TargetProtocol.run(late));
        assertEquals(List.of("bound", "prepare", "clear", "draw", "restore translucent", "composite", "reset"), late.calls);
    }

    /** 0.16.1: records the depth capture's calls; may answer no target, or throw at one step. */
    private static final class CaptureRecorder implements TargetProtocol.CaptureCalls {
        final List<String> calls = new ArrayList<>();
        final Object bound;
        final String failAt;

        CaptureRecorder(final Object bound, final String failAt) {
            this.bound = bound;
            this.failAt = failAt;
        }

        private void step(final String name) {
            calls.add(name);
            if (name.equals(failAt)) throw new IllegalStateException(name + " failed");
        }

        @Override
        public Object boundTarget() {
            calls.add("bound");
            return bound;
        }

        @Override
        public void prepareTarget() {
            step("prepare");
        }

        @Override
        public void clearDepth() {
            step("clear depth");
        }

        @Override
        public void copyDepth() {
            step("copy");
        }

        @Override
        public void restore(final Object target) {
            calls.add("restore " + target);
        }
    }

    @Test
    void theDepthCaptureRunsInOrderAndRestoresWhateverFails() {
        // 0.16.1 (B-192): before the bodies, the world's depth copied; the bound target back through bindWrite every time
        final CaptureRecorder ok = new CaptureRecorder("main", null);
        assertTrue(TargetProtocol.capture(ok), "a copy made: fresh for this frame");
        assertEquals(List.of("bound", "prepare", "clear depth", "copy", "restore main"), ok.calls);
        for (final String step : List.of("prepare", "clear depth", "copy")) {
            final CaptureRecorder r = new CaptureRecorder("main", step);
            assertThrows(IllegalStateException.class, () -> TargetProtocol.capture(r));
            assertEquals("restore main", r.calls.get(r.calls.size() - 1), "restored after " + step + " failed");
        }
        final CaptureRecorder unknown = new CaptureRecorder(null, null);
        assertFalse(TargetProtocol.capture(unknown), "an unknown framebuffer: no copy");
        assertEquals(List.of("bound"), unknown.calls, "and nothing else done");
    }

    @Test
    void theGuideIsDepthTestedOnlyAgainstThisFramesCopy() {
        assertTrue(TargetProtocol.depthTested(true, false), "a copy this frame, the picture unchanged: walls hide the guide");
        assertFalse(TargetProtocol.depthTested(false, false), "no copy this frame: no depth test, as before 0.16.1");
        assertFalse(TargetProtocol.depthTested(true, true), "the picture made or resized since: the copy is gone");
    }

    @Test
    void nearEdgesOnlyMakeTheFillHideItsOwnFarEdges() {
        // 0.16.2 (B-195): every edge (the default) is 0.16.1's plan: depth tested against a fresh copy only, the fill writes nothing
        assertEquals(new TargetProtocol.DepthPlan(false, true, false, false, true), TargetProtocol.depthPlan(true, false, true));
        assertEquals(new TargetProtocol.DepthPlan(false, false, false, false, false), TargetProtocol.depthPlan(false, false, true));
        // near only: the fill writes its depth, pushed back, so the lines on its near faces pass and the far ones fail
        assertEquals(new TargetProtocol.DepthPlan(false, true, true, true, true), TargetProtocol.depthPlan(true, true, true),
                "with a copy: walls still hide it, its own wood does not");
        assertEquals(new TargetProtocol.DepthPlan(true, true, true, true, true), TargetProtocol.depthPlan(false, true, true),
                "with no copy: the depth cleared to far first, so only the guide hides its own far edges");
        // near only with no wireframe to draw (wireframe off): nothing changes from 0.16.1
        assertEquals(TargetProtocol.depthPlan(true, false, false), TargetProtocol.depthPlan(true, true, false));
        assertEquals(TargetProtocol.depthPlan(false, false, false), TargetProtocol.depthPlan(false, true, false));
    }

    @Test
    void theFillAndTheWireframeCarryTheirOwnAlpha() {
        // 0.16.1: the picture's own alpha is laid over at full: the fill at xray_alpha, the lines at 0.8
        assertEquals(64, TargetProtocol.alphaByte(0.25F), "the new default, a quarter");
        assertEquals(204, GuideDraw.WIRE_ALPHA);
        assertTrue(GuideDraw.VIEW_PULL < 1F && GuideDraw.VIEW_PULL > 0.999F, "a hair toward the camera, as the game's lines");
    }

    @Test
    void theAlphaFloorPassesTheShadersTenthTest() {
        // the shaders discard alpha below 0.1: 0.1 as a byte must be at least 26 (25.5 truncated is 25, which they discard)
        assertTrue(TargetProtocol.alphaByte(0.1F) >= 26);
        assertTrue(TargetProtocol.alphaByte(0.1F) / 255F >= 0.1F);
        assertEquals(128, TargetProtocol.alphaByte(0.5F));
        assertEquals(255, TargetProtocol.alphaByte(1F));
    }
}
