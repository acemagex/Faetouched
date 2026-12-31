package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.StintProp;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StrokeView;
import dev.acemagex.stint.api.Traced;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.seq.Progress;
import dev.acemagex.stint.step.TraceStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Read-only snapshots of records, as the api hands them out: copied when taken, so a later change is never seen. */
public final class Views {

    private Views() {
    }

    public record Step(String id, ResourceLocation type, boolean optional, OptionalLong length, StepState state, OptionalDouble score,
                       OptionalLong deadline, Optional<StepReason> reason, Optional<StrokeView> stroke, java.util.function.Supplier<Map<String, Double>> told,
                       java.util.function.Supplier<Optional<Traced>> line) implements StepView {
        @Override
        public Map<String, Double> numbers() {
            return told.get();
        }

        @Override
        public Optional<Traced> traced() {
            return line.get();
        }
    }

    public record Record(TargetIdentity identity, ResourceLocation targetFile, Target target, Map<String, Double> numbers, boolean released,
                         Optional<ResourceLocation> sequence, List<StepView> steps, OptionalInt current, List<ItemStack> inputs,
                         Set<UUID> holders, long begun, List<StintProp> props) implements RecordView {
        @Override
        public List<ItemStack> inputs() {
            return inputs.stream().map(ItemStack::copy).toList();
        }
    }

    /**
     * A snapshot of {@code r}; {@code seq} gives each step's marks (null when the sequence no longer loads: every step taken as
     * required, and none tells a number), {@code strokes} each step's one stroke, for a trace that has one (0.16.0).
     */
    static RecordView of(final Rec r, final SequenceFile seq, final Set<UUID> holders, final List<StintProp> props, final IntFunction<Optional<StrokeView>> strokes) {
        final List<StepView> steps = new ArrayList<>();
        final List<Boolean> optional = new ArrayList<>();
        for (int i = 0; i < r.steps.size(); i++) {
            final Rec.Step s = r.steps.get(i);
            final int idx = seq == null ? -1 : seq.index(s.id);
            final boolean opt = idx >= 0 && seq.steps().get(idx).optional();
            // a time-gated step's length is known once it opens (a quantity, worked out then)
            final OptionalLong length = s.opened.isPresent() && s.deadline.isPresent() ? OptionalLong.of(s.deadline.getAsLong() - s.opened.getAsLong()) : OptionalLong.empty();
            optional.add(opt);
            steps.add(new Step(s.id, s.type, opt, length, s.state, s.score, s.deadline, s.reason, strokes.apply(i), idx < 0 ? Map::of : told(seq.steps().get(idx), s),
                    idx < 0 ? Optional::empty : traced(seq.steps().get(idx), s)));
        }
        OptionalInt current = OptionalInt.empty();
        if (!r.released && !steps.isEmpty() && !optional.get(optional.size() - 1)) {
            current = Progress.current(optional, steps.stream().map(StepView::state).toList());
        }
        return new Record(r.identity(), r.file, r.target, Map.copyOf(r.numbers), r.released, Optional.ofNullable(r.sequence), List.copyOf(steps), current,
                r.inputs.stream().map(i -> i.stack().copy()).toList(), Set.copyOf(holders), r.begun, r.released ? List.of() : List.copyOf(props));
    }

    private static java.util.function.Supplier<Map<String, Double>> told(final StepDef d, final Rec.Step s) {
        return read(d, s, "numbers", Map.of(), (type, state) -> Map.copyOf(type.numbers(d.settings(), state)));
    }

    /** 0.30.0: what of a trace's paths is traced. */
    private static java.util.function.Supplier<Optional<Traced>> traced(final StepDef d, final Rec.Step s) {
        if (!(d.settings() instanceof final TraceStep.Settings t)) return Optional::empty;
        return read(d, s, "traced line", Optional.of(Traced.NONE), (type, state) -> Optional.of(((TraceStep.State) state).traced(t.tolerance())));
    }

    /** Something of a step's state, read when asked for from the state it has now: a state is only ever replaced whole, so this one stays as it is. */
    @SuppressWarnings("unchecked")
    private static <T> java.util.function.Supplier<T> read(final StepDef d, final Rec.Step s, final String what, final T failed, final java.util.function.BiFunction<StepType<Object, Object, ?>, Object, T> of) {
        final Object value = s.value;
        final net.minecraft.nbt.CompoundTag data = s.data;
        return () -> {
            try {
                final StepType<Object, Object, ?> type = (StepType<Object, Object, ?>) d.type();
                return of.apply(type, value != null ? value : data == null ? type.state().initial() : Engine.decode(type.state(), data));
            } catch (final RuntimeException ex) {
                Engine.LOG.error("Stint: the {} of step {} could not be read: {}", what, d.id(), ex.toString());
                return failed;
            }
        };
    }
}
