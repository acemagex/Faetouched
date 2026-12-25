package dev.acemagex.stint.replay;

import dev.acemagex.stint.step.CarveStep;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** The step types whose acts can be recorded: carving a workpiece, so far. Internal. */
final class ActForms {

    private static final Map<ResourceLocation, ActForm<?>> ALL = Map.of(CarveStep.ID, new ChipsForm());

    private ActForms() {
    }

    static Optional<ActForm<?>> of(final ResourceLocation stepType) {
        return Optional.ofNullable(ALL.get(stepType));
    }
}
