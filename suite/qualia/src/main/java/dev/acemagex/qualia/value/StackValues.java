package dev.acemagex.qualia.value;

import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.fluids.FluidStack;

/** Reading and writing {@code qualia:values} on item and fluid stacks, in place; the one writer of the component. */
public final class StackValues {

    private final Supplier<DataComponentType<QualiaValues>> type;

    public StackValues(final Supplier<DataComponentType<QualiaValues>> type) {
        this.type = type;
    }

    public DataComponentType<QualiaValues> type() {
        return type.get();
    }

    /** The kind of carrier a thing is (an item stack, a fluid stack, an entity), or empty. */
    public static Optional<Carrier> carrierOf(final Object stack) {
        if (stack instanceof ItemStack) return Optional.of(Carrier.ITEM);
        if (stack instanceof FluidStack) return Optional.of(Carrier.FLUID);
        if (stack instanceof net.minecraft.world.entity.Entity) return Optional.of(Carrier.ENTITY);
        return Optional.empty();
    }

    /** Whether a stack is empty; an entity is never empty, anything else always. */
    public static boolean isEmptyStack(final Object stack) {
        if (stack instanceof ItemStack i) return i.isEmpty();
        if (stack instanceof FluidStack f) return f.isEmpty();
        if (stack instanceof net.minecraft.world.entity.Entity) return false;
        return true;
    }

    /** The stack's values, or null when it carries none. */
    public QualiaValues get(final MutableDataComponentHolder stack) {
        return stack.get(type.get());
    }

    /** Puts a landed set on the stack: null removes the component. */
    public void put(final MutableDataComponentHolder stack, final QualiaValues values) {
        if (values == null || values.isEmpty()) stack.remove(type.get());
        else stack.set(type.get(), values);
    }

    /** Sets one value on a stack, in place; refused changes nothing. */
    public DataResult<Unit> set(final Object stack, final Quale quale, final int value, final Function<ResourceLocation, Optional<Quale>> qualia) {
        final Optional<Carrier> carrier = carrierOf(stack);
        if (carrier.isEmpty() || carrier.get() == Carrier.ENTITY) return DataResult.error(() -> "not an item stack or a fluid stack: " + stack);
        // An empty stack is refused (B-114): ItemStack.EMPTY is one object the whole game shares, and nothing reads it back.
        if (isEmptyStack(stack)) return DataResult.error(() -> "an empty stack stores nothing");
        final MutableDataComponentHolder holder = (MutableDataComponentHolder) stack;
        final DataResult<Optional<QualiaValues>> r = Values.set(get(holder), carrier.get(), quale, value, qualia);
        if (r.error().isPresent()) return r.map(x -> Unit.INSTANCE);
        put(holder, r.getOrThrow().orElse(null));
        return DataResult.success(Unit.INSTANCE);
    }

    /** Takes one quale off a stack, in place. */
    public void clear(final Object stack, final ResourceLocation quale, final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (!(stack instanceof MutableDataComponentHolder holder) || !(stack instanceof ItemStack || stack instanceof FluidStack)) return;
        put(holder, Values.clear(get(holder), quale, qualia));
    }
}
