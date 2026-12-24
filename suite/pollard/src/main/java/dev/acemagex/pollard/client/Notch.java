package dev.acemagex.pollard.client;

import dev.acemagex.pollard.rules.Aim;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;

/**
 * A tree's notch as this client knows it, read from what Stint tells of the step that traces it.
 *
 * @param side     the side it is on
 * @param trueness how true its cuts are, so far or for good
 * @param cut      whether both cuts are made
 * @param strokes  the samples of the axe so far: more than last time means that it was at work
 */
record Notch(Direction side, double trueness, boolean cut, int strokes) {

    private static final ResourceLocation TRACE = ResourceLocation.fromNamespaceAndPath("stint", "trace");

    static Optional<Notch> of(final ClientRecord stint) {
        for (final ClientStep step : stint.steps()) {
            if (!step.type().equals(TRACE) || step.shown().isEmpty()) continue;
            final CompoundTag shown = step.shown().get();
            final Optional<TraceSurface> on = shown.contains("surface") ? TraceSurface.CODEC.parse(NbtOps.INSTANCE, shown.get("surface")).result() : Optional.empty();
            if (on.isEmpty() || on.get().side().getAxis().isVertical()) continue;
            final boolean cut = step.state() == StepState.PASSED;
            return Optional.of(new Notch(on.get().side(), Math.clamp(cut ? step.score().orElse(0) : shown.getDouble("so_far"), 0, 1), cut, shown.getInt("samples")));
        }
        return Optional.empty();
    }

    Aim aim(final Lean lean) {
        return new Aim(lean, side, trueness);
    }
}
