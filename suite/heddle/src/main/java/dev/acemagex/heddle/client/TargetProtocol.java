package dev.acemagex.heddle.client;

/**
 * The order of the x-ray guide's target protocol (0.13.0, suite/heddle/docs/client-outlines.md; the analyst's check, finding
 * 1), with no game class, so a plain test records its calls and their order, failures included (a review of 715ea608,
 * finding 5). {@link GuideDraw} gives the game's calls. Client thread only. Internal.
 */
final class TargetProtocol {

    /** The protocol's steps. */
    interface Calls {
        /** Step 1: the render target bound now, to restore at the end, or null when it is neither the main nor the translucent one. */
        Object boundTarget();

        /** Step 2: the picture made or resized to the main target's size (may leave framebuffer 0 bound). */
        void prepareTarget();

        /** Step 3: the picture bound and its colour alone cleared to nothing (0.16.1: its depth holds the captured copy). */
        void clearAndBind();

        /** Step 4: the guide drawn into it, one layer at its alpha with its wireframe, depth tested against a fresh copy (0.16.1). */
        void drawGuide();

        /** Step 5: the target named in step 1 bound again, through bindWrite. */
        void restore(Object target);

        /** Step 6: the picture laid over the frame once. */
        void composite();

        /** Step 7: the game's ordinary state again. */
        void resetState();
    }

    /**
     * The depth capture's steps (0.16.1, B-192; the analyst's check of the B-192 sketch, the recommended design): at
     * {@code AFTER_BLOCK_ENTITIES}, before any body is drawn, the world's depth copied into the picture, so at the
     * guide's turn walls hide the guide and its own body does not.
     */
    interface CaptureCalls {
        /** Step 1: the render target bound now, to restore at the end, or null when it is neither the main nor the translucent one. */
        Object boundTarget();

        /** Step 2: the picture made or resized, with depth, its stencil mirroring the main target's (may leave framebuffer 0 bound). */
        void prepareTarget();

        /** Step 3: depth writes on, the picture cleared (colour and depth to far), so a blit that fails leaves "far", never a stale frame. */
        void clearDepth();

        /** Step 4: the main target's depth copied into the picture (leaves framebuffer 0 bound). */
        void copyDepth();

        /** Step 5: the target named in step 1 bound again, through bindWrite. */
        void restore(Object target);
    }

    /**
     * Runs the capture in order. False, with nothing done, when step 1 names no target; then the copy is not fresh and
     * the guide is drawn with no depth test (today's look). Steps 2 to 4 sit inside the try whose finally is step 5:
     * nothing is drawn while framebuffer 0 is bound. True when the copy is made: it is fresh for this frame's draw.
     */
    static boolean capture(final CaptureCalls c) {
        final Object restore = c.boundTarget();
        if (restore == null) return false;
        try {
            c.prepareTarget();
            c.clearDepth();
            c.copyDepth();
        } finally {
            c.restore(restore);
        }
        return true;
    }

    /**
     * Whether the guide is depth tested against the copy: only when a copy was made this frame and the picture was not
     * made or resized since (a resize drops it). Otherwise it is drawn with no depth test, as before 0.16.1.
     */
    static boolean depthTested(final boolean freshCopy, final boolean resizedSince) {
        return freshCopy && !resizedSince;
    }

    /**
     * How the fill and the wireframe use depth (0.16.2, B-195): {@code clearDepthFirst}, the picture's depth cleared to
     * far before the fill (near edges asked for with no copy this frame, so the guide hides its own far edges and nothing
     * else); {@code testFill} and {@code testLines}, depth tested with LEQUAL; {@code writeFill}, the fill writes its
     * depth, pushed back a hair by a polygon offset ({@code offsetFill}), so the lines on its near faces pass and its far
     * edges, behind its own near side, fail.
     */
    record DepthPlan(boolean clearDepthFirst, boolean testFill, boolean writeFill, boolean offsetFill, boolean testLines) { }

    /**
     * The depth plan: with every edge drawn (the default) the fill and lines are depth tested only against a fresh copy
     * of the world's depth, as in 0.16.1; with near edges only (and some wireframe to draw) the fill also writes its depth,
     * and is depth tested even without a copy, over a depth cleared to far.
     */
    static DepthPlan depthPlan(final boolean depthTested, final boolean nearOnly, final boolean anyWire) {
        final boolean hidden = nearOnly && anyWire;
        return new DepthPlan(hidden && !depthTested, depthTested || hidden, hidden, hidden, depthTested || hidden);
    }

    private TargetProtocol() {
    }

    /**
     * Runs the steps in order. False, with nothing done, when step 1 names no target (the caller draws {@code cull}).
     * Steps 2 to 4 sit inside the try whose finally is step 5, since making, resizing and clearing a target all leave
     * framebuffer 0 bound; step 7 runs whatever happens. An exception goes on to the caller after the restore.
     */
    static boolean run(final Calls c) {
        final Object restore = c.boundTarget();
        if (restore == null) return false;
        try {
            try {
                c.prepareTarget();
                c.clearAndBind();
                c.drawGuide();
            } finally {
                c.restore(restore);
            }
            c.composite();
            return true;
        } finally {
            c.resetState();
        }
    }

    /** The alpha byte for the laid-over quad: rounded, so the 0.1 floor is 26/255 and passes the shaders' 0.1 test (a review of 715ea608, finding 1). */
    static int alphaByte(final float alpha) {
        return Math.max(0, Math.min(255, Math.round(alpha * 255)));
    }
}
