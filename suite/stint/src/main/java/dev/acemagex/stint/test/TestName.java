package dev.acemagex.stint.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.stint.api.StintApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * {@code stint:test_name} (0.14.0, under {@code -Dstint.test=true} only): a Heddle outcome that calls each output it is
 * handed by the item under the subject {@code wood}, or under the one its setting {@code of} names (0.19.0), so a row sees a
 * result changed by what was used, with no Qualia present. {@link #READ} keeps the names, for a yield that is handed nothing. Internal: test only.
 */
public final class TestName implements OutcomeType {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_name");
    /** What it read since a row last emptied this. Server thread. */
    static final List<String> READ = new ArrayList<>();
    /** 0.23.0: says once, the next time it runs, that the stint is not paid. */
    static boolean unpaid;
    /** Run right after it has said so. */
    static Runnable ends;

    @Override
    public DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String k : settings.keySet()) if (!Set.of("type", "subject", "of").contains(k)) return DataResult.error(() -> "stint:test_name has no setting " + k);
        final JsonObject source = settings.deepCopy();
        final String of = settings.has("of") ? settings.get("of").getAsString() : "wood";
        return DataResult.success(new Outcome() {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                final String name = ctx.subject(of).flatMap(Subject::item).map(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()).orElse("nothing");
                READ.add(name);
                for (final ItemStack s : outputs.items()) s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
                if (!unpaid) return;
                unpaid = false;
                ctx.target().ifPresent(t -> StintApi.stints().unpaid(t.identity()));
                if (ends != null) ends.run();
            }

            @Override
            public JsonElement source() {
                return source;
            }
        });
    }
}
