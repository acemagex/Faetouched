package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a prop looks like without GeckoLib (H5): a block state's model, an item's model, or a model of its own. Drawn on
 * each client in the prop's posed frame (a block or a model's unit cube from 0 to 1; an item as
 * {@code ItemDisplayContext.NONE} draws it). Implemented by Heddle only.
 *
 * <p><b>Not frozen:</b> a switch over it needs a default branch. Stored with one key naming the case:
 * {@code { "block": { "Name": "<block>", "Properties"?: { ... } } }} (vanilla's block state form), {@code { "item": <one item> }}
 * (vanilla's single-item form; never air), {@code { "model": "<ns>:heddle_prop/<path>" }}
 * (the model file {@code assets/<ns>/models/heddle_prop/<path>.json}, which Heddle's client loads with every model in
 * that folder). The block and item forms reach the game's registries, so they are read only when used.
 *
 * <p>Since 0.10.0.
 */
public sealed interface PropModel {

    /** A block state's model, as the block itself is drawn (the drawing trial's pointed dripstone). */
    record Block(BlockState state) implements PropModel {
        public Block {
            Objects.requireNonNull(state, "state");
        }
    }

    /** An item's model (one item; the stack's components may change its model). */
    record Item(ItemStack stack) implements PropModel {
        public Item {
            if (Objects.requireNonNull(stack, "stack").isEmpty()) throw new IllegalArgumentException("an item prop names an item, not air or an empty stack");
            stack = stack.copyWithCount(1);
        }

        @Override
        public ItemStack stack() {
            return stack.copy();
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Item i && ItemStack.matches(stack, i.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    /** A model file of its own under {@code models/heddle_prop/}. */
    record Model(ResourceLocation id) implements PropModel {
        public Model {
            Objects.requireNonNull(id, "id");
            if (!id.getPath().startsWith(FOLDER + "/")) throw new IllegalArgumentException("a prop's own model lives under models/" + FOLDER + "/, not " + id);
        }
    }

    /** The folder under {@code models/} whose files Heddle's client loads as prop models. */
    String FOLDER = "heddle_prop";

    /** The stored form: exactly one of {@code block}, {@code item}, {@code model}. */
    Codec<PropModel> CODEC = new MapCodec<PropModel>() {
        @Override
        public <T> Stream<T> keys(final DynamicOps<T> ops) {
            return Stream.of("block", "item", "model").map(ops::createString);
        }

        @Override
        public <T> DataResult<PropModel> decode(final DynamicOps<T> ops, final MapLike<T> input) {
            final T block = input.get("block");
            final T item = input.get("item");
            final T model = input.get("model");
            final int named = (block != null ? 1 : 0) + (item != null ? 1 : 0) + (model != null ? 1 : 0);
            if (named != 1) return DataResult.error(() -> "a prop model names exactly one of block, item, model");
            if (block != null) return BlockState.CODEC.parse(ops, block).map(Block::new);
            if (item != null) return ItemStack.SINGLE_ITEM_CODEC.parse(ops, item).flatMap(s -> s.isEmpty()
                    ? DataResult.error(() -> "an item prop names an item, not air") : DataResult.success(new Item(s)));
            return ResourceLocation.CODEC.parse(ops, model).flatMap(id -> id.getPath().startsWith(FOLDER + "/")
                    ? DataResult.success(new Model(id)) : DataResult.error(() -> "a prop's own model lives under models/" + FOLDER + "/, not " + id));
        }

        @Override
        public <T> RecordBuilder<T> encode(final PropModel m, final DynamicOps<T> ops, final RecordBuilder<T> prefix) {
            return switch (m) {
                case Block b -> prefix.add("block", BlockState.CODEC.encodeStart(ops, b.state()));
                case Item i -> prefix.add("item", ItemStack.SINGLE_ITEM_CODEC.encodeStart(ops, i.stack()));
                case Model x -> prefix.add("model", ResourceLocation.CODEC.encodeStart(ops, x.id()));
            };
        }
    }.codec();

    /** The sent form: a type byte (0 block, 1 item, 2 model), then the case. */
    StreamCodec<RegistryFriendlyByteBuf, PropModel> STREAM_CODEC = StreamCodec.of((b, m) -> {
        switch (m) {
            case Block x -> {
                b.writeByte(0);
                ByteBufCodecs.idMapper(net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY).encode(b, x.state());
            }
            case Item x -> {
                b.writeByte(1);
                ItemStack.STREAM_CODEC.encode(b, x.stack());
            }
            case Model x -> {
                b.writeByte(2);
                ResourceLocation.STREAM_CODEC.encode(b, x.id());
            }
        }
    }, b -> {
        final int type = b.readByte();
        return switch (type) {
            case 0 -> new Block(ByteBufCodecs.idMapper(net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY).decode(b));
            case 1 -> new Item(ItemStack.STREAM_CODEC.decode(b));
            case 2 -> new Model(ResourceLocation.STREAM_CODEC.decode(b));
            default -> throw new IllegalArgumentException("a prop model of unknown type " + type);
        };
    });

    /** For a log line: what the model is. */
    default String describe() {
        return switch (this) {
            case Block b -> "block " + BuiltInRegistries.BLOCK.getKey(b.state().getBlock());
            case Item i -> "item " + BuiltInRegistries.ITEM.getKey(i.stack().getItem());
            case Model m -> "model " + m.id();
        };
    }
}
