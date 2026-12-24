package dev.acemagex.haftandhelm.data;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Any of these items, or any in these tags. The tags are asked each time, so one that changes with a reload is never stale. */
public record ItemMatch(Set<ResourceLocation> items, Set<TagKey<Item>> tags) {

    public ItemMatch {
        items = Set.copyOf(items);
        tags = Set.copyOf(tags);
    }

    boolean isEmpty() {
        return items.isEmpty() && tags.isEmpty();
    }

    public boolean test(final ItemStack stack) {
        return !stack.isEmpty() && (items.contains(BuiltInRegistries.ITEM.getKey(stack.getItem())) || tags.stream().anyMatch(stack::is));
    }
}
