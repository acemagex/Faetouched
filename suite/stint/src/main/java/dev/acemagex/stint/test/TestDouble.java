package dev.acemagex.stint.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * {@code stint:test_double} (0.7.0, under {@code -Dstint.test=true} only): a Heddle outcome that doubles the count of
 * every stack it is handed, so the remains row proves a sequence's {@code remains.run} runs over the stacks before they
 * are given. Takes no settings. Internal: test only.
 */
public final class TestDouble implements OutcomeType {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_double");

    @Override
    public DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String k : settings.keySet()) if (!k.equals("type")) return DataResult.error(() -> "stint:test_double takes no settings: " + k);
        final JsonObject source = settings.deepCopy();
        return DataResult.success(new Outcome() {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                for (final ItemStack st : outputs.items()) if (!st.isEmpty()) st.setCount(Math.min(st.getMaxStackSize(), st.getCount() * 2));
            }

            @Override
            public JsonElement source() {
                return source;
            }
        });
    }
}
