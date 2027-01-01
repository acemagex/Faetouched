package dev.acemagex.stint.replay;

import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.TraceStep;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** The form of each step type's acts: Stint's own from here, any other's from its type ({@link StepType#recorded}). Internal. */
public final class ActForms {

    private static final Map<ResourceLocation, ActForm<?, ?>> OWN = Map.of(CarveStep.ID, new ChipsForm(), TraceStep.ID, new TraceForm());

    private ActForms() {
    }

    /** Whether a step type's acts are recorded: a step of any other runs by itself, in a stint that was. */
    public static boolean has(final ResourceLocation stepType) {
        return of(stepType).isPresent();
    }

    @SuppressWarnings("unchecked")
    static Optional<ActForm<Object, Object>> of(final ResourceLocation stepType) {
        final Optional<ActForm<?, ?>> own = Optional.ofNullable(OWN.get(stepType));
        return own.or(() -> Stint.registry().type(stepType).flatMap(t -> t.recorded())).map(f -> (ActForm<Object, Object>) f);
    }
}
