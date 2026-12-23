package dev.acemagex.handandhearth.api;

import dev.acemagex.handandhearth.stack.Heaps;
import dev.acemagex.handandhearth.stack.StackBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Layered stacks for other mods and for a pack's scripts. Since 0.2.0. */
public final class Stacks {

    private Stacks() {
    }

    /**
     * A block of up to eight layers, to be registered under any ID. A station file of the same ID says what its layers go by,
     * and the process files that name it what may be laid on it and what becomes of that. Its blockstate file goes by
     * {@code layers} (0 to 8) and {@code stands} ({@code too_little}, {@code right}, {@code too_much}).
     *
     * @param tool  what takes a layer off, worn by one each time; null for an empty hand. Where it takes a tool, hoppers and
     *              pipes take nothing
     * @param stays true for a block that is placed first and stays when it is empty; false for a heap, which begins where its
     *              thing is laid on the ground and is gone with its last layer
     */
    public static Block block(final BlockBehaviour.Properties properties, @Nullable final TagKey<Item> tool, final boolean stays) {
        return new StackBlock(properties, tool, stays);
    }

    /**
     * Lays things on the stack at a place, one a layer; a heap begins there if the place is free and has ground under it. For a
     * machine with nothing behind it to take what it made. Server only.
     *
     * @param stack    a block made by {@link #block}
     * @param simulate only answer; nothing is laid
     * @return what found no place there; the stack given is not changed
     * @throws IllegalArgumentException for any other block
     */
    public static ItemStack pile(final ServerLevel level, final BlockPos pos, final Block stack, final ItemStack things, final boolean simulate) {
        if (!(stack instanceof StackBlock s)) throw new IllegalArgumentException(stack + " is no stack of Hand and Hearth's");
        return Heaps.pile(level, pos, s, things, simulate);
    }
}
