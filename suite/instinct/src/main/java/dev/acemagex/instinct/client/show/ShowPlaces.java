package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.way.Trace;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Thousands of places on the ground at once: where a creature looked for its way, by order, and where it can stand. Their corners are
 * laid once for each change and kept by the graphics card, so that a frame only says where they lie from the eye. Render thread.
 */
final class ShowPlaces {
    /** Blocks over the ground: the search's lie on the other's. */
    private static final double OVER = 0.05;
    private static final double SEARCH_OVER = 0.09;
    /** Half a place's side, in blocks. */
    private static final float SEARCH = 0.17f;
    private static final float GROUND = 0.42f;
    private static final int STANDS = 0x5055DD88;
    private static final int OUT = 0x60FF6633;
    /** From the first place it looked at to the last. */
    private static final int[] ORDER = {0xFF6A5BFF, 0xFF24B4D6, 0xFF55E07A, 0xFFFFE14D, 0xFFFF6A3C};

    /** What was laid, for the very object it was laid from. */
    private static final class Mesh {
        final Object of;
        final Vec3 from;
        final VertexBuffer corners;
        final boolean search;
        boolean used = true;

        Mesh(final Object of, final Vec3 from, final VertexBuffer corners, final boolean search) {
            this.of = of;
            this.from = from;
            this.corners = corners;
            this.search = search;
        }
    }

    /** By the creature's id, twice: the search's odd. */
    private final Map<Long, Mesh> meshes = new HashMap<>();

    /** Before those of a frame are named. */
    void begin() {
        for (final Mesh m : meshes.values()) m.used = false;
    }

    void show(final int creature, final Shot shot) {
        if (shot.ground() != null) lay(creature * 2L, shot.ground(), shot.ground().stands(), shot.ground().out());
        if (shot.search() != null) lay(creature * 2L + 1, shot.search().at(), shot.search().at(), null);
    }

    /** Those that were not named are let go of; whether any is left. */
    boolean end() {
        for (final Iterator<Mesh> i = meshes.values().iterator(); i.hasNext();) {
            final Mesh m = i.next();
            if (m.used) continue;
            m.corners.close();
            i.remove();
        }
        return !meshes.isEmpty();
    }

    private void lay(final long key, final Object of, final Shot.Places places, final Shot.Places out) {
        final Mesh has = meshes.get(key);
        if (has != null && has.of == of) {
            has.used = true;
            return;
        }
        final int all = places.at().length + (out == null ? 0 : out.at().length);
        if (all == 0) return; // the one before is let go of at the end
        final boolean search = out == null;
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(all * 4 * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            final BufferBuilder to = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            final int n = places.at().length;
            for (int i = 0; i < n; i++) quad(to, places, i, search ? SEARCH : GROUND, search ? order(n < 2 ? 1 : (double) i / (n - 1)) : STANDS);
            if (!search) for (int i = 0; i < out.at().length; i++) quad(to, out, i, GROUND, OUT);
            try (MeshData mesh = to.buildOrThrow()) {
                final VertexBuffer corners = has != null ? has.corners : new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
                corners.bind();
                corners.upload(mesh);
                VertexBuffer.unbind();
                meshes.put(key, new Mesh(of, new Vec3(places.x(), places.y() / 16.0, places.z()), corners, search));
            }
        }
    }

    private static void quad(final BufferBuilder to, final Shot.Places of, final int i, final float half, final int colour) {
        final int p = of.at()[i];
        final float x = Trace.alongX(p) + (of.middle() ? 0.5f : 0);
        final float y = (float) Trace.up(p);
        final float z = Trace.alongZ(p) + (of.middle() ? 0.5f : 0);
        to.addVertex(x - half, y, z - half).setColor(colour);
        to.addVertex(x - half, y, z + half).setColor(colour);
        to.addVertex(x + half, y, z + half).setColor(colour);
        to.addVertex(x + half, y, z - half).setColor(colour);
    }

    /** The colour of a place that far along in the order: 0 for the first, 1 for the last. */
    private static int order(final double part) {
        final double at = part * (ORDER.length - 1);
        final int i = Math.min(ORDER.length - 2, (int) at);
        final double on = at - i;
        int c = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) c = c << 8 | (int) Math.round((ORDER[i] >> shift & 255) * (1 - on) + (ORDER[i + 1] >> shift & 255) * on);
        return c;
    }

    /** Draws them with the state as {@link ShowLines} has set it. Through what is before them only the search is seen, else a cave under the feet would hide it. */
    void draw(final Vec3 eye, final boolean through) {
        for (final Mesh m : meshes.values()) {
            if (through && !m.search) continue;
            final Vec3 at = m.from.subtract(eye).add(0, m.search ? SEARCH_OVER : OVER, 0);
            final Matrix4f model = new Matrix4f(RenderSystem.getModelViewMatrix()).translate((float) at.x, (float) at.y, (float) at.z);
            m.corners.bind();
            m.corners.drawWithShader(model, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionColorShader());
        }
        VertexBuffer.unbind();
    }

    void forget() {
        begin();
        end();
    }
}
