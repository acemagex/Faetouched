package dev.acemagex.qualia.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/** What Qualia's four rule types share: reading {@code quale} and {@code carrier}, choosing a carrier, logging once. */
final class RuleSupport {

    static final Logger LOG = LogUtils.getLogger();
    /** Lines already logged, keyed by text and the definitions' generation, so a rule run every tick logs once per load. */
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private RuleSupport() {
    }

    /** {@code quale}: a required ID. */
    static DataResult<ResourceLocation> quale(final JsonObject settings) {
        final JsonElement e = settings.get("quale");
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) return DataResult.error(() -> "quale: required, a quale's ID");
        final ResourceLocation id = ResourceLocation.tryParse(e.getAsString());
        if (id == null || !e.getAsString().contains(":")) return DataResult.error(() -> "quale: \"" + e.getAsString() + "\" is not a quale ID (namespace:path)");
        return DataResult.success(id);
    }

    /** {@code carrier} of a rule that writes: optional, item, fluid or entity. Gas in the world is written by its engine alone. */
    static DataResult<Optional<Carrier>> writtenCarrier(final JsonObject settings) {
        final DataResult<Optional<Carrier>> c = carrier(settings);
        if (c.result().flatMap(x -> x).filter(x -> x == Carrier.GAS).isPresent()) return DataResult.error(() -> "carrier: item, fluid or entity, not gas: no rule writes gas");
        return c;
    }

    /** {@code carrier} of a rule that reads: optional, any of the four. A gas is read off the context's fluid stack. */
    static DataResult<Optional<Carrier>> carrier(final JsonObject settings) {
        final JsonElement e = settings.get("carrier");
        if (e == null) return DataResult.success(Optional.empty());
        final Optional<Carrier> c = e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? Carrier.byId(e.getAsString()) : Optional.empty();
        if (c.isEmpty()) return DataResult.error(() -> "carrier: item, fluid, gas or entity, not " + e);
        return DataResult.success(c);
    }

    /** Whether the rule names the item as its carrier, and so reads that one stack, with the quale's definition. */
    static boolean namesItem(final JsonObject settings) {
        return carrier(settings).result().flatMap(c -> c).filter(c -> c == Carrier.ITEM).isPresent();
    }

    /**
     * The carrier a quantity or a condition reads: the named one; else the one kind the quale lists among item, fluid
     * and entity, if it lists one; else, among the kinds it lists, the context's item, fluid, entity, the first present;
     * else 0.3.0's own step unchanged: the context's item when it has one, else its fluid. The entity is chosen only for
     * a quale that lists it, so a quale written for 0.3.0 answers as before on every context
     * (knowledge/archive/suite-api-sketches/qualia/api-sketch-0.4.md, choice 5). Gas is chosen only for a quale that lists nothing else (0.11.0).
     */
    static Carrier readCarrier(final Optional<Carrier> named, final Quale quale, final RuleContext ctx) {
        if (named.isPresent()) return named.get();
        final boolean item = quale.carries(Carrier.ITEM);
        final boolean fluid = quale.carries(Carrier.FLUID);
        final boolean entity = quale.carries(Carrier.ENTITY);
        final int listed = (item ? 1 : 0) + (fluid ? 1 : 0) + (entity ? 1 : 0);
        if (listed == 0 && quale.carries(Carrier.GAS)) return Carrier.GAS;
        if (listed == 1) return item ? Carrier.ITEM : fluid ? Carrier.FLUID : Carrier.ENTITY;
        if (item && QualiaCore.stackOf(ctx, Carrier.ITEM).isPresent()) return Carrier.ITEM;
        if (fluid && QualiaCore.stackOf(ctx, Carrier.FLUID).isPresent()) return Carrier.FLUID;
        if (entity && QualiaCore.stackOf(ctx, Carrier.ENTITY).isPresent()) return Carrier.ENTITY;
        return QualiaCore.stackOf(ctx, Carrier.ITEM).isPresent() ? Carrier.ITEM : Carrier.FLUID;
    }

    /** One line per text and load of the definitions. */
    static void once(final int generation, final String level, final String text) {
        if (!LOGGED.add(generation + "|" + text)) return;
        if (level.equals("warn")) LOG.warn(text);
        else LOG.error(text);
    }

    /** The quale for the context's side, logging once when it is not declared. */
    static Optional<Quale> resolve(final QualiaCore core, final ResourceLocation id, final RuleContext ctx, final String rule) {
        final Optional<Quale> q = core.set(ctx).get(id);
        if (q.isEmpty()) once(core.definitions().serverGeneration(), "error", "Qualia: a " + rule + " rule names " + id + ", which is not declared; it answers as a stand-in until it is");
        return q;
    }
}
