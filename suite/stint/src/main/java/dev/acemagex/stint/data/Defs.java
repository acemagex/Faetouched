package dev.acemagex.stint.data;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepType;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** The definitions read from data: target files and sequence files, as Stint holds them after a load. */
public final class Defs {

    private Defs() {
    }

    /** A target file: {@code data/<namespace>/stint/target/<path>.json}. */
    public record TargetFile(ResourceLocation id, TargetSpec spec, ResourceLocation sequence, Map<String, Quantity> numbers, List<String> shown,
                             boolean ore, int watchAbove, Optional<dev.acemagex.stint.step.Reveal.Look> reveal, SessionDef session, PieceRule pieces) {
        public TargetFile {
            Objects.requireNonNull(session, "session");
            Objects.requireNonNull(pieces, "pieces");
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(reveal, "reveal");
            Objects.requireNonNull(spec, "spec");
            Objects.requireNonNull(sequence, "sequence");
            numbers = Map.copyOf(numbers);
            shown = List.copyOf(shown);
        }
    }

    /**
     * Which workpieces a target file is for (0.21.0): the items one may have been placed from ({@code placed_from}) and the
     * patterns it may be to be carved into ({@code pattern}). An absent one asks nothing; with neither, the file takes any target.
     */
    public record PieceRule(Set<ResourceLocation> items, Set<TagKey<Item>> tags, Set<ResourceLocation> patterns) {
        public static final PieceRule ANY = new PieceRule(Set.of(), Set.of(), Set.of());

        public PieceRule {
            items = Set.copyOf(items);
            tags = Set.copyOf(tags);
            patterns = Set.copyOf(patterns);
        }

        /** How many of the two it asks for: a file that asks more is asked first. */
        public int asks() {
            return (items.isEmpty() && tags.isEmpty() ? 0 : 1) + (patterns.isEmpty() ? 0 : 1);
        }

        /** Whether a workpiece fits: the ID of the item it was placed from and whether that is in a tag, and its own pattern; empty for none. */
        public boolean fits(final Optional<ResourceLocation> from, final Predicate<TagKey<Item>> in, final Optional<ResourceLocation> pattern) {
            if (!(items.isEmpty() && tags.isEmpty()) && (from.isEmpty() || !items.contains(from.get()) && tags.stream().noneMatch(in))) return false;
            return patterns.isEmpty() || pattern.isPresent() && patterns.contains(pattern.get());
        }
    }

    /** A target's own idle time and distance for a session on it (0.14.0, {@code session}); each absent one is Stint's own. */
    public record SessionDef(OptionalInt idleTicks, OptionalDouble maxDistance) {
        public static final SessionDef DEFAULT = new SessionDef(OptionalInt.empty(), OptionalDouble.empty());
    }

    /**
     * What a step draws: an item or a tag, a count, whether it comes back on completion and, since 0.14.0, the name rules
     * read what was drawn by.
     */
    public record InputDef(Optional<ResourceLocation> item, Optional<TagKey<Item>> tag, Quantity count, InputReturn returns, Optional<String> name) {
        public InputDef {
            Objects.requireNonNull(name, "name");
            if (item.isPresent() == tag.isPresent()) throw new IllegalArgumentException("an input names an item or a tag");
            Objects.requireNonNull(count, "count");
            Objects.requireNonNull(returns, "returns");
        }

        public static InputDef ofTag(final ResourceLocation tag, final Quantity count, final InputReturn returns, final Optional<String> name) {
            return new InputDef(Optional.empty(), Optional.of(TagKey.create(Registries.ITEM, tag)), count, returns, name);
        }
    }

    /**
     * One step of a sequence, with Stint's marks and the type's own settings. {@code failText} (0.22.0): what the player reads
     * when the step fails its stint, a translation key or plain text; absent, the step type's own. {@code hand} (0.24.0): the part of
     * {@code needs} that is about the stack in the hand alone.
     */
    public record StepDef(String id, ResourceLocation typeId, StepType<?, ?, ?> type, Object settings, boolean optional, Optional<Quantity> length,
                          OnFail onFail, Optional<Condition> needs, HandRule hand, List<InputDef> inputs, Optional<String> endedBy, Optional<String> failText) {
        /** The first input: the only one of a step that draws for itself. */
        public Optional<InputDef> input() {
            return inputs.stream().findFirst();
        }

        public StepDef {
            Objects.requireNonNull(endedBy, "endedBy");
            Objects.requireNonNull(failText, "failText");
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(typeId, "typeId");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(settings, "settings");
            Objects.requireNonNull(length, "length");
            Objects.requireNonNull(onFail, "onFail");
            Objects.requireNonNull(needs, "needs");
            Objects.requireNonNull(hand, "hand");
            inputs = List.copyOf(inputs);
        }
    }

