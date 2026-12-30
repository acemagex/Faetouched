package dev.acemagex.dwindle.rules;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** Numbers that make a pace together, to try one against another. Wings go with the gravity, flying and climbing with the sprint. */
public enum Pace {
    /** The true proportion of a sixteenth, at which a tiny room is crossed as a normal one is. */
    STATELY(0.0625, 0.0625, 0.0625, 0.0625),
    /** As shipped: a stroll through rooms, a dash through grass. */
    BRISK(Num.WALK.shipped(), Num.SPRINT.shipped(), Num.JUMP.shipped(), Num.GRAVITY.shipped()),
    QUICK(0.25, 0.25, 0.167, 0.25);

    private final double walk;
    private final double sprint;
    private final double jump;
    private final double gravity;

    Pace(final double walk, final double sprint, final double jump, final double gravity) {
        this.walk = walk;
        this.sprint = sprint;
        this.jump = jump;
        this.gravity = gravity;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Pace> of(final String key) {
        return Arrays.stream(values()).filter(p -> p.key().equals(key)).findFirst();
    }

    public Numbers in(final Numbers n) {
        return n.with(Num.WALK, walk).with(Num.SPRINT, sprint).with(Num.JUMP, jump).with(Num.GRAVITY, gravity)
                .with(Num.GLIDE, gravity).with(Num.FLY, sprint).with(Num.CLIMB, sprint);
    }
}
