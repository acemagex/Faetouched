package dev.acemagex.stint.api;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.RuleReader;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * What a step type reads its settings from: the step's JSON object with Stint's own keys taken out (a copy), Heddle's
 * rule reader for this data load, and where the step sits, for messages. Read it by accessor, never by a record pattern:
 * a component may be added in a minor release.
 */
public record StepSettings(JsonObject json, RuleReader rules, ResourceLocation sequence, String step) {

    public StepSettings {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(sequence, "sequence");
        Objects.requireNonNull(step, "step");
        json = json.deepCopy();
    }

    @Override
    public JsonObject json() {
        return json.deepCopy();
    }
}
