package dev.acemagex.qualia.look;

import dev.acemagex.qualia.effect.EffectFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * One look file ({@code assets/<namespace>/qualia/look/<path>.json}, suite/qualia/docs/look-tints.md): how one quale looks
 * on the mobs it names. Read by {@link LookReader} once the client's definitions are known; immutable. Internal.
 *
 * @param id the file's ID (its namespace and path), which orders files that name the same mob
 * @param quale the quale every entry's {@code when} tests
 * @param types entity type IDs named
 * @param tags entity type tags named (without the {@code #})
 */
public record LookFile(ResourceLocation id, ResourceLocation quale, Set<ResourceLocation> types, Set<ResourceLocation> tags, List<Tint> tints,
        List<Overlay> overlays, List<Glow> glows, List<EffectFile.ParticleEntry> particles, List<Name> names, List<Fleece> fleeces) {

    public LookFile {
        types = Set.copyOf(types);
        tags = Set.copyOf(tags);
        tints = List.copyOf(tints);
        overlays = List.copyOf(overlays);
        glows = List.copyOf(glows);
        particles = List.copyOf(particles);
        names = List.copyOf(names);
        fleeces = List.copyOf(fleeces);
    }

    /** This file without the fleece entries whose texture isn't there; each such texture is handed to {@code missing}. */
    public LookFile withFleecesThatExist(final Predicate<ResourceLocation> exists, final Consumer<ResourceLocation> missing) {
        final List<Fleece> kept = new ArrayList<>();
        for (final Fleece f : fleeces) {
            if (f.texture().isEmpty() || exists.test(f.texture().get())) kept.add(f);
            else missing.accept(f.texture().get());
        }
        return kept.size() == fleeces.size() ? this : new LookFile(id, quale, types, tags, tints, overlays, glows, particles, names, kept);
    }

    /** How an overlay is drawn: hard edges, soft, or full-bright. */
    public enum Render {
        CUTOUT("cutout"), TRANSLUCENT("translucent"), EMISSIVE("emissive");

        public final String id;

        Render(final String id) {
            this.id = id;
        }
    }

    /** When a name shows: while the crosshair is on the mob, or whenever it is drawn. */
    public enum Show {
        LOOKED_AT("looked_at"), ALWAYS("always");

        public final String id;

        Show(final String id) {
            this.id = id;
        }
    }

    /** A tint entry's {@code colour} left out (a {@code hue_shift} with no stand-in). */
    public static final int NO_COLOUR = -1;

    /**
     * A tint entry (suite/qualia/docs/look-tints.md): with {@code mode} {@code multiply} the mob's texture
     * multiplied by {@code rgb}, by whichever route Qualia can use (0.7.0: a multiplied copy of the texture first, the
     * colour the model is passed where none can be made); with a texture mode a recoloured copy of the texture,
     * {@code rgb} then being {@code colourise}'s colour or a {@code hue_shift}'s stand-in ({@link #NO_COLOUR} for none).
     *
     * @param rgb 0xRRGGBB, or {@link #NO_COLOUR}
     * @param degrees a {@code hue_shift}'s degrees, 0 to 359; 0 otherwise
     */
    public record Tint(Optional<EffectFile.When> when, int rgb, Recolour.Mode mode, int degrees) {

        /** A multiply entry. */
        public Tint(final Optional<EffectFile.When> when, final int rgb) {
            this(when, rgb, Recolour.Mode.MULTIPLY, 0);
        }

        /** The texture mode's argument: the colour for {@code colourise}, the degrees for {@code hue_shift}. */
        public int arg() {
            return mode == Recolour.Mode.HUE_SHIFT ? degrees : rgb;
        }
    }

    /** An overlay entry: a texture drawn over the model. */
    public record Overlay(Optional<EffectFile.When> when, ResourceLocation texture, Render render) {
    }

    /** A glow entry: the outline drawn, in {@code rgb} when given. */
    public record Glow(Optional<EffectFile.When> when, OptionalInt rgb) {
    }

    /** A name entry: the name tag's text. */
    public record Name(Optional<EffectFile.When> when, Component text, Show show) {
    }

    /**
     * A fleece entry (0.13.0): what a sheep's wool is drawn with in place of the game's own texture, if anything; how its
     * one colour is shifted, and how many pixels further than the game's the wool stands out (both 0.13.1).
     */
    public record Fleece(Optional<EffectFile.When> when, Optional<ResourceLocation> texture, FleeceColour colour, float thicker) {
        /** The most a file may ask for, in pixels. */
        public static final float MOST_THICKER = 2;
    }
}
