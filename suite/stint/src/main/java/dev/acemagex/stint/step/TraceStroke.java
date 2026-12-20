package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import java.util.ArrayList;
import java.util.List;

/**
 * The held trace stroke on the holder's client, as a ribbon that grows with each sample (docs/api-sketch-0.7.md, 5.5),
 * and the order its drawings reach Heddle in (B-194, Stint 0.7.3). Heddle refuses a stamped drawing whose key the scene
 * as put already holds ({@code SceneHandle.putDrawing}) and stops a scene's ID for the session when its listener throws.
 * 0.7.2 put the stroke inside the scene whenever the scene was put again (each record update from the server, which
 * comes while a stroke is held), so the next sample's stamp of the same key was refused: the author's wall trace
 * vanished and no trace was drawn again that session. Here the scene as put never holds the stroke; the stroke is only
 * ever stamped, after each put and after each sample. Heddle draws a stamped ribbon from a state it makes once per key
 * and only appends to, so a stamp put over another of the same key is not drawn: each stamp first removes the key
 * ({@code SceneHandle.removeDrawing} clears the stamp and its ribbon state), so the ribbon grows with each sample (0.7.2's
 * never did). Pure, in a common package so
 * a plain test drives it through press, samples, a put mid-stroke, release and a second press; the client keeps one
 * per open trace step.
 */
public final class TraceStroke {

    /** The stroke ribbon's key in the scene {@code stint:trace}. */
    public static final String KEY = "stroke";

    /** Where the stroke's drawings go: the scene put whole, one drawing stamped onto it, or a stamp taken off. Heddle's, on the client. */
    public interface Canvas {
        void put(List<Drawing> drawings);

        void stamp(Drawing drawing);

        void remove(String key);
    }

    private final List<RibbonPoint> points = new ArrayList<>();
    private boolean holding;

    /** A press: a new stroke. */
    public void press() {
        points.clear();
        holding = true;
    }

    /** A release or a cancel: the stroke ends, its ribbon with it at the next put. */
    public void end() {
        points.clear();
        holding = false;
    }

    public boolean holding() {
        return holding;
    }

    /** A sample's point, while there is room on a ribbon. */
    public void add(final RibbonPoint p) {
        if (points.size() < Drawing.Ribbon.MAX_POINTS) points.add(p);
    }

    public int points() {
        return points.size();
    }

    /** The scene put whole with {@code drawings} (never the stroke), then the stroke stamped onto it. */
    public void put(final Canvas c, final List<Drawing> drawings, final float width, final int argb) {
        for (final Drawing d : drawings) {
            if (d.key().equals(KEY)) throw new IllegalArgumentException("the stroke is stamped, never put with the scene");
        }
        c.put(drawings);
        stamp(c, width, argb);
    }

    /** The stroke stamped onto the scene as it stands, once it has two points: the old stamp and its drawn state taken off first. */
    public void stamp(final Canvas c, final float width, final int argb) {
        if (points.size() < 2) return;
        c.remove(KEY);
        c.stamp(new Drawing.Ribbon(KEY, List.copyOf(points), width, argb, List.of(), Layer.MARK));
    }
}
