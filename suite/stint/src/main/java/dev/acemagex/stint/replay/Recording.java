package dev.acemagex.stint.replay;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.work.Workpiece;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;

/**
 * One stint as a player worked it (0.20.0): what it was begun on, how the piece stood then, and every act in order with its tick;
 * since 0.25.0 its luck, what it used and each step's score.
 * {@code left}: the cells its last act left, unturned as those it began with. {@code lacks}: why it cannot be played, when it
 * holds less than the player did. Internal.
 */
public record Recording(ResourceLocation file, ResourceLocation sequence, List<Step> steps, Start start, long luck, List<Used> used, Map<String, Double> scores,
                        List<Act> acts, Optional<CellMask> left, Optional<String> lacks) implements StintRecording {

    private static final int FORMAT = 2;
    private static final Codec<Used> USED = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(Used::item),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("count").forGetter(Used::count)).apply(i, Used::new));

    /** A step of the sequence as it was. */
    public record Step(String id, ResourceLocation type) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(Step::id),
                ResourceLocation.CODEC.fieldOf("type").forGetter(Step::type)).apply(i, Step::new));

        public static List<Step> of(final SequenceFile seq) {
            return seq.steps().stream().map(d -> new Step(d.id(), d.typeId())).toList();
        }
    }

    /** An act of a step, {@code at} ticks after the stint began. {@code refused}: how much of it the step refused. */
    public record Act(int at, String step, CompoundTag kept, int refused) {
        static final Codec<Act> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("at").forGetter(Act::at),
                Codec.STRING.fieldOf("step").forGetter(Act::step),
                CompoundTag.CODEC.fieldOf("act").forGetter(Act::kept),
                Codec.INT.optionalFieldOf("refused", 0).forGetter(Act::refused)).apply(i, Act::new));
    }

    /** The piece as its stint begins, unturned: its cells, and for each carve step the cells it is to be carved to. The same acts come out the same only on work that starts the same. */
    public record Start(Optional<CellMask> cells, Map<String, CellMask> guides) {
        static final Codec<Start> CODEC = RecordCodecBuilder.create(i -> i.group(
                CellMask.CODEC.optionalFieldOf("cells").forGetter(Start::cells),
                Codec.unboundedMap(Codec.STRING, CellMask.CODEC).optionalFieldOf("guides", Map.of()).forGetter(Start::guides)).apply(i, Start::new));

        public Start {
            guides = Map.copyOf(guides);
        }

        /** Of a workpiece turned so; nothing of any other target. */
        public static Start of(final Optional<Workpiece.Entity> piece, final SequenceFile seq, final Rotation turn) {
            if (piece.isEmpty()) return new Start(Optional.empty(), Map.of());
            final Rotation back = Turn.back(turn);
            final Map<String, CellMask> guides = new LinkedHashMap<>();
            for (final StepDef d : seq.steps()) {
                if (d.settings() instanceof CarveStep.Settings s) CarveStep.guideNow(s, piece.get()).ifPresent(g -> guides.put(d.id(), Turn.cells(g, back)));
            }
            return new Start(Optional.of(Turn.cells(piece.get().grid().mask(), back)), guides);
        }
    }

    public static final Codec<Recording> CODEC = RecordCodecBuilder.<Recording>create(i -> i.group(
            Codec.INT.validate(f -> f == FORMAT ? DataResult.success(f) : DataResult.error(() -> "a recording of format " + f + ", not " + FORMAT)).fieldOf("format").forGetter(r -> FORMAT),
            ResourceLocation.CODEC.fieldOf("target_file").forGetter(Recording::file),
            ResourceLocation.CODEC.fieldOf("sequence").forGetter(Recording::sequence),
            Step.CODEC.listOf().fieldOf("steps").forGetter(Recording::steps),
            Start.CODEC.fieldOf("start").forGetter(Recording::start),
            Codec.LONG.fieldOf("luck").forGetter(Recording::luck),
            USED.listOf().optionalFieldOf("used", List.of()).forGetter(Recording::used),
            Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("scores", Map.of()).forGetter(Recording::scores),
            Act.CODEC.listOf().fieldOf("acts").forGetter(Recording::acts),
            CellMask.CODEC.optionalFieldOf("left").forGetter(Recording::left),
            Codec.STRING.optionalFieldOf("lacks").forGetter(Recording::lacks)).apply(i, (f, file, seq, steps, start, luck, used, scores, acts, left, lacks) -> new Recording(file, seq, steps, start, luck, used, scores, acts, left, lacks)));

    public Recording {
        steps = List.copyOf(steps);
        used = List.copyOf(used);
        scores = Map.copyOf(scores);
        acts = List.copyOf(acts);
    }

    @Override
    public int ticks() {
        return acts.isEmpty() ? 0 : acts.get(acts.size() - 1).at();
    }

    @Override
    public int size() {
        return acts.size();
    }

    /** Why it cannot be played on a stint of these steps, begun on a piece that stands like this; empty when it can. */
    public Optional<String> unfit(final ResourceLocation sequenceNow, final List<Step> stepsNow, final Start there) {
        if (lacks.isPresent()) return Optional.of("the recording is not whole: " + lacks.get());
        if (!sequence.equals(sequenceNow) || !steps.equals(stepsNow)) return Optional.of("the steps of " + sequence + " changed since it was recorded");
        if (!start.cells().equals(there.cells())) return Optional.of("the piece does not start as the recorded one did");
        if (!start.guides().equals(there.guides())) return Optional.of("the piece is to be carved into something else");
        return Optional.empty();
    }
}
