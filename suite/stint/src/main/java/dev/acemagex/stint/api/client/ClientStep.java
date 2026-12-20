package dev.acemagex.stint.api.client;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import dev.acemagex.stint.api.StepState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** One step as a client holds it: what the summary carries. Read by accessor. */
public record ClientStep(String id, ResourceLocation type, StepState state, OptionalDouble score, OptionalLong deadline, Optional<CompoundTag> shown) { }
