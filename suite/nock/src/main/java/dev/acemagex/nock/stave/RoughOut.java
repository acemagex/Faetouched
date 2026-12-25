package dev.acemagex.nock.stave;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import java.util.Optional;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * {@code nock:rough_out}: makes a rough bow of every stave about to be given. All that was put on the stave stays on it.
 *
 * @param evenness how much closer to even the limbs start, from 0 to 1, asked about the stave as the context's item. Above 0 the limbs are made here; else
 *     the bow gets its own when it is first laid on a stick.
 */
record RoughOut(Optional<Quantity> evenness, JsonElement source) implements Outcome {

    static final ResourceLocation ID = Nock.id("rough_out");
    private static final String EVENNESS = "evenness";

    static DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type") && !key.equals(EVENNESS)) return DataResult.error(() -> "nock:rough_out: unknown setting \"" + key + "\" (it has " + EVENNESS + " alone)");
        }
        if (!settings.has(EVENNESS)) return DataResult.success(new RoughOut(Optional.empty(), settings.deepCopy()));
        return reader.quantity(settings.get(EVENNESS)).mapError(e -> "nock:rough_out: " + EVENNESS + ": " + e).map(q -> new RoughOut(Optional.of(q), settings.deepCopy()));
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        outputs.items().replaceAll(stack -> StaveTarget.is(stack) ? made(ctx, stack) : stack);
    }

    private ItemStack made(final RuleContext ctx, final ItemStack stack) {
        final ItemStack bow = stack.transmuteCopy(NockItems.ROUGH_BOW);
        final double even = evenness.map(q -> Math.clamp(q.value(ctx.toBuilder().item(stack).build()), 0, 1)).orElse(0.0);
        if (even > 0) bow.set(NockItems.BOW.get(), Bow.rough(new Random(ctx.random().nextLong()), Figures.PLACEHOLDER).evened(even));
        return bow;
    }
}
