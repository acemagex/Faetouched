package dev.acemagex.heddle.effect;

import dev.acemagex.heddle.effect.Reading.Refused;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * A colour in a spell file that names the cast's gem or wood in place of a fixed one:
 * {@code {type: "spell_colour", data: {of: "gem", white: 0.5, fade: 0, glow: 2}}}. Before Photon reads the effect, a gradient of
 * Photon's own is put in its place, so what plays holds no element of ours. Pure. Internal.
 */
public final class SpellColour {

    private static final String KIND = "spell_colour";
    private static final int WHITE = 0xFFFFFF;

    /** A colour at one end of a life. A part above 1 blooms. */
    public record End(float red, float green, float blue, float opacity) { }

    /** Writes a gradient from one colour to another as Photon saves one. */
    @FunctionalInterface
    public interface Gradient {
        CompoundTag of(End start, End end);
    }

    private SpellColour() {
    }

    static boolean is(final Tag tag) {
        return tag instanceof final CompoundTag c && KIND.equals(c.getString("type"));
    }

    static void check(final CompoundTag tag, final String where) {
        final String of = tag.getCompound("data").getString("of");
        if (!of.equals("gem") && !of.equals("wood")) throw new Refused("a Spell colour of " + where + " is of \"" + of + "\", and not of the gem or the wood");
    }

    /**
     * Puts a cast's colours in place of every spell colour below {@code tag}.
     *
     * @param gem  the gem's colour; 0 for none, which is white
     * @param wood the wood's; 0 for none, which is the gem's
     * @return how many there were
     */
    public static int bind(final Tag tag, final int gem, final int wood, final Gradient gradient) {
        int n = 0;
        if (tag instanceof final CompoundTag c) {
            for (final String key : List.copyOf(c.getAllKeys())) {
                final Tag v = c.get(key);
                if (is(v)) {
                    c.put(key, bound(((CompoundTag) v).getCompound("data"), gem, wood, gradient));
                    n++;
                } else n += bind(v, gem, wood, gradient);
            }
        } else if (tag instanceof final ListTag l) {
            for (int i = 0; i < l.size(); i++) {
                if (is(l.get(i))) {
                    l.set(i, bound(l.getCompound(i).getCompound("data"), gem, wood, gradient));
                    n++;
                } else n += bind(l.get(i), gem, wood, gradient);
            }
        }
        return n;
    }

    private static Tag bound(final CompoundTag data, final int gem, final int wood, final Gradient gradient) {
        final int g = gem == 0 ? WHITE : gem & WHITE;
        final int colour = data.getString("of").equals("wood") && wood != 0 ? wood & WHITE : g;
        final float glow = data.contains("glow") ? data.getFloat("glow") : 1;
        return gradient.of(end(colour, data.getFloat("white"), glow, 1), end(colour, 0, glow, data.contains("fade") ? data.getFloat("fade") : 1));
    }

    private static End end(final int rgb, final float white, final float glow, final float opacity) {
        return new End(part(rgb >> 16, white) * glow, part(rgb >> 8, white) * glow, part(rgb, white) * glow, opacity);
    }

    private static float part(final int bits, final float white) {
        final float v = (bits & 0xFF) / 255F;
        return v + (1 - v) * white;
    }
}
