package dev.acemagex.instinct.client.show;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.show.Layer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** What a player chose to see, kept on their own computer in {@code config/instinct-show.json}. */
final class ShowChoice {
    private static final Logger LOG = LogUtils.getLogger();

    private final Path file = FMLPaths.CONFIGDIR.get().resolve("instinct-show.json");
    int layers = Layer.FIRST;
    boolean near;

    ShowChoice() {
        if (!Files.exists(file)) return;
        try {
            final JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            int on = 0;
            for (final JsonElement e : o.getAsJsonArray("layers")) for (final Layer l : Layer.values()) if (l.word().equals(e.getAsString())) on |= l.bit();
            near = o.get("near").getAsBoolean();
            layers = on;
        } catch (final IOException | RuntimeException ex) {
            LOG.warn("Instinct: {} can't be read, so the debug view begins as new: {}", file, ex.toString());
        }
    }

    void set(final int now, final boolean around) {
        layers = now;
        near = around;
        final JsonArray on = new JsonArray();
        for (final Layer l : Layer.values()) if (l.in(layers)) on.add(l.word());
        final JsonObject o = new JsonObject();
        o.add("layers", on);
        o.addProperty("near", near);
        try {
            Files.writeString(file, o.toString(), StandardCharsets.UTF_8);
        } catch (final IOException ex) {
            LOG.warn("Instinct: {} can't be written, so what is shown is forgotten as the game ends: {}", file, ex.toString());
        }
    }
}
