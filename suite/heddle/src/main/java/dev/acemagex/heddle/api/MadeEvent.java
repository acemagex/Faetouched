package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The made notice: posted on {@link NeoForge#EVENT_BUS}, on the server, by a mod that turns inputs into outputs,
 * before it hands the outputs over. Whatever {@link #outputs()} holds after the post is what it hands over, in the
 * same order and number.
 *
 * <p>A listener may change a stack in {@link #outputs()} or replace the stack at an index; it may not add or remove
 * one ({@link Outputs} enforces it). Not cancellable. A KubeJS script can listen with
 * {@code NativeEvents.onEvent(Java.loadClass('dev.acemagex.heddle.api.MadeEvent'), e => ...)} (read in KubeJS's
 * source, not run).
 */
public class MadeEvent extends Event {

    private final ResourceLocation process;
    private final List<ItemStack> consumedItems;
    private final List<FluidStack> consumedFluids;
    private final Outputs outputs;
    private final RuleContext context;

    /**
     * @param process an ID for what ran: the process, the stint's sequence, the recipe
     * @param consumedItems the item stacks used up (copied)
     * @param consumedFluids the fluid stacks used up (copied)
     * @param outputs the stacks about to be given, which listeners may change
     * @param context the context, with the score when there is one
     */
    public MadeEvent(final ResourceLocation process, final List<ItemStack> consumedItems, final List<FluidStack> consumedFluids,
            final Outputs outputs, final RuleContext context) {
        this.process = Objects.requireNonNull(process, "process");
        this.consumedItems = consumedItems.stream().map(ItemStack::copy).toList();
        this.consumedFluids = consumedFluids.stream().map(FluidStack::copy).toList();
        this.outputs = Objects.requireNonNull(outputs, "outputs");
        this.context = Objects.requireNonNull(context, "context");
    }

    /** Posts a made notice and gives back the outputs as the listeners left them. */
    public static Outputs post(final ResourceLocation process, final List<ItemStack> consumedItems, final List<FluidStack> consumedFluids,
            final Outputs outputs, final RuleContext context) {
        return NeoForge.EVENT_BUS.post(new MadeEvent(process, consumedItems, consumedFluids, outputs, context)).outputs();
    }

    public ResourceLocation process() {
        return process;
    }

    /** The item stacks used up: unmodifiable copies. */
    public List<ItemStack> consumedItems() {
        return consumedItems;
    }

    /** The fluid stacks used up: unmodifiable copies. */
    public List<FluidStack> consumedFluids() {
        return consumedFluids;
    }

    /** The stacks about to be given: change them, never add or remove. */
    public Outputs outputs() {
        return outputs;
    }

    public RuleContext context() {
        return context;
    }
}
