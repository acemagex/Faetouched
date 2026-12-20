package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.RibbonPoint;
import java.util.List;

/**
 * A shown ribbon, fed while it draws (interface point 4: a traced stroke grows as it is traced). Past
 * {@link Drawing.Ribbon#MAX_POINTS} the oldest points go. Implemented by Heddle only. Client thread only.
 *
 * <p>Since 0.10.0.
 */
public interface RibbonHandle {

    void append(List<RibbonPoint> points);

    /** Replaces the ribbon's marks (a lit notch). */
    void marks(List<Drawing.Mark> marks);

    List<RibbonPoint> points();
}
