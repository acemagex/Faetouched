package dev.acemagex.haftandhelm.data;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.SyncChannel;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;

/** The two catalogs of one game: the server's, from its data packs, and the client's, from what the server sent. */
public final class Catalogs {

    private static final Logger LOG = LogUtils.getLogger();

    private volatile Catalog server = Catalog.EMPTY;
    private volatile SyncChannel<CatalogValue> channel;
    private volatile Read client = new Read(null, Catalog.EMPTY);
    private final Function<CatalogValue, Catalog> read;

    /** A value from the server, and the catalog read from it. */
    private record Read(CatalogValue from, Catalog catalog) { }

    /** @param read turns what the server sent into a catalog, with the client's registries */
    public Catalogs(final Function<CatalogValue, Catalog> read) {
        this.read = read;
    }

    public void channel(final SyncChannel<CatalogValue> c) {
        channel = c;
    }

    public Catalog server() {
        return server;
    }

    public void server(final Catalog catalog) {
        server = catalog;
    }

    /** What the server last sent, read once per value; empty while no world is joined, and always on a dedicated server. */
    public Catalog client() {
        final Optional<CatalogValue> now = channel == null ? Optional.empty() : channel.clientValue();
        if (now.isEmpty()) return Catalog.EMPTY;
        Read r = client;
        if (r.from() != now.get()) {
            Catalog c = Catalog.EMPTY;
            try {
                c = read.apply(now.get());
            } catch (final RuntimeException e) {
                LOG.error("Haft and Helm: could not read the parts and tools the server sent", e);
            }
            client = r = new Read(now.get(), c);
        }
        return r.catalog();
    }
}
