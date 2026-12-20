package dev.acemagex.qualia.quale;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Quale;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.slf4j.Logger;
import net.minecraft.resources.ResourceLocation;

/**
 * Both sides' declared qualia. The server's set is what its reload listener accepted; the client's is rebuilt from
 * the sync channel's value whenever that value object changes, and is empty when the channel holds none (before the
 * first sync, and after leaving a world, when Heddle clears it). Qualia keeps no copy of its own on the client, so a
 * later join never sees the last world's definitions.
 */
public final class Definitions {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();

    private final QualeReader reader;
    private final Supplier<Optional<DefinitionsValue>> clientValue;

    private volatile QualeSet server = QualeSet.EMPTY;
    private volatile Map<ResourceLocation, String> refused = Map.of();
    private volatile int serverGeneration;

    /** True from the start of a data load until the quale files have been read: no rule is checked against the old set then. */
    private volatile boolean reloading;

    /** The client's set and the channel value it was read from, in one holder, so a reader never pairs one with the other's. */
    private volatile ClientView client = new ClientView(null, QualeSet.EMPTY);

    private record ClientView(Object source, QualeSet set) {
    }

    /**
     * @param clientValue the channel's client value: on a dedicated server always empty
     */
    public Definitions(final QualeReader reader, final Supplier<Optional<DefinitionsValue>> clientValue) {
        this.reader = reader;
        this.clientValue = clientValue;
    }

    public QualeReader reader() {
        return reader;
    }

    /** Called by the reload listener with what it accepted and refused. */
    public void setServer(final QualeSet accepted, final Map<ResourceLocation, String> refusedFiles) {
        this.server = accepted;
        this.refused = Map.copyOf(refusedFiles);
        this.serverGeneration++;
        this.reloading = false;
    }

    /**
     * A data load starts (at server start and on {@code /reload}): until the quale files are read, rules read now (in
     * vanilla's listeners, or in any listener's prepare step) are not checked against the previous load's set.
     */
    public void beginReload() {
        this.reloading = true;
    }

    /** The server stopped: no set outlives it (so a second world in single-player starts from none). */
    public void clearServer() {
        this.server = QualeSet.EMPTY;
        this.refused = Map.of();
        this.serverGeneration++;
        this.reloading = false;
    }

    public QualeSet server() {
        return server;
    }

    /**
     * The set a rule is checked against when it is read: the server's, or none while a data load has not yet read the
     * quale files (such a rule is then checked at its first answer).
     */
    public QualeSet forReadCheck() {
        return reloading ? QualeSet.EMPTY : server;
    }

    /** Files refused at the last load, each with its reason. */
    public Map<ResourceLocation, String> refused() {
        return new TreeMap<>(refused);
    }

    /** Goes up at every load of the server's definitions. */
    public int serverGeneration() {
        return serverGeneration;
    }

    /** The client's set, rebuilt when the channel's value changes. */
    public QualeSet client() {
        final Optional<DefinitionsValue> v = clientValue.get();
        if (v.isEmpty()) {
            client = new ClientView(null, QualeSet.EMPTY);
            return QualeSet.EMPTY;
        }
        final DefinitionsValue value = v.get();
        final ClientView seen = client;
        if (seen.source() == value) return seen.set();
        final QualeSet made = fromValue(value);
        client = new ClientView(value, made);
        return made;
    }

    /** Leaving a world (B-114): drops the client's set and the channel value it was read from. */
    public void clearClient() {
        client = new ClientView(null, QualeSet.EMPTY);
    }

    /** Whether the client's view holds a set read from a channel value. */
    boolean holdsClient() {
        return client.source() != null;
    }

    /** The set for one side. */
    public QualeSet side(final boolean clientSide) {
        return clientSide ? client() : server();
    }

    /** The server's set as the channel's value. */
    public static DefinitionsValue toValue(final QualeSet set) {
        final List<DefinitionsValue.Entry> entries = new ArrayList<>();
        for (final Quale q : set.all()) entries.add(new DefinitionsValue.Entry(q.id(), GSON.toJson(q.source())));
        return new DefinitionsValue(entries);
    }

    /** A channel value read back with this side's shape types; a definition it cannot read is left out, logged. */
    public QualeSet fromValue(final DefinitionsValue value) {
        final List<Quale> qualia = new ArrayList<>();
        for (final DefinitionsValue.Entry e : value.entries()) {
            final DataResult<Quale> r;
            try {
                r = reader.read(e.id(), QualeReader.fileOf(e.id()), JsonParser.parseString(e.json()));
            } catch (final RuntimeException bad) {
                LOG.error("Qualia: the synced definition of {} could not be read: {}", e.id(), bad.toString());
                continue;
            }
            r.resultOrPartial(m -> LOG.error("Qualia: the synced definition of {} is left out on this side: {}", e.id(), m)).ifPresent(qualia::add);
        }
        return new QualeSet(qualia);
    }
}
