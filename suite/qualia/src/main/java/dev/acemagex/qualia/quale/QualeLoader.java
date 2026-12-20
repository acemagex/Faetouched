package dev.acemagex.qualia.quale;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Quale;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import dev.acemagex.heddle.api.RuleReader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads every {@code data/<namespace>/qualia/quale/<path>.json} on each data load ({@code /reload} included). A file
 * that fails is refused whole, with one ERROR line naming it, and listed by {@code /qualia refused}; the rest load.
 */
public final class QualeLoader extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();
    /** Heddle's guidance for one channel's value. */
    public static final int SYNC_GUIDANCE = 64 * 1024;

    private final Definitions definitions;
    private final Supplier<RuleReader> rules;

    public QualeLoader(final Definitions definitions) {
        this(definitions, null);
    }

    /** @param rules Heddle's reader for this load's registries: an {@code on_death} outcome that does not read refuses its file (0.4.0) */
    public QualeLoader(final Definitions definitions, final Supplier<RuleReader> rules) {
        super(GSON, QualeReader.FOLDER);
        this.definitions = definitions;
        this.rules = rules;
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> files, final ResourceManager resources, final ProfilerFiller profiler) {
        final List<Quale> accepted = new ArrayList<>();
        final Map<ResourceLocation, String> refused = new TreeMap<>(QualeSet.ORDER);
        for (final Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            final ResourceLocation file = QualeReader.fileOf(e.getKey());
            final DataResult<Quale> r = definitions.reader().read(e.getKey(), file, e.getValue());
            if (r.error().isPresent()) {
                final String why = r.error().get().message();
                refused.put(file, why);
                LOG.error("Qualia: refused {}", why);
            } else {
                final Quale q = r.getOrThrow();
                final Optional<String> bad = rules == null ? Optional.empty() : deathOutcomeRefusal(q, file, rules.get()::outcome);
                if (bad.isPresent()) {
                    refused.put(file, bad.get());
                    LOG.error("Qualia: refused {}", bad.get());
                    continue;
                }
                accepted.add(q);
            }
        }
        final QualeSet set = new QualeSet(accepted);
        definitions.setServer(set, refused);
        final int bytes = syncSize(set);
        LOG.info("Qualia: {} quale(s) declared, {} file(s) refused; definitions to sync: {} bytes", set.size(), refused.size(), bytes);
        if (bytes > SYNC_GUIDANCE) {
            LOG.warn("Qualia: the definitions sent to clients are {} bytes, past Heddle's guidance of {} bytes for one channel; past 1,000,000 Heddle will not send them", bytes, SYNC_GUIDANCE);
        }
    }

    /**
     * Why a quale file is refused for its {@code on_death} outcome, or empty: the outcome must read with Heddle's reader
     * for this load (0.4.0). The message names the file.
     */
    public static Optional<String> deathOutcomeRefusal(final Quale q, final ResourceLocation file, final java.util.function.Function<JsonElement, DataResult<?>> outcomes) {
        final Optional<JsonElement> then = q.onDeath().then();
        if (then.isEmpty()) return Optional.empty();
        final DataResult<?> outcome = outcomes.apply(then.get());
        return outcome.error().map(e -> file + ": \"on_death\": \"then\": " + e.message());
    }

    /** About what the channel's value takes on the wire: each ID and JSON as UTF-8, with a few bytes of lengths. */
    public static int syncSize(final QualeSet set) {
        int n = 5;
        for (final DefinitionsValue.Entry e : Definitions.toValue(set).entries()) {
            n += e.id().toString().getBytes(StandardCharsets.UTF_8).length + e.json().getBytes(StandardCharsets.UTF_8).length + 6;
        }
        return n;
    }
}
