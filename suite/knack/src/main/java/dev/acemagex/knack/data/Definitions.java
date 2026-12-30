package dev.acemagex.knack.data;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.ToolType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;

/**
 * The two sets of definitions in one game, the server's and the client's, each named by its side and never by the
 * calling thread; and the one way both are read, knacks first and then tool types.
 */
public final class Definitions {

    private volatile KnackSet server = KnackSet.EMPTY;
    private volatile KnackSet client = KnackSet.EMPTY;
    /** The server's set before the last load, kept until the reload's OnDatapackSyncEvent (where Heddle ends runs), so a
     *  run whose file was removed still ends through its behaviour (suite/knack/docs/behaviours.md, the /reload row). */
    private volatile KnackSet previousServer;

    public KnackSet get(final LogicalSide side) {
        return side == LogicalSide.CLIENT ? client : server;
    }

    public void set(final LogicalSide side, final KnackSet set) {
        if (side == LogicalSide.CLIENT) {
            client = set;
        } else {
            previousServer = server;
            server = set;
        }
    }

    public java.util.Optional<KnackSet> previousServer() {
        return java.util.Optional.ofNullable(previousServer);
    }

    /** After the reload's ends were told. */
    public void dropPrevious() {
        previousServer = null;
    }

    /** The server stopped: its set goes too, or the next world's first load would keep it as the set before. */
    public void serverStopped() {
        server = KnackSet.EMPTY;
        previousServer = null;
    }

    /**
     * Reads every file: knacks, then tool types against the knacks accepted. A refused file is left out with its reason
     * in the set; the rest load.
     *
     * @param unread the refusals of files that could not be read at all, as {@link KnackSet#refused} keeps them
     * @param log takes each refusal and warning, as it should read in the log
     */
    public static KnackSet readAll(final Map<ResourceLocation, JsonElement> knackFiles, final Map<ResourceLocation, JsonElement> toolTypeFiles,
            final Map<String, String> unread, final ReadEnv env, final Consumer<String> log) {
        final Map<ResourceLocation, KnackDefinition<?>> knacks = new TreeMap<>();
        final Map<String, String> refused = new TreeMap<>(unread);
        for (final String why : refused.values()) log.accept("refused " + why);
        final List<String> warnings = new ArrayList<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(knackFiles).entrySet()) {
            final DataResult<KnackDefinition<?>> r = KnackReader.read(e.getKey(), e.getValue(), env);
            if (r.error().isPresent()) {
                refused.put("knack " + e.getKey(), r.error().get().message());
                log.accept("refused " + r.error().get().message());
            } else {
                knacks.put(e.getKey(), r.getOrThrow());
            }
        }
        final List<ToolType> toolTypes = new ArrayList<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(toolTypeFiles).entrySet()) {
            final DataResult<ToolType> r = ToolTypeReader.read(e.getKey(), e.getValue(), env, knacks, w -> {
                warnings.add(w);
                log.accept(w);
            });
            if (r.error().isPresent()) {
                refused.put("tool type " + e.getKey(), r.error().get().message());
                log.accept("refused " + r.error().get().message());
            } else {
                toolTypes.add(r.getOrThrow());
            }
        }
        final KnackSet set = new KnackSet(knacks, toolTypes, refused, warnings);
        for (final String same : set.sameOrder()) log.accept(same);
        return set;
    }
}
