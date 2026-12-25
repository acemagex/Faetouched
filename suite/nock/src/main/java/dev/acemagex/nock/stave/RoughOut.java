package dev.acemagex.nock.stave;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** {@code nock:rough_out}: makes a rough bow of every stave about to be given. All that was put on the stave stays on it. It has no settings. */
record RoughOut(JsonElement source) implements Outcome {

    static final ResourceLocation ID = Nock.id("rough_out");

    static DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "nock:rough_out: unknown setting \"" + key + "\" (it has none)");
        }
        return DataResult.success(new RoughOut(settings.deepCopy()));
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        outputs.items().replaceAll(stack -> StaveTarget.is(stack) ? stack.transmuteCopy(NockItems.ROUGH_BOW) : stack);
    }
}
