package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.renderer.RenderStateShard;

/**
 * The depth state of everything Heddle draws seen through blocks (0.18.3, B-209): the depth test switched off.
 *
 * <p>The game's own {@code NO_DEPTH_TEST} does not do that. Its set-up is empty (a depth function of "always" is skipped),
 * so a type using it is drawn with whatever the last drawing left: seen through blocks after one that cleared the test,
 * hidden behind them after one that set it. Since 0.18.2 the face outlines' picture, which leaves the test on, is drawn
 * right before the block outlines, and a recall's lit block was no longer seen through the vein. Client thread only.
 * Internal.
 */
final class SeenThrough extends RenderStateShard.DepthTestStateShard {

    /** {@code GL_DEPTH_TEST} and {@code GL_ALWAYS}, named without LWJGL (suite rule: the game's wrappers only). */
    private static final int GL_DEPTH_TEST = 0x0B71;
    private static final int GL_ALWAYS = 0x0207;

    static final SeenThrough STATE = new SeenThrough(RenderSystem::disableDepthTest);

    private final Runnable off;

    SeenThrough(final Runnable off) {
        super("heddle_seen_through", GL_ALWAYS);
        this.off = off;
    }

    @Override
    public void setupRenderState() {
        off.run();
    }

    /** Runs a drawing and puts the depth test back as it was found, whatever the drawing did, so other mods' drawings after it see no change. */
    static void keeping(final Runnable drawing) {
        keeping(() -> GlStateManager._getInteger(GL_DEPTH_TEST) != 0, on -> {
            if (on) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }, drawing);
    }

    /** {@link #keeping(Runnable)} over any switch (a plain test gives its own). */
    static void keeping(final BooleanSupplier read, final Consumer<Boolean> set, final Runnable drawing) {
        final boolean found = read.getAsBoolean();
        try {
            drawing.run();
        } finally {
            set.accept(found);
        }
    }
}
