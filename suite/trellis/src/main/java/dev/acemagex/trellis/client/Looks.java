package dev.acemagex.trellis.client;

import dev.acemagex.trellis.Trellis;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Which model files a plant or a weed is drawn with, from its data's {@code model} name and what stands in the block
 * state. A species' own files are {@code assets/<namespace>/models/trellis/plant/<model>_<stage>.json} for the stages 0
 * to 3 and, if it has one, {@code <model>_dry.json}; a weed's are {@code models/trellis/weed/<model>_<health>.json} for
 * the hits it still wants, or one {@code <model>.json} for all. Where a file is missing a placeholder of Trellis's own
 * stands in, coloured and shaped by the kind, so a pack can be played before any of them is drawn.
 */
final class Looks {

    static final String FOLDER = "trellis";
    /** The placeholder plants' heads: the shape tells two species apart where their colours do not. */
    static final List<String> HEADS = List.of("bell", "spike", "cap", "buds");
    private static final double GOLDEN = 0.6180339887498949;
    private static final int WITHERED = 0x8A6B3C;

    private Looks() {
    }

    /**
     * One model to draw. {@code placeholder}: Trellis's own, its tint 0 and 1 coloured by {@code tint}; {@code withered}:
     * browned and drooping, for a dry plant with no look of its own for that. {@code leaf} and {@code head} are RGB.
     */
    record Look(ResourceLocation model, boolean placeholder, boolean withered, int leaf, int head) {
    }

    /** What a plant's block state says that changes how it looks. */
    record Plant(int stage, boolean dry, boolean pollinating, boolean enchanted, boolean defended, boolean magical) {
    }

    /** {@code place}: where the species comes in the list of all, or -1 for one that is not known. */
    static List<Look> plant(final Predicate<ResourceLocation> has, final String id, final String model, final int place, final Plant p) {
        final List<Look> out = new ArrayList<>();
        out.add(body(has, id, model, place, p.stage(), p.dry()));
        if (p.enchanted()) out.add(mark("enchanted"));
        if (p.defended()) out.add(mark("defended"));
        if (p.pollinating()) out.add(mark("pollinating"));
        if (p.magical()) out.add(mark("magical"));
        return out;
    }

    private static Look body(final Predicate<ResourceLocation> has, final String id, final String model, final int place, final int stage, final boolean dry) {
        final ResourceLocation own = file("plant", id, model, "_" + stage);
        if (own != null && has.test(own)) {
            final ResourceLocation drawn = dry ? file("plant", id, model, "_dry") : null;
            return drawn != null && has.test(drawn) ? new Look(drawn, false, false, -1, -1) : new Look(own, false, dry, -1, -1);
        }
        final String name = stage < 2 ? "stage_" + stage : HEADS.get(shape(place)) + "_" + stage;
        return new Look(Trellis.id(FOLDER + "/plant/placeholder/" + name), true, dry, leaf(place), head(place));
    }

    /** Which of {@link #HEADS} a species has. */
    static int shape(final int place) {
        return Math.floorMod(place, HEADS.size());
    }

    static Look weed(final Predicate<ResourceLocation> has, final String id, final String model, final int place, final int health) {
        for (final String end : List.of("_" + health, "")) {
            final ResourceLocation own = file("weed", id, model, end);
            if (own != null && has.test(own)) return new Look(own, false, false, -1, -1);
        }
        return new Look(Trellis.id(FOLDER + "/weed/placeholder/health_" + health), true, false, 0x5F6B2E, alone(place));
    }

    private static Look mark(final String name) {
        return new Look(Trellis.id(FOLDER + "/mark/" + name), false, false, -1, -1);
    }

    private static ResourceLocation file(final String folder, final String id, final String model, final String end) {
        return named(id, model, FOLDER + "/" + folder + "/", end);
    }

    /**
     * A kind's own file by its model's name, or by the kind's ID where its data names none; the namespace is the kind's
     * unless the name gives one. Null where the kind is not known, or the name is no path.
     */
    static ResourceLocation named(final String id, final String model, final String before, final String after) {
        final String name = model.isEmpty() ? id : model;
        if (name.isEmpty()) return null;
        final int colon = name.indexOf(':');
        final String namespace = colon >= 0 ? name.substring(0, colon) : id.substring(0, Math.max(0, id.indexOf(':')));
        return ResourceLocation.tryBuild(namespace, before + name.substring(colon + 1) + after);
    }

    // ---- the placeholders' colours -------------------------------------------------------------------------------

    /** Greens from yellowish to bluish. */
    static int leaf(final int place) {
        return place < 0 ? 0x808080 : rgb(0.22 + 0.2 * frac(place * GOLDEN), 0.65, 0.8);
    }

    /** Eight colours an eighth of the wheel apart among the species of one shape, then the eight between them, so 32 species are told apart. */
    static int head(final int place) {
        return place < 0 ? 0xB0B0B0 : rgb(frac(0.02 + place / HEADS.size() * 0.375 + place / (8 * HEADS.size()) / 16.0 + place % HEADS.size() * 0.13), 0.7, 1);
    }

    /** For kinds that all have one shape: eighths of the wheel, then those between them. */
    static int alone(final int place) {
        return place < 0 ? 0xB0B0B0 : rgb(frac(0.02 + place * 0.375 + place / 8 / 16.0), 0.7, 1);
    }

    /** What a colour is on a dry plant. */
    static int withered(final int rgb) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) out |= ((rgb >> shift & 0xFF) + 3 * (WITHERED >> shift & 0xFF)) / 4 << shift;
        return out;
    }

    private static double frac(final double v) {
        return v - Math.floor(v);
    }

    private static int rgb(final double hue, final double saturation, final double value) {
        int out = 0;
        for (int k = 0; k < 3; k++) {
            // the usual hue wheel: red, green and blue a third of a turn apart
            final double away = Math.abs(frac(hue + (3 - k) / 3.0) * 6 - 3) - 1;
            final double channel = value * (1 - saturation * (1 - Math.min(1, Math.max(0, away))));
            out = out << 8 | (int) Math.round(channel * 255);
        }
        return out;
    }
}
