package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A record, read only: a snapshot taken when it was handed out, so a later change is not seen in it. Only Stint
 * implements it, so it may gain methods in a minor release. Records change only through a step type, a live mechanic,
 * Stint's own clean-up or a command.
 */
public interface RecordView {

    TargetIdentity identity();

    /** The target file the record was made from (every record names it, a released one too). */
    ResourceLocation targetFile();

    /** The target: its identity, a blob's members lowest first, the kind's data. */
    Target target();

    /** Numbers drawn once when the record was first written, kept through a reset. */
    Map<String, Double> numbers();

    /** Reset by an operator: only the target, the file, the numbers and when it began are kept. */
    boolean released();

    /** The sequence it plays; empty when released. */
    Optional<ResourceLocation> sequence();

    /** Its steps in sequence order; empty when released. */
    List<StepView> steps();

    /** The index of the first required step not resolved; empty when released or complete. */
    OptionalInt current();

    /** The inputs drawn and held by the record (copies). */
    List<ItemStack> inputs();


    /** Who holds its session now (never saved); empty when nobody does. */
    Set<UUID> holders();

    /** The world's game time when the stint began (or the target was first recorded). */
    long begun();

    /** Every prop in the record, in the order set, each with its owning step (Stint 0.2.0); empty when released. */
    List<StintProp> props();
}
