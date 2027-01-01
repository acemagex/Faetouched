package dev.acemagex.qualia.client;

import dev.acemagex.qualia.mixin.MixinSwitch;
import com.mojang.logging.LogUtils;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/**
 * {@code config/qualia-client.toml} (suite/qualia/docs/look-overlays-and-items.md): a switch per look mechanism, read into volatile fields
 * when NeoForge loads or reloads the file (a saved edit applies within a second, no restart), so every hook reads a plain
 * field from any thread. {@code mixins} is listed here so a player finds it beside the others, but it is read as text by
 * {@link MixinSwitch} before the mixins apply, and takes effect at the next start.
 */
public final class ClientConfig {

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue LOOK;
    private static final ModConfigSpec.BooleanValue TINT;
    private static final ModConfigSpec.BooleanValue RECOLOUR;
    private static final ModConfigSpec.BooleanValue GLOW;
    private static final ModConfigSpec.BooleanValue PARTICLES;
    private static final ModConfigSpec.BooleanValue OVERLAYS;
    private static final ModConfigSpec.BooleanValue NAMES;
    private static final ModConfigSpec.BooleanValue FLEECE;
    private static final ModConfigSpec.IntValue PARTICLE_DISTANCE;
    private static final ModConfigSpec.BooleanValue MIXINS;
    private static final ModConfigSpec.BooleanValue RECIPE_VIEWER;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        LOOK = b.comment("Every look mechanism at once (look files' tints, overlays, glows, particles, names and fleeces; item models by value).",
                "The tooltip fix for zero bonuses is not look and stays.").define("look", true);
        // A boolean since 0.7.0 (suite/qualia/docs/look-tints.md): a 0.6 file's "model", "wash" or "off" fails the spec's
        // check and NeoForge corrects it to true at the first load, with a backup. (0.6.0's first build defined it with
        // defineInList over List.of, whose contains(null) threw in correct on a first launch: the author's crash of
        // 2026-12-03; a boolean's validator is null-safe, and ClientConfigTest loads the spec as FML does.)
        TINT = b.comment("Tints from look files, of every mode (multiply, colourise, hue_shift): false draws none.").define("tint", true);
        RECOLOUR = b.comment("Recoloured textures for tints: true draws every tint as a recoloured copy of the mob's texture where one can be made;",
                "false draws a multiply by the colour the model is passed instead (a model that ignores it is then drawn plain),",
                "and colourise and hue_shift draw their stand-in colour that way.").define("recolour", true);
        GLOW = b.comment("The client glow from look files (the server's glowing effect is the game's and stays).").define("glow", true);
        PARTICLES = b.comment("Particles from look files.").define("particles", true);
        OVERLAYS = b.comment("Overlay textures from look files.").define("overlays", true);
        NAMES = b.comment("Name tags from look files.").define("names", true);
        FLEECE = b.comment("Sheep's wool from look files: false draws the game's own.").define("fleece", true);
        PARTICLE_DISTANCE = b.comment("Blocks from the camera beyond which look-file particles spawn nothing.").defineInRange("particle_distance", 32, 0, 512);
        MIXINS = b.comment("The hard switch: false stops Qualia's four client mixins (tint and recolour, glow, glow colour, fleece) from being applied",
                "at all, read as text before they apply, so it takes effect at the next start. With them off, no tint, no client glow and no other fleece is drawn.")
                .define("mixins", true);
        // 0.8.0: a plain boolean (no list validator, the rule since the launch crash), read at EMI's reload
        RECIPE_VIEWER = b.comment("The recipe viewer (EMI): a mark on recipes that demand or keep a quale, and info pages for graded items.",
                "False registers nothing at EMI's next reload. The item tooltip's demand lines (\"Purity: 90 or more\") are not EMI's and stay.")
                .define("recipe_viewer", true);
        SPEC = b.build();
    }

    private static volatile boolean look = true;
    private static volatile boolean tint = true;
    private static volatile boolean recolour = true;
    private static volatile boolean glow = true;
    private static volatile boolean particles = true;
    private static volatile boolean overlays = true;
    private static volatile boolean names = true;
    private static volatile boolean fleece = true;
    private static volatile int particleDistance = 32;
    private static volatile boolean mixins = true;
    private static volatile boolean recipeViewer = true;

    /** Whether the EMI plugin registers its recipe marks and info pages (0.8.0). */
    public static boolean recipeViewer() {
        return recipeViewer;
    }

    private ClientConfig() {
    }

    /**
     * Reads the spec into the fields: on NeoForge's loading and reloading events for this config. Never throws: a
     * throw from a mod-bus listener leaves the mod state broken for every mod after it, so on any failure the values
     * already in force stay (the defaults at first) and the log says why once. Every value is read before any is set.
     */
    static void refresh() {
        try {
            final boolean lk = LOOK.get();
            final boolean tn = TINT.get();
            final boolean rc = RECOLOUR.get();
            final boolean gl = GLOW.get();
            final boolean pa = PARTICLES.get();
            final boolean ov = OVERLAYS.get();
            final boolean nm = NAMES.get();
            final boolean fl = FLEECE.get();
            final int pd = PARTICLE_DISTANCE.get();
            final boolean mx = MIXINS.get();
            final boolean rv = RECIPE_VIEWER.get();
            recipeViewer = rv;
            look = lk;
            tint = tn;
            recolour = rc;
            glow = gl;
            particles = pa;
            overlays = ov;
            names = nm;
            fleece = fl;
            particleDistance = pd;
            mixins = mx;
            refreshFailed = false; // a later failure is logged again
        } catch (final RuntimeException | LinkageError e) {
            if (!refreshFailed) LOG.error("Qualia: config/qualia-client.toml could not be read; the look keeps its current settings (the defaults at first)", e);
            refreshFailed = true;
        }
    }

    private static final Logger LOG = LogUtils.getLogger();
    private static volatile boolean refreshFailed;

    public static boolean look() {
        return look;
    }

    /** Whether tints are drawn, of any mode; false whenever look is off. */
    public static boolean tint() {
        return look && tint;
    }

    /** Whether tints may be drawn as recoloured textures; false whenever look is off. The tint setting is checked beside it. */
    public static boolean recolour() {
        return look && recolour;
    }

    public static boolean glow() {
        return look && glow;
    }

    public static boolean particles() {
        return look && particles;
    }

    public static boolean overlays() {
        return look && overlays;
    }

    public static boolean names() {
        return look && names;
    }

    /** Whether a sheep's wool may be drawn with a look file's texture (0.13.0). */
    public static boolean fleece() {
        return look && fleece;
    }

    public static int particleDistance() {
        return particleDistance;
    }

    /** The file's {@code mixins} value as NeoForge reads it now (the switch itself was read at start). */
    public static boolean mixinsSetting() {
        return mixins;
    }

    /** The settings as {key, value} pairs, one per line in {@code /qualia look status}. */
    static java.util.List<String[]> settings() {
        return java.util.List.of(new String[] {"look", String.valueOf(look)}, new String[] {"tint", String.valueOf(tint)},
                new String[] {"recolour", String.valueOf(recolour)}, new String[] {"glow", String.valueOf(glow)}, new String[] {"particles", String.valueOf(particles)},
                new String[] {"overlays", String.valueOf(overlays)}, new String[] {"names", String.valueOf(names)}, new String[] {"fleece", String.valueOf(fleece)},
                new String[] {"particle_distance", String.valueOf(particleDistance)}, new String[] {"mixins (read again at the next start)", String.valueOf(mixins)});
    }
}
