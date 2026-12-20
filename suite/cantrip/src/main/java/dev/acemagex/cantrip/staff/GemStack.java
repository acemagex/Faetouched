package dev.acemagex.cantrip.staff;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

/**
 * A gem on a staff's face: a whole stack, so taking it out gives back the same gem, compared by what it is. An
 * {@link ItemStack} has no equality of its own, so a record holding one bare is equal only to itself, and a staff read back or
 * sent would count as another staff. The stack is never handed out: {@link #stack} gives a copy.
 *
 * <p>A gem the game cannot read any more (its item's mod is gone) is kept as it was written. Without that one such gem would
 * fail the whole staff, and the game drops what it cannot read.
 */
public final class GemStack {

    public static final GemStack EMPTY = new GemStack(ItemStack.EMPTY, Optional.empty());

    private final ItemStack stack;
    private final Optional<CompoundTag> unread;

    private GemStack(final ItemStack stack, final Optional<CompoundTag> unread) {
        this.stack = stack;
        this.unread = unread;
    }

    /** One gem of this stack, whatever its count. */
    public static GemStack of(final ItemStack stack) {
        return stack.isEmpty() ? EMPTY : new GemStack(stack.copyWithCount(1), Optional.empty());
    }

    public ItemStack stack() {
        return stack.copy();
    }

    /** Nothing here at all; a gem that cannot be read is something. */
    public boolean isEmpty() {
        return stack.isEmpty() && unread.isEmpty();
    }

    /** Whether it is a gem the game could not read. */
    public boolean unreadable() {
        return unread.isPresent();
    }

    /** Asked of the stack itself, which the asker must not change. */
    <R> R look(final java.util.function.Function<ItemStack, R> ask) {
        return ask.apply(stack);
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof GemStack g && unread.equals(g.unread) && ItemStack.matches(stack, g.stack);
    }

    @Override
    public int hashCode() {
        return 31 * unread.hashCode() + ItemStack.hashItemAndComponents(stack);
    }

    @Override
    public String toString() {
        return unread.map(t -> "unreadable " + t).orElseGet(stack::toString);
    }

    public static final Codec<GemStack> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<GemStack, T>> decode(final DynamicOps<T> ops, final T input) {
            final DataResult<Pair<ItemStack, T>> read = ItemStack.OPTIONAL_CODEC.decode(ops, input);
            if (read.isSuccess()) return read.map(p -> p.mapFirst(GemStack::of));
            return ops.convertTo(NbtOps.INSTANCE, input) instanceof CompoundTag tag
                    ? DataResult.success(Pair.of(new GemStack(ItemStack.EMPTY, Optional.of(tag)), input))
                    : DataResult.error(() -> "a gem is an item stack, not " + input);
        }

        @Override
        public <T> DataResult<T> encode(final GemStack gem, final DynamicOps<T> ops, final T prefix) {
            return gem.unread.isPresent() ? DataResult.success(NbtOps.INSTANCE.convertTo(ops, gem.unread.get()))
                    : ItemStack.OPTIONAL_CODEC.encode(gem.stack, ops, prefix);
        }
    };
}
