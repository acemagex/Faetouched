package dev.acemagex.nock.arrow;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Flight;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

/**
 * {@code nock:fletch}: writes what the arrows about to be given are made of, and how true, on every one of Nock's arrows among them. It reads
 * the stint's inputs named {@code head}, {@code wood} and {@code feathers}, and its score. It has no settings. Of an input laid as several stacks
 * Stint hands over the first, so a sequence that takes more than one of a part makes a mixed sheaf of the first kind.
 */
record Fletch(JsonElement source) implements Outcome {

    static final ResourceLocation ID = Nock.id("fletch");
    private static final Logger LOG = LogUtils.getLogger();

    static DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "nock:fletch: unknown setting \"" + key + "\" (it has none)");
        }
        return DataResult.success(new Fletch(settings.deepCopy()));
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        final Optional<ResourceLocation> head = item(ctx, "head");
        final Optional<ResourceLocation> wood = item(ctx, "wood");
        final Optional<ResourceLocation> feathers = item(ctx, "feathers");
        if (head.isEmpty() || wood.isEmpty() || feathers.isEmpty()) {
            LOG.warn("nock:fletch: the inputs named head, wood and feathers are not all there ({}, {}, {}), so these arrows say nothing of what they are made of", head, wood, feathers);
            return;
        }
        final Made made = new Made(head.get(), wood.get(), feathers.get(), Flight.grade(ctx.score().orElse(0)));
        for (int i = 0; i < outputs.items().size(); i++) write(outputs.items().get(i), made);
        for (final String name : outputs.names()) outputs.item(name).ifPresent(stack -> write(stack, made));
    }

    private static void write(final ItemStack stack, final Made made) {
        if (stack.is(Arrows.ARROW)) stack.set(Arrows.MADE.get(), made);
    }

    private static Optional<ResourceLocation> item(final RuleContext ctx, final String name) {
        return ctx.focus(name).flatMap(RuleContext::item).map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
