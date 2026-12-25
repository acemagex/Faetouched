package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.api.StackHooks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Answers the calls other mods and scripts make through the api. */
public final class OpenStacks implements StackHooks {

    @Override
    public Block block(final BlockBehaviour.Properties properties, @Nullable final TagKey<Item> tool, final boolean stays) {
        return new StackBlock(properties, tool, stays);
    }

    @Override
    public ItemStack pile(final ServerLevel level, final BlockPos pos, final Block stack, final ItemStack things, final boolean simulate) {
        if (!(stack instanceof StackBlock s)) throw new IllegalArgumentException(stack + " is no stack of Hand and Hearth's");
        return Heaps.pile(level, pos, s, things, simulate);
    }
}
