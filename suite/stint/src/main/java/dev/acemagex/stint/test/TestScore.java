package dev.acemagex.stint.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code stint:test_score} (0.8.0, under {@code -Dstint.test=true} only): a Heddle outcome that keeps the score a yield
 * hands it, by the target's identity key, so a row reads what a vein's Cut would be set from with no Qualia present.
 * Takes no settings. Internal: test only.
 */
public final class TestScore implements OutcomeType {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_score");
    /** Each target's last score; empty where the yield had none. */
    public static final Map<String, OptionalDouble> SCORES = new ConcurrentHashMap<>();
    /** 0.11.0: how often each target's yield ran. */
    public static final Map<String, Integer> CALLS = new ConcurrentHashMap<>();

    @Override
    public DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String k : settings.keySet()) if (!k.equals("type")) return DataResult.error(() -> "stint:test_score takes no settings: " + k);
        final JsonObject source = settings.deepCopy();
        return DataResult.success(new Outcome() {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                ctx.target().ifPresent(t -> SCORES.put(t.identity().asKey(), ctx.score()));
                ctx.target().ifPresent(t -> CALLS.merge(t.identity().asKey(), 1, Integer::sum));
            }

            @Override
            public JsonElement source() {
                return source;
            }
        });
    }
}
