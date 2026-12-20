package dev.acemagex.qualia.carry;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.effect.EffectReader;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * The carry rules a client holds (0.8.0), read from the {@code qualia:carry_files} channel against the client's
 * definitions, lazily, and read again whenever either changes. Only described, never run: a {@code number} entry's
 * formula is read as a stand-in. Common code: nothing here names a client class.
 */
public final class ClientCarry {

    private final Supplier<Optional<DefinitionsValue>> channel;
    private final Supplier<QualeSet> definitions;
    private volatile View view = new View(null, null, Map.of(), 0);

    private record View(DefinitionsValue source, QualeSet definitions, Map<ResourceLocation, CarryRule> byTarget, int refused) {
    }

    public ClientCarry(final Supplier<Optional<DefinitionsValue>> channel, final Supplier<QualeSet> definitions) {
        this.channel = channel;
        this.definitions = definitions;
    }

    /** The rule whose target is this recipe or process, if the client holds one. */
    public Optional<CarryRule> forTarget(final ResourceLocation target) {
        return Optional.ofNullable(current().byTarget().get(target));
    }

    /** Every rule the client holds, by target. */
    public Map<ResourceLocation, CarryRule> all() {
        return current().byTarget();
    }

    /** Leaving a world (B-114): drops the rules and what they were read from. */
    public void clearClient() {
        view = new View(null, null, Map.of(), 0);
    }

    /** Whether the client's view holds rules or a channel value from a world. */
    boolean holdsClient() {
        return view.source() != null || !view.byTarget().isEmpty() || view.definitions() != null || view.refused() != 0;
    }

    /** How many files the client could not read against its own definitions. */
    public int refused() {
        return current().refused();
    }

    private View current() {
        final Optional<DefinitionsValue> v = channel.get();
        final QualeSet defs = definitions.get();
        final View seen = view;
        if (v.isEmpty()) return seen.source() == null ? seen : (view = new View(null, defs, Map.of(), 0));
        if (seen.source() == v.get() && seen.definitions() == defs) return seen;
        final CarryReader reader = new CarryReader(defs.lookup(), s -> true, j -> DataResult.success(EffectReader.NOT_ON_CLIENT));
        final Map<ResourceLocation, JsonElement> files = new HashMap<>();
        for (final DefinitionsValue.Entry e : v.get().entries()) {
            try {
                files.put(e.id(), JsonParser.parseString(e.json()));
            } catch (final RuntimeException ignored) {
                // a file the client cannot parse is left out; the server read it, so this does not happen in practice
            }
        }
        final CarryRules.Loaded loaded = CarryRules.load(files, reader);
        final View made = new View(v.get(), defs, Map.copyOf(loaded.rules()), loaded.refused().size());
        view = made;
        return made;
    }
}
