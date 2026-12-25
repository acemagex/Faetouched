package dev.acemagex.pollard.client.lean;

import java.util.function.DoubleFunction;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.world.phys.Vec3;

/** Moves the corners of a face, each by how high it is. */
final class Shear {

    private static final int CORNERS = 4;

    private Shear() {
    }

    /** The face with its corners moved; the one given stays as it is. */
    static BakedQuad moved(final BakedQuad quad, final DoubleFunction<Vec3> by) {
        final int[] all = quad.getVertices().clone();
        final int each = all.length / CORNERS;
        for (int at = 0; at < all.length; at += each) {
            // a corner begins with x, y and z, whatever else the format holds
            final Vec3 way = by.apply(Float.intBitsToFloat(all[at + 1]));
            all[at] = Float.floatToRawIntBits((float) (Float.intBitsToFloat(all[at]) + way.x));
            all[at + 2] = Float.floatToRawIntBits((float) (Float.intBitsToFloat(all[at + 2]) + way.z));
        }
        return new BakedQuad(all, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }
}
