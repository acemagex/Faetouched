package dev.acemagex.handandhearth.compat.kubejs;

import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.rhino.util.HideFromJS;
import dev.latvian.mods.rhino.util.ReturnsSelf;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/** A station whose things are lifted one by one, by hand or with a tool. */
@ReturnsSelf
public abstract class SlotsBuilder extends HostBuilder {

    /** What lifts a thing off; null for an empty hand. */
    @Nullable
    @HideFromJS
    protected transient TagKey<Item> with;

    protected SlotsBuilder(final ResourceLocation id) {
        super(id);
    }

    @Info("What takes a finished thing off, worn by one each time: a tag of items, such as #c:tools/shear. An empty hand if this is not said. Hoppers take nothing where it is.")
    public SlotsBuilder tool(final String tag) {
        with = TagKey.create(Registries.ITEM, ResourceLocation.parse(tag.startsWith("#") ? tag.substring(1) : tag));
        return this;
    }
}
