package dev.acemagex.qualia.look;

import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.effect.EffectFile;
import dev.acemagex.qualia.effect.EffectPlan;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.Values;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * What the look files say for one entity, and the decisions the client's hooks make, as pure functions
 * (suite/qualia/docs/look-tints.md). Internal.
 */
public final class LookPlan {

    /** No tint wanted. */
    public static final int NO_TINT = -1;

    private LookPlan() {
    }

    /**
     * The texture mode that won (the first {@code colourise} or {@code hue_shift} entry that holds).
     *
     * @param arg the colour for {@code colourise}, the degrees for {@code hue_shift}
     * @param standIn the multiply drawn when the texture is not recoloured (0xRRGGBB), or {@link #NO_TINT} for none
     */
    public record Texture(Recolour.Mode mode, int arg, int standIn) {
    }

    /** What the colour route (the tint's wrap) multiplies the colour the model is passed by (0xRRGGBB). */
    public record Multiply(int rgb) {
    }

    /**
     * What applies to one entity.
     *
     * @param tint the multiply tints that hold, multiplied (0xRRGGBB), or {@link #NO_TINT}
     * @param glow the first glow entry that holds
     * @param name the first name entry that holds
     * @param texture the first texture mode that holds
     */
    public record Plan(int tint, List<LookFile.Overlay> overlays, Optional<LookFile.Glow> glow, List<EffectFile.ParticleEntry> particles,
            Optional<LookFile.Name> name, Optional<Texture> texture) {
        public static final Plan EMPTY = new Plan(NO_TINT, List.of(), Optional.empty(), List.of(), Optional.empty(), Optional.empty());

        public Plan {
            overlays = List.copyOf(overlays);
            particles = List.copyOf(particles);
        }

        /** Whether a multiply entry holds. */
        public boolean tintWanted() {
            return tint != NO_TINT;
        }

        /**
         * What the colour route multiplies, given whether the texture was recoloured (suite/qualia/docs/look-tints.md): nothing
         * when it was (the texture holds the texture mode and the multiply alike, so a mob is never tinted twice);
         * otherwise the multiply entries that hold and a texture mode's stand-in, multiplied; null when nothing is.
         */
        @Nullable
        public Multiply multiply(final boolean recoloured) {
            if (recoloured) return null;
            int rgb = tint;
            if (texture.isPresent() && texture.get().standIn() != NO_TINT) {
                rgb = rgb == NO_TINT ? texture.get().standIn() : multiplyRgb(rgb, texture.get().standIn());
            }
            return rgb == NO_TINT ? null : new Multiply(rgb);
        }

        /**
         * The one recoloured texture this plan asks of {@code source} (suite/qualia/docs/look-tints.md): the winning texture
         * mode with its argument, then the combined multiply; null when neither holds.
         */
        @Nullable
        public RecolourKey key(final ResourceLocation source) {
            if (texture.isEmpty() && tint == NO_TINT) return null;
            return texture.isPresent() ? new RecolourKey(source, texture.get().mode(), texture.get().arg(), tint) : RecolourKey.multiply(source, tint);
        }

        public boolean isEmpty() {
            return !tintWanted() && texture.isEmpty() && overlays.isEmpty() && glow.isEmpty() && particles.isEmpty() && name.isEmpty();
        }
    }

    /**
     * The plan for an entity: every file that names its type (in file ID order), each entry tested on the entity's value
     * of the file's quale. With no {@code when}, an entry holds while the entity stores a value (8a's rule).
     *
     * @param values the entity's values, or null for none
     */
    public static Plan plan(final List<LookFile> files, final Function<ResourceLocation, Optional<Quale>> qualia, @Nullable final QualiaValues values) {
        if (files.isEmpty()) return Plan.EMPTY;
        int tint = NO_TINT;
        final List<LookFile.Overlay> overlays = new ArrayList<>();
        LookFile.Glow glow = null;
        final List<EffectFile.ParticleEntry> particles = new ArrayList<>();
        LookFile.Name name = null;
        Texture texture = null;
        for (final LookFile f : files) {
            final Optional<Quale> q = qualia.apply(f.quale());
            if (q.isEmpty()) continue;
            final boolean stored = Values.isStored(values, q.get());
            final int value = Values.read(values, q.get());
            for (final LookFile.Tint t : f.tints()) {
                if (!EffectPlan.applies(t.when(), stored, value)) continue;
                if (t.mode().texture()) {
                    // the first texture mode that holds wins, in file then entry order
                    if (texture == null) texture = new Texture(t.mode(), t.arg(), t.rgb() == LookFile.NO_COLOUR ? NO_TINT : t.rgb());
                    continue;
                }
                tint = tint == NO_TINT ? t.rgb() : multiplyRgb(tint, t.rgb());
            }
            for (final LookFile.Overlay o : f.overlays()) if (EffectPlan.applies(o.when(), stored, value)) overlays.add(o);
            if (glow == null) for (final LookFile.Glow g : f.glows()) if (EffectPlan.applies(g.when(), stored, value)) {
                glow = g;
                break;
            }
            for (final EffectFile.ParticleEntry p : f.particles()) if (EffectPlan.applies(p.when(), stored, value)) particles.add(p);
            if (name == null) for (final LookFile.Name n : f.names()) if (EffectPlan.applies(n.when(), stored, value)) {
                name = n;
                break;
            }
        }
        return new Plan(tint, overlays, Optional.ofNullable(glow), particles, Optional.ofNullable(name), Optional.ofNullable(texture));
    }

