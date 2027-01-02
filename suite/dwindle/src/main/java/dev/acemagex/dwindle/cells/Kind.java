package dev.acemagex.dwindle.cells;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A kind of tiny block off the world (docs/tiny-hands.md): the item of the real block, by its name, and what it carries. Fine planks and
 * poor ones are two kinds, and never one number. What a mod brought that isn't there for a while is kept, and can't be set down.
 */
public record Kind(ResourceLocation id, Own own) {

    public static final MapCodec<Kind> SAVED = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("kind").forGetter(Kind::id),
            Own.SAVED.optionalFieldOf("own", Own.PLAIN).forGetter(Kind::own)).apply(i, Kind::new));
    public static final StreamCodec<ByteBuf, Kind> SENT = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Kind::id, Own.SENT, Kind::own, Kind::new);

    /** A plain one. */
    public static Kind of(final ItemLike of) {
        return new Kind(BuiltInRegistries.ITEM.getKey(of.asItem()), Own.PLAIN);
    }

    /** That of one in the hand; empty when it is more than a tiny block can carry. */
    public static Optional<Kind> of(final ItemStack real, final HolderLookup.Provider registries) {
        return Own.of(real, registries).map(own -> new Kind(BuiltInRegistries.ITEM.getKey(real.getItem()), own));
    }

    /** The real block's item, unless its mod is gone. */
    public Optional<Item> item() {
        return BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != Items.AIR);
    }

    /** One real block of it, unless something of it can't be read. */
    public Optional<ItemStack> real(final HolderLookup.Provider registries) {
        return item().flatMap(i -> own.on(i, registries));
    }

    /** So many make one real block. */
    public int whole() {
        return item().orElse(Items.AIR) instanceof BlockItem b ? Kinds.each(b.getBlock()) : TinyCells.SIZE;
    }

    /** "Tiny Stone". */
    public Component name() {
        return Component.translatable("dwindle.tiny.name", item().map(i -> i.getName(new ItemStack(i))).orElseGet(() -> Component.literal(id.toString())));
    }

    /** What sets it apart from a plain one, a line for each: its name, its grade, or else that there is something. */
    public List<Component> lines(@Nullable final Level level) {
        if (own.plain()) return List.of();
        final List<Component> out = new ArrayList<>();
        final ItemStack one = level == null ? ItemStack.EMPTY : real(level.registryAccess()).orElse(ItemStack.EMPTY);
        final Component name = one.get(DataComponents.CUSTOM_NAME);
        if (name != null) out.add(Component.empty().append(name).withStyle(ChatFormatting.ITALIC));
        if (!one.isEmpty()) out.addAll(Keeper.now().lines(level, one));
        if (out.isEmpty()) out.add(Component.translatable("dwindle.tiny.own").withStyle(ChatFormatting.GRAY));
        return out;
    }
}
