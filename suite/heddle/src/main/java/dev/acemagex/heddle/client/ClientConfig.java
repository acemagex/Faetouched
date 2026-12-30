package dev.acemagex.heddle.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/heddle-client.toml} (suite/heddle/docs/client-cues-and-hud.md): the player's own settings for Heddle's client
 * pieces, read into volatile fields when NeoForge loads or reloads the file, so the render thread reads a plain field.
 * Since 0.7.0.
 */
public final class ClientConfig {

    public static final String FILE = "heddle-client.toml";
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue CUE_OPACITY;
    /** The cue draw path's default word, {@code shared} (0.7.2, the author's call). */
    static final String CUE_DRAW_DEFAULT = "shared";
    private static final ModConfigSpec.ConfigValue<String> CUE_DRAW;
    private static final ModConfigSpec.IntValue HUD_OFFSET;
    private static final ModConfigSpec.DoubleValue HUD_SCALE;
    private static final ModConfigSpec.BooleanValue HIDE_HUD;
    private static final ModConfigSpec.IntValue DRAWING_DISTANCE;
    private static final ModConfigSpec.ConfigValue<String> DRAWING_DARKEN;
    private static final ModConfigSpec.BooleanValue TIMING_READOUT;
    private static final ModConfigSpec.IntValue CUE_LEAD_MS;
    private static final ModConfigSpec.IntValue SOUND_LEAD_MS;
    private static final ModConfigSpec.BooleanValue SOUND_ON_FRAME;
    private static final ModConfigSpec.IntValue JUDGE_CENTRE_MS;
    private static final ModConfigSpec.BooleanValue PHOTON_TINT;
    private static final ModConfigSpec.BooleanValue PHOTON_BEAM;
    private static final ModConfigSpec.BooleanValue OUTLINE_THROUGH;
    private static final ModConfigSpec.IntValue EFFECT_SPRITES;
    private static final ModConfigSpec.BooleanValue LIVE_EFFECTS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> LIVE_EFFECT_FOLDERS;
    /** The words of each 0.13.0 setting, its default first (declared before the static block, which reads them). */
    static final String[] BODY_DRAW_WORDS = {"buffer", "immediate"};
    static final String[] GUIDE_MODE_WORDS = {"xray", "tint"};
    static final String[] XRAY_LAYER_WORDS = {"target", "cull"};
    static final String[] CHIP_OUTLINE_WORDS = {"cube", "cells", "both"};
    /** 0.19.0: how a darkened drawing is drawn. */
    static final String[] DRAWING_DARKEN_WORDS = {"multiply", "tint"};
    /** 0.16.2: which of the guide's edges the wireframe draws. */
    static final String[] WIREFRAME_EDGES_WORDS = {"all", "near"};
    private static final ModConfigSpec.ConfigValue<String> BODY_DRAW;
    private static final ModConfigSpec.ConfigValue<String> GUIDE_MODE;
    private static final ModConfigSpec.ConfigValue<String> XRAY_LAYER;
    private static final ModConfigSpec.DoubleValue XRAY_ALPHA;
    private static final ModConfigSpec.BooleanValue GUIDE_WIREFRAME;
    private static final ModConfigSpec.ConfigValue<String> GUIDE_WIREFRAME_EDGES;
    private static final ModConfigSpec.ConfigValue<String> CHIP_OUTLINE;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CUE_OPACITY = b.comment("How strongly cues on block faces are drawn (a timed strike's beat, a stint's vein), from 0 (not at all) to 1 (as the mod asks).")
                .defineInRange("cue_opacity", 1.0, 0.0, 1.0);
        CUE_DRAW = b.comment("How cues on block faces are drawn: shared (the default) or own.",
                "shared: drawn along with the game's entities and block entities, so chests, other block entities and mobs stay under a cue.",
                "own: drawn at once, before them. Use it only if cues vanish under water or behind stained glass with a shader pack on;",
                "chests, other block entities and mobs then draw over a cue, even from behind the cued block.")
                // a null-safe check, never defineInList with List.of: NeoForge asks a missing key's validator about null,
                // and List.of(...).contains(null) throws (Qualia 0.6.0's first-launch crash; suite/qualia/docs/architecture.md)
                .define("cue_draw", CUE_DRAW_DEFAULT, ClientConfig::isCueDrawWord);
        // 0.12.0 (B-171): the fallback for a shader pack that hides or garbles lines drawn through blocks
        OUTLINE_THROUGH = b.comment("Whether outlines a mod asks to be seen through everything (a stint's flashed block) are drawn through blocks.",
                "false: every outline is drawn tested against depth, hidden by what stands in front of it. Use it if a shader pack hides or garbles them.")
                .define("outline_through", true);
        HUD_OFFSET = b.comment("How far below the crosshair, in GUI pixels, the top of the row of HUD pieces sits (a knack's meter, a stint's ring);",
                "negative puts the row's bottom edge that far above it. The default, -12, keeps the row clear of the attack indicator.")
                .defineInRange("hud_offset", -12, -200, 200);
        HUD_SCALE = b.comment("The size of the HUD pieces, 1 as the mods draw them.").defineInRange("hud_scale", 1.0, 0.5, 3.0);
        HIDE_HUD = b.comment("Hide every HUD piece Heddle lays out.").define("hide_hud", false);
        DRAWING_DISTANCE = b.comment("How far away, in blocks, drawings on surfaces are drawn (a stint's ribbons, cracks and meters; since 0.10.0).",
                "Farther than about 40 blocks their thin layers start to flicker against the surface; props are drawn as far as you can see.")
                .defineInRange("drawing_distance", 32, 8, 256);
        // 0.19.0 (B-219): the fallback for a shader pack that draws the game's block-breaking cracks in a way of its own
        DRAWING_DARKEN = b.comment("How a drawing that darkens the surface under it is drawn (a stint's chiselled line; since 0.19.0): multiply (the default) or tint.",
                "multiply: the surface's own pixels made darker, the way the game draws block-breaking cracks.",
                "tint: its colour laid over the surface. Use it if a shader pack draws darkened lines wrongly.")
                .define("drawing_darken", DRAWING_DARKEN_WORDS[0], v -> isWord(v, DRAWING_DARKEN_WORDS));
        // B-138: the timing readout and the shifts to tune a beat by feel (suite/heddle/docs/timing-readout.md)
        b.push("timing");
        TIMING_READOUT = b.comment("Debug: for each judged press on a beat, a chat line of how far it was from the beat, the yellow frame, the",
                "beat's sound, the click's sending, the server's receipt and the block's break, in milliseconds (+: the press came after),",
                "with running means; written to heddle-timing/ in the game folder too. Off in ordinary play.")
                .define("timing_readout", false);
        CUE_LEAD_MS = b.comment("Draw the beat's cue this many milliseconds early (negative: late). Only the drawing moves; the judging does not.")
                .defineInRange("cue_lead_ms", 0, -250, 250);
        SOUND_LEAD_MS = b.comment("Play the beat's sound this many milliseconds early (negative: late). Only the sound moves.")
                .defineInRange("sound_lead_ms", 0, -250, 250);
        SOUND_ON_FRAME = b.comment("Play the beat's sound on the first frame after the beat, from the same clock as the cue and the judging (true, since 0.9.1),",
                "or on the first game tick after it, up to 50 ms later, as before 0.9.1 (false).")
                .define("sound_on_frame", true);
        JUDGE_CENTRE_MS = b.comment("Centre the judged window this many milliseconds after the beat (negative: before), so a press that",
                "much late counts as on time. Only the judging moves; the cue and the sound do not.")
                .defineInRange("judge_centre_ms", 0, -250, 250);
        b.pop();
        // 0.11.0: Photon's colour and beam (suite/heddle/docs/scenes-picking-and-effects.md). 0.13.0: on by default (the author's answer 100), under
        // new names, since a changed default never changes a value already in a file: NeoForge drops the old photon_tint and
        // photon_beam lines and writes these at their defaults (suite/heddle/docs/client-cues-and-hud.md)
        b.push("effects");
        PHOTON_TINT = b.comment("With Photon installed, colour a Photon effect a mod asks for in a colour (each emitter's start colour, set as it",
                "starts), and play a Photon effect for a run kept for a while (started once, stopped at its end). The Photon layers of a layered",
                "effect need it too, and are not drawn without it.",
                "Off: such an effect plays its vanilla particles instead, in the colour, replayed while the run lasts.")
                .define("photon_colour", true);
        PHOTON_BEAM = b.comment("With Photon installed, draw an effect between two points as a Photon beam built in code.",
                "Off: it is drawn as a line of vanilla particles.")
                .define("photon_beams", true);
        // 0.26.0: the layered effect files (suite/heddle/docs/effect-files.md)
        EFFECT_SPRITES = b.comment("How many sprites the layered effects of spells may show together. Past three quarters of it new ones thin out;",
                "at it none are added. 0 shows none.")
                .defineInRange("effect_sprites", 4000, 0, 20_000);
        LIVE_EFFECTS = b.comment("For whoever makes effects: read a saved effect file at once, with no resource reload. Off, it is on from the first",
                "/heddle effects preview or live on until the game is closed.")
                .define("live_effects", false);
        LIVE_EFFECT_FOLDERS = b.comment("The assets folders looked at for it, from the game folder.")
                .defineListAllowEmpty("live_effect_folders", java.util.List.of("kubejs/assets"), () -> "kubejs/assets", v -> v instanceof String);
        b.pop();
        // 0.13.0 (B-178): bodies of cells and the inner guide (suite/heddle/docs/client-outlines.md); each read at every frame
        b.push("carving");
        BODY_DRAW = b.comment("How a body of cells (a workpiece being carved) is drawn: buffer (the default) or immediate.",
                "buffer: kept on the graphics card and redrawn only when it changes. immediate: every face sent each frame, as the",
                "second drawing trial drew it. Try immediate if a body looks wrong with a shader pack on.")
                .define("body_draw", BODY_DRAW_WORDS[0], v -> isWord(v, BODY_DRAW_WORDS));
        GUIDE_MODE = b.comment("How the guide inside a body (the staff inside the wood) is shown: xray (the default) or tint.",
                "xray: seen through its own wood only (walls hide it), at xray_alpha. tint: the wood's own colour warmed over it, nothing extra drawn,",
                "kept as a fallback until the guide has been seen with shader packs on.")
                .define("guide_mode", GUIDE_MODE_WORDS[0], v -> isWord(v, GUIDE_MODE_WORDS));
        XRAY_LAYER = b.comment("How the x-ray guide is kept to one even layer: target (the default) or cull.",
                "target: drawn into a picture of its own, then laid over the frame once, so it is equally see-through everywhere.",
                "cull: only its sides facing you are drawn, cheaper, but where one part of the staff stands in front of another",
                "(a ring before the shaft) the two layers look stronger.")
                .define("xray_layer", XRAY_LAYER_WORDS[0], v -> isWord(v, XRAY_LAYER_WORDS));
        XRAY_ALPHA = b.comment("How strongly the x-ray guide is drawn, from 0.1 (faint) to 1 (solid); 0.25 (the default since 0.16.1)",
                "is a quarter strength. Below 0.1 a shader pack throws it away.")
                .defineInRange("xray_alpha", 0.25, 0.1, 1.0);
        GUIDE_WIREFRAME = b.comment("Whether the x-ray guide's own shape is outlined too, a wireframe along its edges (since 0.16.1), so its",
                "structure reads; hidden by walls as the guide is.")
                .define("guide_wireframe", true);
        GUIDE_WIREFRAME_EDGES = b.comment("Which of the guide's edges the wireframe draws (since 0.16.2): all (every edge, its far side",
                "through its near side too) or near (the default since 0.17.0: only the edges on the side facing you, the far ones hidden by the guide itself).")
                .define("guide_wireframe_edges", WIREFRAME_EDGES_WORDS[1], v -> isWord(v, WIREFRAME_EDGES_WORDS));
        CHIP_OUTLINE = b.comment("How the cells a chip would take are outlined, through wood and blocks: cube (one box round the chip's cube,",
                "the default), cells (a box round every cell it takes) or both (the cube bright, its cells faint).")
                .define("chip_outline", CHIP_OUTLINE_WORDS[0], v -> isWord(v, CHIP_OUTLINE_WORDS));
        b.pop();
        SPEC = b.build();
    }

    /** Whether a value is one of the words; false for anything else, null included (NeoForge asks a missing key's validator about null). */
    static boolean isWord(final Object value, final String[] words) {
        for (final String w : words) if (w.equals(value)) return true;
        return false;
    }

    private static volatile String bodyDraw = BODY_DRAW_WORDS[0];
    private static volatile String guideMode = GUIDE_MODE_WORDS[0];
    private static volatile String xrayLayer = XRAY_LAYER_WORDS[0];
    private static volatile float xrayAlpha = 0.25F;
    private static volatile boolean guideWireframe = true;
    private static volatile String wireframeEdges = WIREFRAME_EDGES_WORDS[1];
    private static volatile String chipOutline = CHIP_OUTLINE_WORDS[0];

    /** 0.13.0: true when bodies are kept on the graphics card ({@code body_draw = buffer}). */
    static boolean bodyBuffered() {
        return BODY_DRAW_WORDS[0].equals(bodyDraw);
    }

    /** 0.13.0: true when the guide is drawn in x-ray ({@code guide_mode = xray}), false for tint. */
    static boolean guideXray() {
        return GUIDE_MODE_WORDS[0].equals(guideMode);
    }

    /** 0.13.0: true when the x-ray guide is drawn through a target of its own ({@code xray_layer = target}). */
    static boolean xrayTarget() {
        return XRAY_LAYER_WORDS[0].equals(xrayLayer);
    }

    /** 0.13.0: the x-ray guide's alpha, 0.1 to 1. */
    static float xrayAlpha() {
        return xrayAlpha;
    }

    /** 0.16.1: {@code guide_wireframe}: whether the x-ray guide's edges are outlined. */
    static boolean guideWireframe() {
        return guideWireframe;
    }

    /** 0.16.2: true when the guide's wireframe draws only its near edges ({@code guide_wireframe_edges = near}). */
    static boolean wireframeNearOnly() {
        return WIREFRAME_EDGES_WORDS[1].equals(wireframeEdges);
    }

    /** 0.13.0: {@code chip_outline}: cube, cells or both. */
    static String chipOutline() {
        return chipOutline;
    }

    /**
     * Sets one of the 0.13.0 settings from {@code /heddle look} and saves the file; false for an unknown setting or value.
     * The game's own file watcher is not waited for: the value applies at the next frame.
     */
    static boolean setCarving(final String key, final String value) {
        switch (key) {
            case "body_draw" -> {
                if (!isWord(value, BODY_DRAW_WORDS)) return false;
                BODY_DRAW.set(value);
                BODY_DRAW.save();
            }
            case "guide_mode" -> {
                if (!isWord(value, GUIDE_MODE_WORDS)) return false;
                GUIDE_MODE.set(value);
                GUIDE_MODE.save();
            }
            case "xray_layer" -> {
                if (!isWord(value, XRAY_LAYER_WORDS)) return false;
                XRAY_LAYER.set(value);
                XRAY_LAYER.save();
            }
            case "chip_outline" -> {
                if (!isWord(value, CHIP_OUTLINE_WORDS)) return false;
                CHIP_OUTLINE.set(value);
                CHIP_OUTLINE.save();
            }
            case "guide_wireframe" -> {
                if (!"on".equals(value) && !"off".equals(value)) return false;
                GUIDE_WIREFRAME.set("on".equals(value));
                GUIDE_WIREFRAME.save();
            }
            case "guide_wireframe_edges" -> {
                if (!isWord(value, WIREFRAME_EDGES_WORDS)) return false;
                GUIDE_WIREFRAME_EDGES.set(value);
                GUIDE_WIREFRAME_EDGES.save();
            }
            case "xray_alpha" -> {
                final double a;
                try {
                    a = Double.parseDouble(value);
                } catch (final NumberFormatException e) {
                    return false;
                }
                if (!(a >= 0.1 && a <= 1.0)) return false;
                XRAY_ALPHA.set(a);
                XRAY_ALPHA.save();
            }
            default -> {
                return false;
            }
        }
        refresh();
        return true;
    }

    private static volatile float cueOpacity = 1.0F;
    private static volatile CueService.DrawPath cueDraw = CueService.DrawPath.of(CUE_DRAW_DEFAULT);
    private static volatile int hudOffset = -12;
    private static volatile float hudScale = 1.0F;
    private static volatile boolean hudHidden;
    private static volatile int drawingDistance = 32;
    private static volatile boolean drawingDarken = true;
    private static volatile boolean timingReadout;
    private static volatile long cueLeadNanos;
    private static volatile long soundLeadNanos;
    private static volatile boolean soundOnFrame = true;
    private static volatile long judgeCentreNanos;
    private static volatile boolean photonTint = true;
    private static volatile boolean photonBeam = true;
    private static volatile boolean outlineThrough = true;
    private static volatile int effectSprites = 4000;
    private static volatile boolean liveEffects;
    private static volatile java.util.List<String> liveEffectFolders = java.util.List.of("kubejs/assets");

    private ClientConfig() {
    }

    /** 0.12.0: whether outlines asked to be seen through everything are drawn so (true by default). */
    static boolean outlineThrough() {
        return outlineThrough;
    }

    /** 0.11.0: Photon's colour; on by default since 0.13.0 ({@code photon_colour}). */
    static boolean photonTint() {
        return photonTint;
    }

    /** 0.11.0: Photon's beam built in code; on by default since 0.13.0 ({@code photon_beams}). */
    static boolean photonBeam() {
        return photonBeam;
    }

    /** 0.26.0: how many sprites the layered effects may show together. */
    static int effectSprites() {
        return effectSprites;
    }

    /** 0.26.0: whether effect files are read live from the start. */
    static boolean liveEffects() {
        return liveEffects;
    }

    /** 0.26.0: the assets folders read live, from the game folder. */
    static java.util.List<String> liveEffectFolders() {
        return liveEffectFolders;
    }

    /** B-138's calibration: sets sound_lead_ms and saves the client settings file. */
    static void setSoundLeadMs(final int ms) {
        SOUND_LEAD_MS.set(ms);
        SOUND_LEAD_MS.save();
        refresh();
    }

    /** B-138's calibration: sets cue_lead_ms and saves the client settings file. */
    static void setCueLeadMs(final int ms) {
        CUE_LEAD_MS.set(ms);
        CUE_LEAD_MS.save();
        refresh();
    }

    /** B-138: the timing readout's switch (also tells the server in the same game to echo its hits). */
    public static boolean timingReadout() {
        return timingReadout;
    }

    /** B-138: how much earlier the cue is drawn than the beat, in nanoseconds. */
    public static long cueLeadNanos() {
        return cueLeadNanos;
    }

    /** B-138: how much earlier the beat's sound plays than the beat, in nanoseconds. */
    public static long soundLeadNanos() {
        return soundLeadNanos;
    }

    /** B-138: the beat's sound from the frame, not the tick. */
    public static boolean soundOnFrame() {
        return soundOnFrame;
    }

    /** B-138: how far after the beat the judged window is centred, in nanoseconds. */
    public static long judgeCentreNanos() {
        return judgeCentreNanos;
    }

    /** Reads the file's values (on load and on reload). */
    static void refresh() {
        cueOpacity = (float) (double) CUE_OPACITY.get();
        cueDraw = CueService.DrawPath.of(CUE_DRAW.get());
        hudOffset = HUD_OFFSET.get();
        hudScale = (float) (double) HUD_SCALE.get();
        hudHidden = HIDE_HUD.get();
        timingReadout = TIMING_READOUT.get();
        cueLeadNanos = CUE_LEAD_MS.get() * 1_000_000L;
        soundLeadNanos = SOUND_LEAD_MS.get() * 1_000_000L;
        soundOnFrame = SOUND_ON_FRAME.get();
        judgeCentreNanos = JUDGE_CENTRE_MS.get() * 1_000_000L;
        dev.acemagex.heddle.timed.TimingEcho.clientWants(timingReadout);
        drawingDistance = DRAWING_DISTANCE.get();
        drawingDarken = DRAWING_DARKEN_WORDS[0].equals(DRAWING_DARKEN.get());
        photonTint = PHOTON_TINT.get();
        photonBeam = PHOTON_BEAM.get();
        outlineThrough = OUTLINE_THROUGH.get();
        effectSprites = EFFECT_SPRITES.get();
        liveEffects = LIVE_EFFECTS.get();
        liveEffectFolders = java.util.List.copyOf(LIVE_EFFECT_FOLDERS.get());
        bodyDraw = BODY_DRAW.get();
        guideMode = GUIDE_MODE.get();
        xrayLayer = XRAY_LAYER.get();
        xrayAlpha = (float) (double) XRAY_ALPHA.get();
        guideWireframe = GUIDE_WIREFRAME.get();
        wireframeEdges = GUIDE_WIREFRAME_EDGES.get();
        chipOutline = CHIP_OUTLINE.get();
    }

    /** How far drawings on surfaces are drawn, in blocks (since 0.10.0). */
    static int drawingDistance() {
        return drawingDistance;
    }

    /** 0.19.0: true when darkened drawings multiply the surface ({@code drawing_darken = multiply}), false for a tint. */
    static boolean drawingDarken() {
        return drawingDarken;
    }

    /** The cue opacity setting, 0 to 1. */
    public static float cueOpacity() {
        return cueOpacity;
    }

    /** Whether a value is one of {@code cue_draw}'s words; false for anything else, null included. */
    static boolean isCueDrawWord(final Object value) {
        return CueService.DrawPath.SHARED.word.equals(value) || CueService.DrawPath.OWN.word.equals(value);
    }

    /** The cue draw path setting, {@code cue_draw} (since 0.7.2; see CueService's class comment). */
    static CueService.DrawPath cueDraw() {
        return cueDraw;
    }

    /** GUI pixels from the crosshair to the HUD row's top; negative, from the row's bottom up to the crosshair. */
    public static int hudOffset() {
        return hudOffset;
    }

    public static float hudScale() {
        return hudScale;
    }

    public static boolean hudHidden() {
        return hudHidden;
    }
}
