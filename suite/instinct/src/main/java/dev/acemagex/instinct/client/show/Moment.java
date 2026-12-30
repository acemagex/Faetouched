package dev.acemagex.instinct.client.show;

import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Shot;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** What the view draws: now, or one tick of what was kept ({@link ShowPast}). */
interface Moment {
    Map<Integer, Shot> shots();

    /** Whether all of a creature is shown, and not only its label. */
    boolean pinned(int creature);

    /** Where a creature stands, so far into the tick; null for one that is not known to this game. */
    @Nullable
    Pose pose(int creature, float part);

    /** The level's time. */
    long time();
}
