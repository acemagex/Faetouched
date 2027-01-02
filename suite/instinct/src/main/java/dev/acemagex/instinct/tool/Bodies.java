package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Ways;

/**
 * The bodies that way-finding is tried with, after prototypes/way-finding/BODIES.md: every number is a stand-in until a creature's
 * body file gives it.
 */
public final class Bodies {
    private Bodies() {
    }

    /** Two wide, high upright and low at a sprint; it leaps with a run-up, climbs, and lets itself down. */
    public static Body leshy() {
        return leshy(true);
    }

    /** The Leshy as the trial in JavaScript knew it: no footing to find, as fast up a steep slope as on the flat, turns for nothing, and the best way there is. */
    public static Body trial() {
        return leshy(false);
    }

    private static Body leshy(final boolean whole) {
        final Body.Maker m = Body.walker(whole ? "leshy" : "leshy as the trial had it", 1.9).pace("walk", 0.0453, 4.95).pace("jog", 0.1576, 4.5).pace("sprint", 0.3502, 3.4).turn(4).drop(1)
                .way(new Ways.Climb(3, 50)).way(new Ways.Down(3, 35))
                .way(new Ways.Leap(4, 12, 4, 8, 6, 3.4, (far, up) -> 28 + Math.max(12, far * 2.2) + (up >= 1.5 ? 25 : 10)));
        if (!whole) m.turns(0).precision(1);
        else m.steep(new Line.Steep(6, 8, 2, 12), 0.1576).limb(1.6, 0.8, 1.5, 2, 2).limb(1.6, -0.8, 1.5, 2, 2).limb(-0.9, 0.5, 1.5, 2, 2).limb(-0.9, -0.5, 1.5, 2, 2);
        return m.done();
    }

    /** The smallest that works: a width, a height and two paces. */
    public static Body humanoid() {
        return Body.walker("humanoid", 0.6).pace("walk", 0.11, 1.95).pace("run", 0.2, 1.95).done();
    }

    /** The humanoid, but it swims: no creature of the game's so far. */
    public static Body swimmer() {
        return Body.walker("swimmer", 0.6).pace("walk", 0.11, 1.95).pace("run", 0.2, 1.95).swim(new Body.Swim(1.365, 0.55, 0.1, 0.1, 150, 1)).done();
    }

    /** Longer than it is wide, and it bounds. */
    public static Body hound() {
        return Body.walker("hound", 0.9).length(1.6).pace("walk", 0.1, 0.95).pace("trot", 0.2, 0.95).pace("gallop", 0.35, 0.95)
                .way(new Ways.Leap(2, 5, 1, 4, 2, 0.95, (far, up) -> 8 + far * 3)).done();
    }
}
