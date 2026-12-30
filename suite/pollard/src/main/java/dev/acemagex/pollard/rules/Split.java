package dev.acemagex.pollard.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a stem is split into along its grain, as a data file names it. One piece takes a length of so many blocks, and as much
 * wood as there is in that length of a stem of its own thickness; what is left over stays wood.
 *
 * @param wedge  what the other hand holds for a hold to split the stem and not to cut it in two
 * @param into   the item one piece is
 * @param count  how many of them
 * @param length how long a piece is, in blocks; the work on a log is over at one block, so at least two
 * @param radius a stem gives one piece for each so many pixels of its radius
 */
public record Split(Tool wedge, ResourceLocation into, int count, int length, int radius) {

    public static final Codec<Split> CODEC = RecordCodecBuilder.create(i -> i.group(
            Tool.CODEC.fieldOf("wedge").forGetter(Split::wedge),
            ResourceLocation.CODEC.fieldOf("into").forGetter(Split::into),
            Codec.intRange(1, Item.ABSOLUTE_MAX_STACK_SIZE).optionalFieldOf("count", 1).forGetter(Split::count),
            Codec.intRange(2, 16).optionalFieldOf("length", 2).forGetter(Split::length),
            Codec.intRange(1, 64).optionalFieldOf("radius", 4).forGetter(Split::radius)).apply(i, Split::new));

    /** So many pieces, in as few stacks as they fit in. */
    public List<ItemStack> stacks(final int pieces) {
        final Item item = BuiltInRegistries.ITEM.get(into);
        final List<ItemStack> out = new ArrayList<>();
        for (int left = pieces * count; left > 0; left -= item.getDefaultMaxStackSize()) out.add(new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())));
        return out;
    }
}
