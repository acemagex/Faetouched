package dev.acemagex.wicket.doorway;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/** What an eye sees of something flat in front of an opening. All places are as from that eye, which is at the origin. */
public final class Outline {

    private Outline() {
    }

    /**
     * The part of a flat piece that lies before or behind the opening, and not beside it.
     *
     * @param piece   its corners in order, with no corner that points inward
     * @param opening likewise
     * @return the corners of that part, in order; none if there is no such part, or the eye looks along the opening
     */
    public static List<Vector3f> within(final List<Vector3f> piece, final List<Vector3f> opening) {
        final Vector3f middle = new Vector3f();
        opening.forEach(middle::add);
        middle.div(opening.size());
        List<Vector3f> left = piece;
        for (int i = 0; i < opening.size() && !left.isEmpty(); i++) {
            // the plane through the eye and one edge
            final Vector3f n = new Vector3f(opening.get(i)).cross(opening.get((i + 1) % opening.size()));
            final float in = n.dot(middle);
            if (Math.abs(in) < 1e-5F) return List.of();
            left = onSide(left, in < 0 ? n.negate() : n);
        }
        return left;
    }

    private static List<Vector3f> onSide(final List<Vector3f> piece, final Vector3f n) {
        final List<Vector3f> out = new ArrayList<>();
        for (int i = 0; i < piece.size(); i++) {
            final Vector3f a = piece.get(i), b = piece.get((i + 1) % piece.size());
            final float da = n.dot(a), db = n.dot(b);
            if (da >= 0) out.add(a);
            if (da > 0 && db < 0 || da < 0 && db > 0) out.add(new Vector3f(a).lerp(b, da / (da - db)));
        }
        return out.size() < 3 ? List.of() : out;
    }
}
