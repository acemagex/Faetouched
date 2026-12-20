package dev.acemagex.qualia.quale;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What the {@code qualia:definitions} sync channel carries: each accepted quale's ID and its file's JSON, compacted.
 * A client reads each again with its own shape types.
 */
public record DefinitionsValue(List<Entry> entries) {

    /** The longest JSON one definition may be, in characters. */
    public static final int MAX_JSON = 262_144;

    public static final StreamCodec<ByteBuf, DefinitionsValue> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(ArrayList::new, Entry.STREAM_CODEC), DefinitionsValue::entries, DefinitionsValue::new);

    public DefinitionsValue {
        entries = List.copyOf(entries);
    }

    /** One definition. */
    public record Entry(ResourceLocation id, String json) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Entry::id, ByteBufCodecs.stringUtf8(MAX_JSON), Entry::json, Entry::new);
    }
}
