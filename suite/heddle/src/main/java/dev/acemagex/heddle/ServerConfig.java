package dev.acemagex.heddle;

import dev.acemagex.heddle.input.InputSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/heddle-server.toml}, Heddle's first server config (0.7.0, knowledge/archive/suite-api-sketches/heddle/api-sketch-0.7.md, section 12):
 * read into volatile fields when NeoForge loads or reloads it. NeoForge 21.1 reads a server config from the instance's
 * {@code config} folder; a copy in a world's {@code serverconfig} folder overrides it for that world (0.7.0's pages named
 * {@code serverconfig/} alone, corrected in 0.7.1). Internal.
 */
public final class ServerConfig {

    public static final String FILE = "heddle-server.toml";
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ALLOW_FAKE_PLAYERS;
    private static final ModConfigSpec.BooleanValue WHILE_MINING;
    private static final ModConfigSpec.ConfigValue<String> SNEAKING_AT_USABLE;
    private static final ModConfigSpec.IntValue UNUSED_USE_PER_SECOND;
    private static final ModConfigSpec.IntValue TIMED_BURST;
    private static final ModConfigSpec.DoubleValue TIMED_SLACK;
    private static final ModConfigSpec.IntValue TIMED_GRACE;
    private static final ModConfigSpec.BooleanValue MOB_GUESS_YIELDS;
    private static final ModConfigSpec.IntValue HOLDS_PER_PLAYER;
    private static final ModConfigSpec.IntValue HOLDS_PER_SERVER;
    private static final ModConfigSpec.IntValue HOLD_MARGIN;
    private static volatile boolean mobGuessYields;

