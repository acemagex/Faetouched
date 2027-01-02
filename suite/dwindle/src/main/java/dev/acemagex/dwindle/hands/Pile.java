package dev.acemagex.dwindle.hands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.dwindle.cells.Kinds;
import dev.acemagex.dwindle.cells.TinyCells;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * So many tiny blocks of one kind, off the world (docs/tiny-hands.md). The kind is the item of the real block, by its name: what a mod
 * brought that isn't there for a while is kept, and can't be set down.
 */
public record Pile(ResourceLocation kind, int count) {

    /** More than anybody can take up by hand, and two of them together are still a number. */
    static final int MOST = 1 << 30;

    static final Codec<Pile> SAVED = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("kind").forGetter(Pile::kind),
            Codec.intRange(1, MOST).fieldOf("count").forGetter(Pile::count)).apply(i, Pile::new));
    static final StreamCodec<ByteBuf, Pile> SENT = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Pile::kind, ByteBufCodecs.VAR_INT, Pile::count, Pile::new);

    public static ResourceLocation kind(final ItemLike of) {
        return BuiltInRegistries.ITEM.getKey(of.asItem());
    }

    /** So many make one real block. */
    public static int whole(final ResourceLocation kind) {
        return item(kind).orElse(Items.AIR) instanceof BlockItem b ? Kinds.each(b.getBlock()) : TinyCells.SIZE;
    }

    int whole() {
        return whole(kind);
    }

    /** The real block's item, unless its mod is gone. */
    public static Optional<Item> item(final ResourceLocation kind) {
        return BuiltInRegistries.ITEM.getOptional(kind).filter(i -> i != Items.AIR);
    }

    /** "Tiny Stone". */
    public static Component name(final ResourceLocation kind) {
        return Component.translatable("dwindle.tiny.name", item(kind).map(i -> i.getName(new ItemStack(i))).orElseGet(() -> Component.literal(kind.toString())));
    }

    public Component name() {
        return name(kind);
    }

    boolean fits(final int more) {
        return more <= MOST - count;
    }

    Pile plus(final int more) {
        return new Pile(kind, count + more);
    }
}
