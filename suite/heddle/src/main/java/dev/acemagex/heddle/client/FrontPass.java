package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.client.SceneLook;
import java.util.function.Supplier;

/**
 * One prop of a scene in front, written twice (0.27.0): first what is solid of it, while what is see-through is only
 * measured; then, once all solid things are drawn, what is see-through, from the farthest prop to the nearest. Most flat
 * items are of a see-through type, so the prop itself cannot say beforehand. Plain, tested without a game. Internal.
 */
final class FrontPass {

    /** What is written. A glint lies on what its item has drawn, so it goes with that. */
    enum Kind {
        SOLID, SEE_THROUGH, GLINT;

        /** {@code sorted}: whether the game sorts the type's vertices, as it does what is see-through. */
        static Kind of(final boolean glint, final boolean sorted) {
            return glint ? GLINT : sorted ? SEE_THROUGH : SOLID;
        }
    }

    /** Whether a prop is drawn in front of the world: not a real entity, nor a GeckoLib model, which draw by their own ways. */
    static boolean takes(final SceneLook look, final boolean entity, final boolean geo) {
        return look.front() && !entity && !geo;
    }

    private final float[] from = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
    private final float[] to = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
    private boolean solid;
    private boolean seeThrough;

    VertexConsumer first(final Kind kind, final Supplier<VertexConsumer> real) {
        return switch (kind) {
            case SOLID -> {
                solid = true;
                yield real.get();
            }
            // an item asks for its glint before its own: whether it is solid isn't known yet. On a see-through one the glint
            // finds nothing drawn to lie on now, and is written again
            case GLINT -> real.get();
            case SEE_THROUGH -> {
                seeThrough = true;
                yield new Measured();
            }
        };
    }

    VertexConsumer second(final Kind kind, final Supplier<VertexConsumer> real) {
        return kind == Kind.SEE_THROUGH || kind == Kind.GLINT && !solid ? real.get() : AlphaBuffers.NOWHERE.getBuffer(null);
    }

    /** Whether there is anything see-through, so that the second writing is needed. */
    boolean again() {
        return seeThrough;
    }

    /** How far the middle of what is see-through is from the camera, squared: the vertices are blocks from it. */
    double distance() {
        if (from[0] > to[0]) return 0;   // nothing was written
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            final double middle = ((double) from[i] + to[i]) / 2;
            sum += middle * middle;
        }
        return sum;
    }

    /** Draws nothing and notes where the vertices are. A new object at each asking: the game refuses to join one with itself. */
    private final class Measured implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            final float[] at = {x, y, z};
            for (int i = 0; i < 3; i++) {
                from[i] = Math.min(from[i], at[i]);
                to[i] = Math.max(to[i], at[i]);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }
    }
}
