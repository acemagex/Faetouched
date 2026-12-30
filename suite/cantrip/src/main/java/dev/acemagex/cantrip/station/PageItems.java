package dev.acemagex.cantrip.station;

import dev.acemagex.cantrip.api.block.CuttingBlock;
import dev.acemagex.cantrip.api.block.WorkstationBlock;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CutGem;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.staff.StaffData;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The stacks a page shows, from the game's registries and tags as they are now. */
public final class PageItems {

    private PageItems() {
    }

    /** What is worked: raw gems by item, logs by block. A thing the game does not have is left out. */
    public static List<ItemStack> from(final Pages.Page p) {
        if (p.from().isEmpty()) return List.of();
        return p.kind() == Pages.Kind.WOOD ? things(BuiltInRegistries.BLOCK, p.from().get()) : things(BuiltInRegistries.ITEM, p.from().get());
    }

    private static <T extends ItemLike> List<ItemStack> things(final Registry<T> registry, final Defs.Things of) {
        final Stream<T> named = of.ids().stream().map(registry::getOptional).flatMap(Optional::stream);
        final Stream<T> tagged = of.tag().flatMap(t -> registry.getTag(TagKey.create(registry.key(), t))).stream().flatMap(s -> s.stream().map(Holder::value));
        return Stream.concat(named, tagged).map(ItemLike::asItem).distinct().filter(i -> i != Items.AIR).map(ItemStack::new).toList();
    }

    /** A gem of the spell's type cut into it; with {@code named} false, the same item with no spell on it. None for a spell that is no cut. */
    public static Optional<ItemStack> cut(final PartsValue parts, final ResourceLocation spell, final boolean named) {
        return parts.cut(spell).flatMap(BuiltInRegistries.ITEM::getOptional).map(i -> {
            final ItemStack out = new ItemStack(i);
            if (named) out.set(CantripItems.CUT_GEM.get(), CutGem.of(spell));
            return out;
        });
    }

    /** What a cut's page leads to, the bare gem first: a viewer hands the first on with no reader to ask (EMI's favourite key does). */
    public static List<ItemStack> gems(final PartsValue parts, final ResourceLocation spell) {
        return Stream.of(false, true).flatMap(named -> cut(parts, spell, named).stream()).toList();
    }

    /** Every staff item there is, with the page's one part on it. */
    public static List<ItemStack> staves(final Pages.Page p) {
        final Optional<ResourceLocation> of = Optional.of(p.of());
        final StaffData bare = StaffData.BARE;
        final StaffData data = switch (p.kind()) {
            case CUT -> bare;
            case FRAME -> bare.withFrame(of);
            case WOOD -> bare.withWood(of);
            case ENCHANTMENT -> bare.withEnchantment(of);
            case GLYPH -> bare.withFace(0, bare.faces().get(0).withGlyph(of));
        };
        final List<ItemStack> out = staves();
        out.forEach(s -> s.set(CantripItems.STAFF.get(), data));
        return out;
    }

    /** Every staff item there is, plain. */
    public static List<ItemStack> staves() {
        return BuiltInRegistries.ITEM.stream().filter(i -> i instanceof StaffItem).map(ItemStack::new).toList();
    }

    /** Every block there is where a gem is cut. */
    public static List<ItemStack> workstations() {
        return BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof WorkstationBlock || b instanceof CuttingBlock).map(ItemLike::asItem).filter(i -> i != Items.AIR).map(ItemStack::new).toList();
    }
}
