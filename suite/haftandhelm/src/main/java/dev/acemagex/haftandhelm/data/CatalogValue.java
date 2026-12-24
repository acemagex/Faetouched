package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What the server sends clients of its files: parts, tools and mends, as accepted, which a client reads again with the same readers.
 * Causes stay on the server.
 */
public record CatalogValue(Map<ResourceLocation, String> parts, Map<ResourceLocation, String> tools, Map<ResourceLocation, String> mends) {

    private static final StreamCodec<ByteBuf, Map<ResourceLocation, String>> FILES = ByteBufCodecs.map(
            n -> new TreeMap<>(), ResourceLocation.STREAM_CODEC, ByteBufCodecs.stringUtf8(1_000_000));

    public static final StreamCodec<ByteBuf, CatalogValue> STREAM_CODEC = StreamCodec.composite(
            FILES, CatalogValue::parts, FILES, CatalogValue::tools, FILES, CatalogValue::mends, CatalogValue::new);

    public static CatalogValue of(final Catalog catalog) {
        return new CatalogValue(texts(catalog.parts(), Part::source), texts(catalog.tools(), Tool::source), texts(catalog.mends(), Mend::source));
    }

    public Catalog.Files files() {
        return new Catalog.Files(parsed(parts), parsed(tools), parsed(mends), Map.of(), Map.of());
    }

    private static <T> Map<ResourceLocation, String> texts(final Map<ResourceLocation, T> all, final Function<T, JsonObject> source) {
        final Map<ResourceLocation, String> out = new TreeMap<>();
        all.forEach((id, x) -> out.put(id, source.apply(x).toString()));
        return out;
    }

    private static Map<ResourceLocation, JsonElement> parsed(final Map<ResourceLocation, String> texts) {
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        texts.forEach((id, text) -> out.put(id, JsonParser.parseString(text)));
        return out;
    }
}
