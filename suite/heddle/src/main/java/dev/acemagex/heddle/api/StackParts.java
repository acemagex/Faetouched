package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a stack is put together from: "this stack contains these named stacks". Whoever shows, grades or reads equipment
 * finds the parts here, without knowing the mod that put them together; that mod answers for its own items
 * ({@link RegisterHeddleEvent#parts}) and alone decides how they are stored and changed. Read only. Implemented by Heddle
 * only; reached through {@link HeddleApi#parts()}. Both sides, any thread that may read the stack.
 *
 * <p>Every stack given out is a copy: changing it changes nothing in the holder. A stack inside its components is shared, as
 * in any copy of the game's: reach that one through here too. Left out, with one log line for each kind of item and reason:
 * a part that is the same as something it is in, one deeper than {@link #DEEPEST}, any past {@link #MOST}, a second one of
 * the same name, and all of a source that throws an exception.
 *
 * <p>Since 0.24.0. Provisional until its first user ships. Documentation: suite/heddle/docs/stack-parts.md.
 */
public interface StackParts {

    /** How many stacks deep the parts of parts are read. */
    int DEEPEST = 4;
    /**
     * The most parts in one answer. {@link #of} and {@link #find} count what is directly in one holder; {@link #all} counts its
     * whole list in its order, so what is in a full first part can push out a later one.
     */
    int MOST = 64;

    /** Whether a mod answers for this item; a stack of it may still have no parts. */
    boolean has(Item item);

    /** What is directly in it, in its source's order; empty for a stack that is not put together. */
    List<StackPart> of(ItemStack stack);

    /** Everything in it, each part before what is in that part; {@link StackPart#name} is the whole path, {@code head/edge}. */
    List<StackPart> all(ItemStack stack);

    /** One part by its name, or by its path ({@code head/edge}). */
    Optional<ItemStack> find(ItemStack stack, String path);
}
