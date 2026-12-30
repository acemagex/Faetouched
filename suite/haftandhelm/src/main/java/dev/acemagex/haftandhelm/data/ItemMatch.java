package dev.acemagex.haftandhelm.data;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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

    /** Every item it takes: those named, by ID, then each tag's in the tag's own order. */
    public List<Item> all() {
        final Stream<Item> tagged = tags.stream().sorted(Comparator.comparing(TagKey::location))
                .flatMap(tag -> BuiltInRegistries.ITEM.getTag(tag).stream().flatMap(HolderSet::stream)).map(Holder::value);
        return Stream.concat(items.stream().sorted().map(BuiltInRegistries.ITEM::get), tagged).filter(item -> item != Items.AIR).distinct().toList();
    }
}
