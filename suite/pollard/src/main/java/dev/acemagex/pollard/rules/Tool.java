package dev.acemagex.pollard.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/** What a hand must hold, as a data file names it: an item ({@code minecraft:iron_axe}) or a tag ({@code #minecraft:axes}). */
public record Tool(ResourceLocation id, boolean tag) {

    public static final Codec<Tool> CODEC = Codec.STRING.comapFlatMap(Tool::read, Tool::toString);

    private static DataResult<Tool> read(final String text) {
        final boolean tag = text.startsWith("#");
        return ResourceLocation.read(tag ? text.substring(1) : text).map(id -> new Tool(id, tag));
    }

    public boolean is(final ItemStack held) {
        return tag ? held.is(TagKey.create(Registries.ITEM, id)) : BuiltInRegistries.ITEM.getKey(held.getItem()).equals(id);
    }

    @Override
    public String toString() {
        return tag ? "#" + id : id.toString();
    }
}