    /** 0.11.0: whether a mob's griefing guess yields to other notes and to a plant growing (off by default, the author's call). */
    public static boolean mobGuessYields() {
        return mobGuessYields;
    }

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("input");
        WHILE_MINING = b.comment("The unused right-click (suite/heddle/docs/actions.md): report a fresh right-click made while a block is being mined,",
                "which the game itself ignores, so a knack can be started mid-swing. Sent to every client.").define("while_mining", true);
        SNEAKING_AT_USABLE = b.comment("A sneaking right-click: \"allow\" reports it like any other (the game does nothing with it while a tool is held),",
                "\"never\" reports nothing while the player sneaks. A third value is reserved for a block tag and not built in 0.7.0. Sent to every client.")
                .define("sneaking_at_usable", "allow", v -> v instanceof String s && (s.equals("allow") || s.equals("never")));
        UNUSED_USE_PER_SECOND = b.comment("At most this many unused right-clicks per player per second are taken; more are dropped.").defineInRange("unused_use_per_second", 10, 1, 100);
        b.pop();
        b.push("timed_input");
        TIMED_BURST = b.comment("Timed input (suite/heddle/docs/timed-input.md): how many hits may arrive bunched together (after a stall or lag)",
                "before the server holds them to the beat's pace.").defineInRange("burst", 3, 1, 20);
        TIMED_SLACK = b.comment("How much faster than the beat back-to-back hits may come, 0 to 1: a hit is refilled every period x (1 - slack)",
                "of real time. 1 turns the bound off.").defineInRange("slack", 0.5, 0.0, 1.0);
        TIMED_GRACE = b.comment("How many ticks after a beat's window its result waits for the client's late report before it counts as not played.")
                .defineInRange("result_grace_ticks", 20, 0, 200);
        b.pop();
        // 0.11.0 (suite/heddle/docs/zone-watches-and-input.md): the author kept today's behaviour (2026-12-12); the narrowing waits behind this
        b.push("zone_watch");
        MOB_GUESS_YIELDS = b.comment("A held zone's watch: a mob's griefing check (posted every tick or two for villagers, zombies, snow golems,",
                "whatever they then do) names MOB at its feet. True: that guess yields to any other cause noted there, and to a plant",
                "growing near it that tick (a crop under a villager is then not put on it). False, the default: as before 0.11.0.")
                .define("mob_guess_yields", false);
        b.pop();
        // 0.22.0: the author's rule (2026-11-30): a place fed by live gas stays loaded while it runs, up to a cap, and freezes past it
        b.push("chunk_holds");
        HOLDS_PER_PLAYER = b.comment("Places kept loaded with nobody near, while something runs in them that needs it (suite/heddle/docs/chunk-holds.md):",
                "how many may count for one player. A place past the cap is frozen while it is unloaded, and is held when its turn comes. 0: none.")
                .defineInRange("per_player", 8, 0, 256);
        HOLDS_PER_SERVER = b.comment("How many places the whole server keeps loaded, those nobody is known to own included. 0: none.")
                .defineInRange("per_server", 32, 0, 256);
        HOLD_MARGIN = b.comment("The most chunks kept on every side of such a place, whatever its mod asks for: 1 is nine ticking chunks a place, 2 is twenty-five.",
                "No land is generated for it: a chunk joins once it and the two rings around it exist.").defineInRange("max_margin", 1, 0, dev.acemagex.heddle.api.ChunkHolds.MOST_MARGIN);
        b.pop();
        b.push("debug");
        ALLOW_FAKE_PLAYERS = b.comment("For tests only: let a machine's stand-in player (a FakePlayer) begin activities, which the arbiter otherwise always refuses.",
                "The test world's headless rows turn it on; leave it off in play.").define("allow_fake_players", false);
        b.pop();
        SPEC = b.build();
    }

    private static volatile boolean allowFakePlayers;

    private ServerConfig() {
    }

    private static volatile InputSettings inputSettings = InputSettings.DEFAULT;
    private static volatile int unusedUsePerSecond = 10;

    static void refresh() {
        allowFakePlayers = ALLOW_FAKE_PLAYERS.get();
        inputSettings = new InputSettings(WHILE_MINING.get(), "never".equals(SNEAKING_AT_USABLE.get()));
        unusedUsePerSecond = UNUSED_USE_PER_SECOND.get();
        timedBurst = TIMED_BURST.get();
        timedSlack = TIMED_SLACK.get();
        timedGrace = TIMED_GRACE.get();
        mobGuessYields = MOB_GUESS_YIELDS.get();
        holdsPerPlayer = HOLDS_PER_PLAYER.get();
        holdsPerServer = HOLDS_PER_SERVER.get();
        holdMargin = HOLD_MARGIN.get();
    }

    private static volatile int holdsPerPlayer = 8;
    private static volatile int holdsPerServer = 32;
    private static volatile int holdMargin = 1;

    /** 0.22.0: how many held places may count for one player. */
    public static int holdsPerPlayer() {
        return holdsPerPlayer;
    }

    /** 0.22.0: how many held places the server allows. */
    public static int holdsPerServer() {
        return holdsPerServer;
    }

    /** 0.22.0: the widest margin of a held place, in chunks. */
    public static int holdMargin() {
        return holdMargin;
    }

    private static volatile int timedBurst = 3;
    private static volatile double timedSlack = 0.5;
    private static volatile int timedGrace = 20;

    public static int timedBurst() {
        return timedBurst;
    }

    public static double timedSlack() {
        return timedSlack;
    }

    public static int timedGraceTicks() {
        return timedGrace;
    }

    /** The unused right-click's switches, as the config file sets them (the defaults before it loads). */
    public static InputSettings inputSettings() {
        return inputSettings;
    }

    public static int unusedUsePerSecond() {
        return unusedUsePerSecond;
    }

    /**
     * The JVM property for the test world's headless runs: {@code -Dheddle.test=true} (the headless tool's
     * {@code --jvm-prop heddle.test=true}) lets a FakePlayer begin activities and registers two test activity kinds,
     * whatever the config file says. Never set in play.
     */
    public static final String TEST_PROPERTY = dev.acemagex.heddle.api.TestSwitch.PROPERTY;

    /**
     * Whether the test side is on for this launch: the JVM property, or (0.14.0, B-183) the switch set in the game with
     * {@code /heddle test on} ({@link dev.acemagex.heddle.api.TestSwitch}). Registers the test commands, the test block,
     * the test kinds and handlers.
     */
    public static boolean testRun() {
        return dev.acemagex.heddle.api.TestSwitch.on();
    }

    /**
     * Whether a FakePlayer may begin activities: the config file's {@code debug.allow_fake_players}, or the JVM property
     * alone (the headless rows' stand-in players); the switch set in the game does not change this (0.14.0), so turning
     * on the test side in a world being played never lets machines act as players.
     */
    public static boolean allowFakePlayers() {
        return allowFakePlayers || dev.acemagex.heddle.api.TestSwitch.byProperty();
    }
}