    /** In the glow snapshot: a glow entry holds and gives no colour, so the outline keeps the game's (the team's, or white). */
    public static final int NO_COLOUR = -1;

    /**
     * The first glow entry that holds across the files, as the plan finds it but with nothing else worked out: its colour,
     * {@link #NO_COLOUR} when it gives none, or null when no glow entry holds.
     */
    @Nullable
    public static Integer glow(final List<LookFile> files, final Function<ResourceLocation, Optional<Quale>> qualia, @Nullable final QualiaValues values) {
        for (final LookFile f : files) {
            if (f.glows().isEmpty()) continue;
            final Optional<Quale> q = qualia.apply(f.quale());
            if (q.isEmpty()) continue;
            final boolean stored = Values.isStored(values, q.get());
            final int value = Values.read(values, q.get());
            for (final LookFile.Glow g : f.glows()) if (EffectPlan.applies(g.when(), stored, value)) return g.rgb().orElse(NO_COLOUR);
        }
        return null;
    }

    /**
     * The texture of the first fleece entry that holds across the files, or null when none does: asked while a sheep's wool
     * is drawn, so nothing else is worked out and no list is made.
     */
    @Nullable
    public static ResourceLocation fleece(final List<LookFile> files, final Function<ResourceLocation, Optional<Quale>> qualia, @Nullable final QualiaValues values) {
        for (final LookFile f : files) {
            if (f.fleeces().isEmpty()) continue;
            final Optional<Quale> q = qualia.apply(f.quale());
            if (q.isEmpty()) continue;
            final boolean stored = Values.isStored(values, q.get());
            final int value = Values.read(values, q.get());
            for (final LookFile.Fleece w : f.fleeces()) if (EffectPlan.applies(w.when(), stored, value)) return w.texture();
        }
        return null;
    }

    /**
     * The glow snapshot: for each entity a glow entry holds for, its id and colour ({@link #NO_COLOUR} for
     * none). Built on the render thread each client tick and published whole; the result is immutable, so the glow hooks
     * read it from any thread.
     */
    public static <E> Map<Integer, Integer> glowSnapshot(final Iterable<E> entities, final ToIntFunction<E> id, final Function<E, List<LookFile>> files,
            final Function<E, QualiaValues> values, final Function<ResourceLocation, Optional<Quale>> qualia) {
        final Map<Integer, Integer> out = new HashMap<>();
        for (final E e : entities) {
            final List<LookFile> fs = files.apply(e);
            if (fs.isEmpty()) continue;
            final Integer c = glow(fs, qualia, values.apply(e));
            if (c != null) out.put(id.applyAsInt(e), c);
        }
        return Map.copyOf(out);
    }

    // ---- colour arithmetic (the colour route's and the texture route's multiply, tested here)

    /** One channel (0 to 255) multiplied by another, rounded: exactly round(a * b / 255), half up, for every pair. */
    public static int multiplyChannel(final int a, final int b) {
        return (a * b + 127) / 255;
    }

    /** Two 0xRRGGBB colours multiplied channel by channel. */
    public static int multiplyRgb(final int a, final int b) {
        return multiplyChannel((a >> 16) & 0xFF, (b >> 16) & 0xFF) << 16 | multiplyChannel((a >> 8) & 0xFF, (b >> 8) & 0xFF) << 8 | multiplyChannel(a & 0xFF, b & 0xFF);
    }

    /** An 0xAARRGGBB colour (the model's colour argument) tinted by 0xRRGGBB, keeping its alpha (a see-through mob stays see-through). */
    public static int tintArgb(final int argb, final int rgb) {
        return argb & 0xFF000000 | multiplyRgb(argb & 0xFFFFFF, rgb);
    }

    // ---- decisions

    /**
     * Whether the swap asks for a recoloured texture (suite/qualia/docs/look-tints.md): a multiply or a texture mode holds,
     * the {@code tint} switch is on (it covers every mode), and the {@code recolour} switch is on.
     */
    public static boolean recolours(final Plan plan, final boolean tint, final boolean recolourSetting) {
        return (plan.texture().isPresent() || plan.tintWanted()) && tint && recolourSetting;
    }

    /**
     * Whether a name entry's text goes on the tag: never on a mob a player named; only where vanilla's own
     * checks pass (visibility, team, hidden HUD, camera, rider, distance); then while looked at, or always.
     */
    public static boolean nameShows(final LookFile.Name name, final boolean vanillaChecksPass, final boolean hasCustomName, final boolean lookedAt) {
        if (hasCustomName || !vanillaChecksPass) return false;
        return name.show() == LookFile.Show.ALWAYS || lookedAt;
    }
}
