package dev.acemagex.heddle.api;

import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What the medium holds at a cell ({@link Medium#read}).
 *
 * @param contents the stacks at the cell (an unmodifiable copy; empty for nothing)
 * @param stored whether the stacks' data components are what the engine stored, or only the defaults (an engine that
 *        stores no data on its cells, as the pack's script gas engine does until it is ported, answers {@code false})
 */
public record MediumReading(List<FluidStack> contents, boolean stored) {

    /** Nothing at the cell. */
    public static final MediumReading EMPTY = new MediumReading(List.of(), false);

    public MediumReading {
        contents = List.copyOf(contents);
    }

    /** The total amount at the cell. */
    public int total() {
        int sum = 0;
        for (final FluidStack s : contents) sum += s.getAmount();
        return sum;
    }
}
