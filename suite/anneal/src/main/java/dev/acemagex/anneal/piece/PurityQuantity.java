package dev.acemagex.anneal.piece;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.Anneal;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import net.minecraft.resources.ResourceLocation;

/** {@code anneal:purity}: how clean the metal of the context's item was smelted, 0 to 100; 0 for metal no bloomery made. What a work's {@code finish} makes of it. */
public final class PurityQuantity implements QuantityType {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, "purity");

    @Override
    public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "anneal:purity: unknown setting \"" + key + "\" (it has none)");
        }
        return DataResult.success(new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return ctx.item().map(stack -> stack.getOrDefault(AnnealItems.PURITY.get(), 0)).orElse(0);
            }

            @Override
            public JsonElement source() {
                return settings;
            }
        });
    }
}
