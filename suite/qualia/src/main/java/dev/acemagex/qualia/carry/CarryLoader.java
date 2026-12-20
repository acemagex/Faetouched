package dev.acemagex.qualia.carry;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import dev.acemagex.qualia.quale.Definitions;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads every {@code data/<namespace>/qualia/carry/<path>.json} on each data load. Added right after the quale files'
 * listener, so it applies after them (listeners apply one after another, in the order added) and checks each rule
 * against the qualia of the same load.
 */
public final class CarryLoader extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    private final Definitions definitions;
    private final CarryRules rules;

    private final java.util.function.Supplier<dev.acemagex.heddle.api.RuleReader> heddle;

    public CarryLoader(final Definitions definitions, final CarryRules rules) {
        this(definitions, rules, null);
    }

    /** @param heddle Heddle's reader for this load's registries, for {@code number} entries (0.4.0) */
    public CarryLoader(final Definitions definitions, final CarryRules rules, final java.util.function.Supplier<dev.acemagex.heddle.api.RuleReader> heddle) {
        super(GSON, CarryReader.FOLDER);
        this.definitions = definitions;
        this.rules = rules;
        this.heddle = heddle;
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> files, final ResourceManager resources, final ProfilerFiller profiler) {
        final CarryReader reader = heddle == null ? new CarryReader(definitions.server().lookup(), Carrying::isRegistered)
                : new CarryReader(definitions.server().lookup(), Carrying::isRegistered, heddle.get()::quantity);
        final CarryRules.Loaded loaded = CarryRules.load(files, reader);
        loaded.refused().forEach((file, why) -> LOG.error("Qualia: refused {}", why));
        rules.set(loaded);
        LOG.info("Qualia: {} carry rule(s) loaded, {} file(s) refused", loaded.rules().size(), loaded.refused().size());
    }
}
