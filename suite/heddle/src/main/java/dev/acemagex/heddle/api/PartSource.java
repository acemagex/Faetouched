package dev.acemagex.heddle.api;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * What is in the stacks of one item. Implemented by the mod whose item it is, registered with
 * {@link RegisterHeddleEvent#parts}. Asked whenever somebody wants to know, on both sides: read the stack's own components
 * and nothing else, and change nothing. A source that asks Heddle for parts while it answers is told there are none.
 *
 * <p>Since 0.24.0. Documentation: suite/heddle/docs/stack-parts.md.
 */
@FunctionalInterface
public interface PartSource {

    /**
     * The parts directly in this stack, in the order they are shown, each with a name of its own and without {@code /}.
     * An empty stack is no part. The parts of a part are its own item's business.
     */
    List<StackPart> parts(ItemStack stack);
}
