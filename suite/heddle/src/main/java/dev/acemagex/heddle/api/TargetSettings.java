package dev.acemagex.heddle.api;

import com.google.gson.JsonObject;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * What a kind is handed to parse: its own ID, the settings object (only the kind's own keys: {@link Targets#read} leaves
 * out {@code "kind"} and the caller's keys, so a kind refuses a key it does not know), and a rule reader for any rules
 * inside. The object is a copy the kind may keep.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public record TargetSettings(ResourceLocation kind, JsonObject json, RuleReader reader) {
    public TargetSettings {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(reader, "reader");
    }
}
