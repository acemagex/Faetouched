package dev.acemagex.qualia.effect;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.qualia.quale.Definitions;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Reads every {@code data/<namespace>/qualia/effect/<path>.json} on each data load. Added after the quale files'
 * listener (and the rules'), so each file is checked against the qualia of the same load.
 */
public final class EffectLoader extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    private final Definitions definitions;
    private final Effects effects;
    private final Supplier<RuleReader> heddle;

    public EffectLoader(final Definitions definitions, final Effects effects, final Supplier<RuleReader> heddle) {
        super(GSON, EffectReader.FOLDER);
        this.definitions = definitions;
        this.effects = effects;
        this.heddle = heddle;
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> files, final ResourceManager resources, final ProfilerFiller profiler) {
        final RuleReader reader = heddle.get();
        final var ops = reader.registries().createSerializationContext(JsonOps.INSTANCE);
        final EffectFiles.Loaded loaded = EffectFiles.load(files, new EffectReader(definitions.server().lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey,
                BuiltInRegistries.ITEM::containsKey, BuiltInRegistries.ATTRIBUTE::containsKey, BuiltInRegistries.MOB_EFFECT::containsKey,
                json -> particle(ops, json), reader::quantity));
        loaded.refused().forEach((file, why) -> LOG.error("Qualia: refused {}", why));
        effects.setServer(loaded);
        LOG.info("Qualia: {} effect file(s) loaded, {} refused", loaded.files().size(), loaded.refused().size());
    }

    /** Reads a file given as text, as if loaded under that name, applying nothing (the check command). */
    public static DataResult<EffectFile> check(final Definitions definitions, final RuleReader reader, final ResourceLocation id, final JsonElement json) {
        final var ops = reader.registries().createSerializationContext(JsonOps.INSTANCE);
        return new EffectReader(definitions.server().lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey, BuiltInRegistries.ITEM::containsKey,
                BuiltInRegistries.ATTRIBUTE::containsKey, BuiltInRegistries.MOB_EFFECT::containsKey,
                j -> particle(ops, j), reader::quantity).read(id, EffectReader.fileOf(id), json);
    }

    /**
     * A particle as data writes it: a type's ID alone, or an object with its {@code type} and options. The game's codec
     * dispatches on {@code type}, so a bare ID is read as {@code {"type": id}}.
     */
    public static DataResult<ParticleOptions> particle(final DynamicOps<JsonElement> ops, final JsonElement json) {
        JsonElement j = json;
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            final JsonObject o = new JsonObject();
            o.add("type", json);
            j = o;
        }
        return ParticleTypes.CODEC.parse(ops, j).map(p -> (ParticleOptions) p);
    }
}
