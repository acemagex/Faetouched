package dev.acemagex.dwindle.rules;

import java.util.Arrays;
import java.util.Optional;

/** One number of taste: its name in the file and in the command, what is shipped, and what is allowed. Factors are for a body of 1/16 and for smaller ones. */
public enum Num {
    /** Its key was {@code size} while a sixteenth was shipped: under this one a file from then takes over the new size by itself. */
    SIZE("tiny_size", 0.03125, 0.03, 1, "How small /dwindle and the draught make a player: 0.03125 is 1/32, 5.6 cm tall."),
    WALK("walk", 0.125, 0.02, 1, "Walking, against a normal player's: also the push in the air and at a sprinting jump, and being knocked back."),
    SPRINT("sprint", 0.25, 0.02, 1, "The same while sprinting."),
    JUMP("jump", 0.167, 0.02, 1, "How hard a jump takes off."),
    GRAVITY("gravity", 0.25, 0.02, 1, "How fast a small body falls. With less it floats."),
    GLIDE("glide", 0.25, 0.02, 1, "How fast wings carry, against a normal player's at the same angle. It takes the place of gravity on open wings."),
    FLY("fly", 0.25, 0.02, 1, "Flying in creative, against a normal player's."),
    CLIMB("climb", 0.25, 0.02, 1, "Climbing, up and down, against a normal player's."),
    STEP("step", 0.0625, 0.02, 1, "How high it steps up without a jump, against a normal player's 0.6 blocks."),
    REACH("reach", 1.0, 0.1, 4.5, "How far a hand reaches to blocks, in blocks. A normal player's is 4.5."),
    REACH_CREATURES("reach_creatures", 0.67, 0.1, 3, "How far a hand reaches to creatures, in blocks. A normal player's is 3."),
    SWIM("swim", 0.25, 0.02, 1, "Swimming, also upward."),
    HOP("hop", 0.175, 0.12, 0.7, "How many blocks the hop out of water lifts. A pond's rim is 0.111 above the water: with less nobody gets out."),
    FALLS("falls", 0, 0, 1, "The share of a fall's normal harm. 0 for none."),
    BOB("bob", 1, 0, 2, "How much the view bobs while walking, against a normal player's. 0 for none."),
    NEAR("near", 0.9, 0.1, 0.95, "How close to the eye the game starts to draw, as a share of the way to the nearest wall. With more, one sees through walls."),
    TEMPO("tempo", 1.5, 0.25, 4, "How quickly a small player's steps follow each other, against a normal player's."),
    LOUD("loud", 0.4, 0.02, 1, "How loud the sounds are that a small player makes, against a normal player's."),
    PITCH("pitch", 1.5, 0.5, 2, "How high they sound, against a normal player's.");

    private final String key;
    private final double shipped;
    private final double least;
    private final double most;
    private final String says;

    Num(final String key, final double shipped, final double least, final double most, final String says) {
        this.key = key;
        this.shipped = shipped;
        this.least = least;
        this.most = most;
        this.says = says;
    }

    public String key() {
        return key;
    }

    public double shipped() {
        return shipped;
    }

    public double least() {
        return least;
    }

    public double most() {
        return most;
    }

    /** What stands above it in the file. */
    public String says() {
        return says;
    }

    public boolean allows(final double value) {
        return value >= least && value <= most;
    }

    public static Optional<Num> of(final String key) {
        return Arrays.stream(values()).filter(n -> n.key.equals(key)).findFirst();
    }
}
