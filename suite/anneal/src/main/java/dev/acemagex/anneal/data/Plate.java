package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.stint.api.marks.MarkPlan;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * A work file's {@code plate} (docs/plates.md): the piece is a sheet, hammered mark by mark over a stake on the anvil, and seen to
 * bend. Without one a piece is a bar, which takes its blows anywhere.
 *
 * @param plan  its form and its marks
 * @param stake what stands on the anvil under it
 */
public record Plate(MarkPlan plan, Stake stake, Textures textures) {

    /**
     * @param height how high its head stands over the anvil's face, in blocks: there the sheet's middle rests
     * @param model  a model under {@code models/heddle_prop/}; empty for none
     */
    public record Stake(double height, Optional<ResourceLocation> model) {

        /** How far from its middle a stake's head may reach, corners and all, in blocks. */
        public static final double HEAD = 0.16;

        /**
         * How much lower it is drawn under this sheet, in blocks: as the metal over its head comes down, by its bow or a dent, the
         * stake goes into the anvil, or it would stick out through the sheet.
         */
        public double sink(final Sheet sheet) {
            // one square more: a square's face lies between its corners
            final double far = HEAD + Math.max(sheet.bounds().getXsize() / sheet.across(), sheet.bounds().getZsize() / sheet.along());
            double low = 0;
            for (int j = 0; j <= sheet.along(); j++) {
                for (int i = 0; i <= sheet.across(); i++) {
                    if (sheet.point(i, j).horizontalDistance() <= far) low = Math.min(low, sheet.point(i, j).y);
                }
            }
            return Math.min(height, -low);
        }
    }

    /** Pictures under {@code textures/block/}: the bare metal, a ring about a mark, a dent, and an arrow that points right. */
    public record Textures(ResourceLocation metal, ResourceLocation ring, ResourceLocation dent, ResourceLocation arrow) { }

    /** Two numbers, across and along. */
    private record Two(double x, double z) {
        static Codec<Two> codec(final double min, final double max) {
            return Strict.number(min, max).listOf(2, 2).xmap(l -> new Two(l.get(0), l.get(1)), t -> List.of(t.x(), t.z()));
        }
    }

    /** What the plan itself refuses is said as any other fault of the file. */
    private static <T> DataResult<T> made(final Supplier<T> what) {
        try {
            return DataResult.success(what.get());
        } catch (final IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    private record RawForm(double width, double length, double round, double thick, Two bow) { }

    private static final Codec<MarkPlan.Form> FORM = Strict.object(RecordCodecBuilder.<RawForm>create(i -> i.group(
            Strict.number(0.1, 1).fieldOf("width").forGetter(RawForm::width),
            Strict.number(0.1, 1).fieldOf("length").forGetter(RawForm::length),
            Strict.number(0, 1).optionalFieldOf("round", 0.0).forGetter(RawForm::round),
            Strict.number(0.001, 0.1).optionalFieldOf("thick", 0.02).forGetter(RawForm::thick),
            Two.codec(0, 0.6).fieldOf("bow").forGetter(RawForm::bow)
    ).apply(i, RawForm::new)), "width", "length", "round", "thick", "bow").comapFlatMap(
            r -> made(() -> new MarkPlan.Form(r.width(), r.length(), r.round(), r.thick(), r.bow().x(), r.bow().z())),
            f -> new RawForm(f.width(), f.length(), f.round(), f.thick(), new Two(f.bowX(), f.bowZ())));

    private static final Codec<MarkPlan.Mark> MARK = Strict.object(RecordCodecBuilder.<MarkPlan.Mark>create(i -> i.group(
            Two.codec(-0.5, 0.5).fieldOf("at").forGetter(m -> new Two(m.x(), m.z())),
            Strict.whole(1, 100).optionalFieldOf("hits", 1).forGetter(MarkPlan.Mark::hits)
    ).apply(i, (at, hits) -> new MarkPlan.Mark(at.x(), at.z(), hits))), "at", "hits");

    private static final MarkPlan.Dents USUAL = new MarkPlan.Dents(4, 1, 0.02);

    private static final Codec<MarkPlan.Dents> DENTS = Strict.object(RecordCodecBuilder.<MarkPlan.Dents>create(i -> i.group(
            Strict.whole(0, 16).optionalFieldOf("most", USUAL.most()).forGetter(MarkPlan.Dents::most),
            Strict.whole(1, 100).optionalFieldOf("hits", USUAL.hits()).forGetter(MarkPlan.Dents::hits),
            Strict.number(0, 0.1).optionalFieldOf("depth", USUAL.depth()).forGetter(MarkPlan.Dents::depth)
    ).apply(i, MarkPlan.Dents::new)), "most", "hits", "depth");

    private static final Codec<Stake> STAKE = Strict.object(RecordCodecBuilder.<Stake>create(i -> i.group(
            Strict.number(0, 0.8).fieldOf("height").forGetter(Stake::height),
            ResourceLocation.CODEC.validate(id -> id.getPath().startsWith("heddle_prop/") ? DataResult.success(id)
                    : DataResult.error(() -> id + " is no model of its own (write \"<namespace>:heddle_prop/<path>\")")).optionalFieldOf("model").forGetter(Stake::model)
    ).apply(i, Stake::new)), "height", "model");

    private static final Codec<Textures> TEXTURES = Strict.object(RecordCodecBuilder.<Textures>create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("metal").forGetter(Textures::metal),
            ResourceLocation.CODEC.fieldOf("ring").forGetter(Textures::ring),
            ResourceLocation.CODEC.fieldOf("dent").forGetter(Textures::dent),
            ResourceLocation.CODEC.fieldOf("arrow").forGetter(Textures::arrow)
    ).apply(i, Textures::new)), "metal", "ring", "dent", "arrow");

    private record Raw(MarkPlan.Form form, List<MarkPlan.Mark> marks, double reach, MarkPlan.Dents dents, Stake stake, Textures textures) { }

    static final Codec<Plate> CODEC = Strict.object(RecordCodecBuilder.<Raw>create(i -> i.group(
            FORM.fieldOf("form").forGetter(Raw::form),
            MARK.listOf(1, 32).fieldOf("marks").forGetter(Raw::marks),
            Strict.number(0.01, 0.5).fieldOf("reach").forGetter(Raw::reach),
            DENTS.optionalFieldOf("dents", USUAL).forGetter(Raw::dents),
            STAKE.fieldOf("stake").forGetter(Raw::stake),
            TEXTURES.fieldOf("textures").forGetter(Raw::textures)
    ).apply(i, Raw::new)), "form", "marks", "reach", "dents", "stake", "textures").comapFlatMap(
            r -> made(() -> new Plate(new MarkPlan(r.form(), r.marks(), r.reach(), r.dents()), r.stake(), r.textures())),
            p -> new Raw(p.plan().form(), p.plan().marks(), p.plan().reach(), p.plan().dents(), p.stake(), p.textures()));

    /** Why a work of so many blows, quenched or not, cannot be this plate; empty where it can. */
    static Optional<String> why(final Plate plate, final int blows, final boolean quenched) {
        if (quenched) return Optional.of("quench: a plate is done with its last mark, and takes no quench");
        return blows == plate.plan().blows() ? Optional.empty()
                : Optional.of("blows: " + blows + ", but the plate's marks take " + plate.plan().blows() + " together");
    }
}