    /** One yield entry: an outcome, with the steps whose weighted mean score is its context's score. */
    public record YieldDef(Map<String, Double> score, Outcome run) {
        public YieldDef {
            score = Map.copyOf(score);
            Objects.requireNonNull(run, "run");
        }
    }

    /** One stack a completed stint gives (0.14.0, {@code results}); a named one is a named slot of the yield's outputs. */
    public record ResultDef(ResourceLocation item, int count, Optional<String> name) {
        public ResultDef {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(name, "name");
        }
    }

    /** One stack a failed stint leaves (0.7.0, {@code remains.items}). */
    public record RemainsItem(ResourceLocation item, int count) {
        public RemainsItem {
            Objects.requireNonNull(item, "item");
        }
    }

    /**
     * What a stint that ends failed leaves (0.7.0, docs/data-formats-carving-and-patterns.md): stacks given to the failing
     * player (or dropped at the target), outcomes run over them first, and whether the target is consumed.
     */
    public record RemainsDef(List<RemainsItem> items, List<YieldDef> run, boolean consume) {
        public RemainsDef {
            items = List.copyOf(items);
            run = List.copyOf(run);
        }
    }

    /**
     * A sequence's clock (0.8.0, docs/data-formats-veins-order.md): it starts when {@code from} opens and runs through
     * {@code through}; run out, the steps in {@code zero} count as 0 and {@code through} waits to be played.
     */
    public record ClockDef(String from, String through, Quantity length, java.util.Set<String> zero) {
        public ClockDef {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(through, "through");
            Objects.requireNonNull(length, "length");
            zero = java.util.Set.copyOf(zero);
        }
    }

    /**
     * How a sequence's harvest goes (0.11.0, docs/data-formats-veins-order.md): a light runs along the paths of the step
     * {@code along} for {@code lightTicks}, then the target's blocks go one by one over {@code popTicks}, in its order.
     */
    public record FinishDef(String along, int lightTicks, int popTicks, int lightColour, Optional<ResourceLocation> popSound, Optional<ResourceLocation> effect) {
        public FinishDef {
            Objects.requireNonNull(along, "along");
            Objects.requireNonNull(popSound, "popSound");
            Objects.requireNonNull(effect, "effect");
        }
    }

    /** A sequence file: {@code data/<namespace>/stint/sequence/<path>.json}. */
    public record SequenceFile(ResourceLocation id, List<StepDef> steps, boolean harvest, List<YieldDef> yields, Optional<ResourceLocation> handOff,
                               Optional<RemainsDef> remains, Optional<ClockDef> clock, Optional<FinishDef> finish, List<ResultDef> results) {
        public SequenceFile {
            results = List.copyOf(results);
            Objects.requireNonNull(id, "id");
            steps = List.copyOf(steps);
            yields = List.copyOf(yields);
            Objects.requireNonNull(handOff, "handOff");
            Objects.requireNonNull(remains, "remains");
            Objects.requireNonNull(clock, "clock");
            Objects.requireNonNull(finish, "finish");
        }

        /** A sequence that gives no results of its own (every file before 0.14.0). */
        public SequenceFile(final ResourceLocation id, final List<StepDef> steps, final boolean harvest, final List<YieldDef> yields, final Optional<ResourceLocation> handOff,
                            final Optional<RemainsDef> remains, final Optional<ClockDef> clock, final Optional<FinishDef> finish) {
            this(id, steps, harvest, yields, handOff, remains, clock, finish, List.of());
        }

        /** A sequence with no finish (every file before 0.11.0). */
        public SequenceFile(final ResourceLocation id, final List<StepDef> steps, final boolean harvest, final List<YieldDef> yields, final Optional<ResourceLocation> handOff,
                            final Optional<RemainsDef> remains, final Optional<ClockDef> clock) {
            this(id, steps, harvest, yields, handOff, remains, clock, Optional.empty());
        }

        /** A sequence with no clock (every file before 0.8.0). */
        public SequenceFile(final ResourceLocation id, final List<StepDef> steps, final boolean harvest, final List<YieldDef> yields, final Optional<ResourceLocation> handOff,
                            final Optional<RemainsDef> remains) {
            this(id, steps, harvest, yields, handOff, remains, Optional.empty());
        }

        /** A sequence with no remains (every file before 0.7.0). */
        public SequenceFile(final ResourceLocation id, final List<StepDef> steps, final boolean harvest, final List<YieldDef> yields, final Optional<ResourceLocation> handOff) {
            this(id, steps, harvest, yields, handOff, Optional.empty());
        }

        public List<Boolean> optionals() {
            return steps.stream().map(StepDef::optional).toList();
        }

        public int index(final String step) {
            for (int i = 0; i < steps.size(); i++) {
                if (steps.get(i).id().equals(step)) return i;
            }
            return -1;
        }
    }
}
