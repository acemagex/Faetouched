package dev.acemagex.qualia.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:quale}, a quantity: the quale's value on the context's carrier, through the shape's reading as a
 * number; the default when the carrier stores none (never zero). An undeclared quale answers 0, logged once per load.
 */
public final class QualeQuantity implements Quantity {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("qualia", "quale");

    private final QualiaCore core;
    private final JsonObject source;
    private final ResourceLocation quale;
    private final Optional<Carrier> carrier;

    private QualeQuantity(final QualiaCore core, final JsonObject source, final ResourceLocation quale, final Optional<Carrier> carrier) {
        this.core = core;
        this.source = source.deepCopy();
        this.quale = quale;
        this.carrier = carrier;
    }

    public static QuantityType type(final QualiaCore core) {
        return new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
                final DataResult<ResourceLocation> q = RuleSupport.quale(settings);
                if (q.error().isPresent()) return q.map(x -> null);
                final DataResult<Optional<Carrier>> c = RuleSupport.carrier(settings);
                if (c.error().isPresent()) return c.map(x -> null);
                return DataResult.success(new QualeQuantity(core, settings, q.getOrThrow(), c.getOrThrow()));
            }

            /** Answers on a client (B-114, H8): reads a stack's component or an entity's synced attachment and the synced definitions, with no random draw. */
            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }

            /** 0.10.0: with the item named as its carrier. With none named the quale chooses, and it may choose the fluid or the entity. */
            @Override
            public boolean readsStackAlone(final JsonObject settings) {
                return RuleSupport.namesItem(settings);
            }
        };
    }

    @Override
    public double value(final RuleContext ctx) {
        final Optional<Quale> q = RuleSupport.resolve(core, quale, ctx, ID.toString());
        if (q.isEmpty()) return 0.0;
        final Carrier kind = RuleSupport.readCarrier(carrier, q.get(), ctx);
        final Optional<?> stack = QualiaCore.stackOf(ctx, kind);
        final int stored = stack.isPresent() ? core.read(stack.get(), kind, q.get()) : q.get().defaultValue();
        return q.get().shape().read(stored);
    }

    @Override
    public JsonElement source() {
        return source.deepCopy();
    }
}
