package dev.acemagex.qualia.life;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.qualia.quale.Definitions;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads every {@code data/<namespace>/qualia/breeding/<path>.json} (or {@code .../qualia/spawn/}) on each data load: one
 * listener per kind. Added after the quale files' listener, so each rule is checked against the qualia of the same load.
 */
public final class LifeLoader extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    private final LifeRule.Kind kind;
    private final Definitions definitions;
    private final LifeRules rules;
    private final Supplier<RuleReader> heddle;

    public LifeLoader(final LifeRule.Kind kind, final Definitions definitions, final LifeRules rules, final Supplier<RuleReader> heddle) {
        super(GSON, kind.folder());
        this.kind = kind;
        this.definitions = definitions;
        this.rules = rules;
        this.heddle = heddle;
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> files, final ResourceManager resources, final ProfilerFiller profiler) {
        final RuleReader reader = heddle.get();
        final LifeRules.Loaded loaded = LifeRules.load(kind, files, new LifeReader(definitions.server().lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey,
                reader::outcome, reader::quantity));
        loaded.refused().forEach((file, why) -> LOG.error("Qualia: refused {}", why));
        rules.set(kind, loaded);
        LOG.info("Qualia: {} {} rule(s) loaded, {} file(s) refused", loaded.rules().size(), kind.name().toLowerCase(java.util.Locale.ROOT), loaded.refused().size());
    }
}
