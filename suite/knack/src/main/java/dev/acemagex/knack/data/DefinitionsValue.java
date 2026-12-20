package dev.acemagex.knack.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.ToolType;
import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What the {@code knack:definitions} sync channel carries: {@code {format, knacks: {id: json}, tool_types: {id: json}}},
 * each file as the server accepted it without its server-only parts (each cost's amount, and {@code on_activate}).
 * A client re-reads each with the same readers (api-sketch-0.1.md, section 4.3).
 */
public record DefinitionsValue(int format, Map<ResourceLocation, String> knacks, Map<ResourceLocation, String> toolTypes) {

    /** The channel's format: a client that reads a newer one holds no definitions rather than misread them. */
    public static final int FORMAT = 1;
    /** Heddle sends no value whose encoding passes 1,000,000 bytes, so no one file can be longer. */
    public static final int MAX_JSON = 1_000_000;
    /** Knack warns past this many bytes: Heddle asks a channel's value to stay under 64 KiB. */
    public static final int WARN_BYTES = 48 * 1024;
    public static final DefinitionsValue EMPTY = new DefinitionsValue(FORMAT, Map.of(), Map.of());

    private static final StreamCodec<ByteBuf, Map<ResourceLocation, String>> FILES = ByteBufCodecs.map(LinkedHashMap::new,
            ResourceLocation.STREAM_CODEC, ByteBufCodecs.stringUtf8(MAX_JSON));

    public static final StreamCodec<ByteBuf, DefinitionsValue> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DefinitionsValue::format, FILES, DefinitionsValue::knacks, FILES, DefinitionsValue::toolTypes,
            DefinitionsValue::new);

    public DefinitionsValue {
        knacks = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(new TreeMap<>(knacks)));
        toolTypes = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(new TreeMap<>(toolTypes)));
    }

    /** Whether this Knack reads the value: a newer format is held as none rather than misread. */
    public boolean readable() {
        return format <= FORMAT;
    }

    /** The value a server sends: every accepted file, knacks without their server-only parts, in ID order. */
    public static DefinitionsValue of(final KnackSet set) {
        final Map<ResourceLocation, String> knacks = new TreeMap<>();
        for (final KnackDefinition<?> d : set.knacks().values()) knacks.put(d.id(), stripped(d.source()).toString());
        final Map<ResourceLocation, String> tools = new TreeMap<>();
        for (final ToolType t : set.toolTypes()) tools.put(t.id(), t.source().toString());
        return new DefinitionsValue(FORMAT, knacks, tools);
    }

    /** A knack file without each cost's {@code amount} (the {@code when} stays) and without {@code on_activate}. */
    public static JsonObject stripped(final JsonObject source) {
        final JsonObject out = source.deepCopy();
        out.remove("on_activate");
        final JsonElement cost = out.get("cost");
        if (cost != null && cost.isJsonObject()) cost.getAsJsonObject().remove("amount");
        if (cost != null && cost.isJsonArray()) {
            final JsonArray a = cost.getAsJsonArray();
            for (final JsonElement e : a) if (e.isJsonObject()) e.getAsJsonObject().remove("amount");
        }
        return out;
    }

    /** What the value takes on the wire: encoded with the channel's own codec, as Heddle encodes it. */
    public int bytes() {
        final io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        try {
            STREAM_CODEC.encode(buf, this);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }

    /** The files, parsed back for the readers. */
    public static Map<ResourceLocation, JsonElement> parsed(final Map<ResourceLocation, String> files) {
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, String> e : files.entrySet()) out.put(e.getKey(), JsonParser.parseString(e.getValue()));
        return out;
    }

    /** The warning for a value this big, or null under {@link #WARN_BYTES}. */
    public static String sizeWarning(final int bytes) {
        if (bytes <= WARN_BYTES) return null;
        return "knack definitions are " + (bytes + 1023) / 1024 + " KiB; a Heddle channel should stay under 64 KiB, and past 1,000,000 bytes"
                + " Heddle sends none: joining players get no knack and connected ones keep the old set";
    }
}
