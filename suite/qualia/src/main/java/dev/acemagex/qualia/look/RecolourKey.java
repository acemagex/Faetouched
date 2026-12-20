package dev.acemagex.qualia.look;

import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/**
 * What a recoloured texture is made from (api-sketch-0.6.md section 18 e, api-sketch-0.7.md section 4): the source
 * texture, a texture mode with its argument or none, and a multiply colour or none. Its location is named by the key, so
 * a texture dropped and made again gets the same location, and the render types the game remembers by location for the
 * rest of its run grow only with the distinct keys. Internal.
 *
 * @param mode {@code colourise}, {@code hue_shift}, or {@link Recolour.Mode#MULTIPLY} for no texture mode
 * @param arg the colour (0xRRGGBB) for {@code colourise}, the degrees (0 to 359) for {@code hue_shift}; 0 for none
 * @param multiply the multiply colour (0xRRGGBB), or {@link LookPlan#NO_TINT} for none
 */
public record RecolourKey(ResourceLocation source, Recolour.Mode mode, int arg, int multiply) {

    public RecolourKey {
        if (!mode.texture() && multiply == LookPlan.NO_TINT) throw new IllegalArgumentException("a key recolours by a texture mode, a multiply or both");
        if (!mode.texture()) arg = 0;
    }

    /** A texture mode alone. */
    public RecolourKey(final ResourceLocation source, final Recolour.Mode mode, final int arg) {
        this(source, mode, arg, LookPlan.NO_TINT);
    }

    /** A multiply alone. */
    public static RecolourKey multiply(final ResourceLocation source, final int rgb) {
        return new RecolourKey(source, Recolour.Mode.MULTIPLY, 0, rgb);
    }

    /**
     * {@code qualia:recoloured/multiply/<rrggbb>/<ns>/<path>} for a multiply alone; {@code qualia:recoloured/<mode>/<arg>/
     * <ns>/<path>} for a texture mode alone; {@code qualia:recoloured/<mode>/<arg>/m<rrggbb>/<ns>/<path>} for both.
     */
    public ResourceLocation location() {
        final String m = String.format(Locale.ROOT, "%06x", multiply & 0xFFFFFF);
        final String head;
        if (!mode.texture()) head = "multiply/" + m;
        else head = mode.id + "/" + argText() + (multiply == LookPlan.NO_TINT ? "" : "/m" + m);
        return ResourceLocation.fromNamespaceAndPath("qualia", "recoloured/" + head + "/" + source.getNamespace() + "/" + source.getPath());
    }

    private String argText() {
        return mode == Recolour.Mode.COLOURISE ? String.format(Locale.ROOT, "%06x", arg & 0xFFFFFF) : Integer.toString(arg);
    }

    /** As {@code /qualia look} writes it: {@code multiply #E040C0}, {@code colourise #3A7BD5}, {@code hue_shift 190 + multiply #E040C0}. */
    public String describe() {
        final String m = "multiply" + String.format(Locale.ROOT, " #%06X", multiply & 0xFFFFFF);
        if (!mode.texture()) return m;
        final String t = mode == Recolour.Mode.COLOURISE ? mode.id + String.format(Locale.ROOT, " #%06X", arg & 0xFFFFFF) : mode.id + " " + arg;
        return multiply == LookPlan.NO_TINT ? t : t + " + " + m;
    }
}
