package net.faetouched.fixes.fix.flight;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The numbers of {@code flight_speed_limit}, in {@code config/faetouched_fixes-server.toml}. The server's hold for everybody:
 * NeoForge hands them to each player who joins, so the game that decides a flight and the one that checks it read the same.
 */
public final class FlightSettings {

    public static final String FILE_NAME = "faetouched_fixes-server.toml";

    static final double PACE = 0.4;
    static final double LEVEL = 20;
    static final double DIVE = 30;
    static final double CLIMB = 8;
    static final double BEGINS = 0.75;
    static final double LOSES = 0.05;
    static final double PATIENCE = 5;
    static final double SPARE = 1.1;

    /** A speed that nobody reaches, for whoever wants none of the limits. */
    private static final double NONE = 1000;
    private static final double TICKS = 20;

    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue pace;
    private static final ModConfigSpec.DoubleValue level;
    private static final ModConfigSpec.DoubleValue dive;
    private static final ModConfigSpec.DoubleValue climb;
    private static final ModConfigSpec.DoubleValue begins;
    private static final ModConfigSpec.DoubleValue loses;
    private static final ModConfigSpec.DoubleValue patience;
    private static final ModConfigSpec.DoubleValue spare;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Flight on open wings: Icarus' wings, the elytra and whatever else glides. Speeds are blocks a second.",
                "For a small player every number is as much smaller as they fall more slowly.",
                "In a game of your own a change holds at once. On a server, players get it when they join.").push("flight");
        pace = b.comment("How fast the whole flight goes, as a share of what it would be without this. Gravity and every push are cut alike,",
                "so a glide keeps its shape and is only slower. 1 leaves flight as it was.")
                .defineInRange("pace", PACE, 0.05, 1);
        level = b.comment("The most ahead, in level flight and on every slant. This is what bounds how fast new land must be made.",
                (int) NONE + " is as good as no limit, here and below.")
                .defineInRange("level", LEVEL, 1, NONE);
        dive = b.comment("The most straight down.").defineInRange("dive", DIVE, 1, NONE);
        climb = b.comment("The most straight up.").defineInRange("climb", CLIMB, 1, NONE);
        begins = b.comment("From which share of the limit the air begins to hold. Nearer to 1 it is felt later and harder.")
                .defineInRange("begins", BEGINS, 0, 0.99);
        loses = b.comment("Which share of what is over the limit goes in each tick, after a dive or with wings opened in a fall.",
                "0.05 halves it in 0.7 seconds.")
                .defineInRange("loses", LOSES, 0.001, 1);
        b.pop();
        b.comment("What a server does about a player whose own game holds to other numbers: it sets them back, as the game does with",
                "whoever moves too quickly. Whoever opened their own world to others is trusted.").push("server");
        patience = b.comment("How many seconds of flight at the limit may arrive at once, after a connection has stood still.")
                .defineInRange("patience", PATIENCE, 1, 60);
        spare = b.comment("How much faster than the limit somebody may be for good, as a factor.").defineInRange("spare", SPARE, 1, 10);
        b.pop();
        SPEC = b.build();
    }

    private FlightSettings() {
    }

    public static void register(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER, SPEC, FILE_NAME);
    }

    /** Without them (the fix is off, or a server doesn't have it) flight is the game's own. */
    static boolean there() {
        return SPEC.isLoaded();
    }

    static double pace() {
        return pace.get();
    }

    static AirBrake brake() {
        return new AirBrake(level.get() / TICKS, dive.get() / TICKS, climb.get() / TICKS, begins.get(), loses.get());
    }

    /** In ticks. */
    static double patience() {
        return patience.get() * TICKS;
    }

    static double spare() {
        return spare.get();
    }
}
