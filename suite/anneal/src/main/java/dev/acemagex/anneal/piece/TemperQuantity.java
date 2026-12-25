package dev.acemagex.anneal.piece;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.Anneal;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code anneal:temper}: which temper colour the context's piece shows, counted from 1 in its metal's list; 0 when it is no
 * piece, is not hard or shows none. What a work's {@code finish} makes of its temper.
 */
public final class TemperQuantity implements QuantityType {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, "temper");

    @Override
    public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "anneal:temper: unknown setting \"" + key + "\" (it has none)");
        }
        return DataResult.success(new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return ctx.item().flatMap(stack -> Reading.inAir(AnnealData.of(ctx.level()), stack, ctx.level().getGameTime())).map(r -> r.temper() + 1).orElse(0);
            }

            @Override
            public JsonElement source() {
                return settings;
            }
        });
    }
}
