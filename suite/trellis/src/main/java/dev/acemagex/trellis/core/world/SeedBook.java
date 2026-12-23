package dev.acemagex.trellis.core.world;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.GardenData;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * What clients are told of the garden's data, which only the server reads: every species, and whether it is a crossbreed.
 * Never which two parents make one: that is the players' to find out. Sent by Heddle as a player joins and after each reload.
 */
public record SeedBook(Map<String, Entry> entries) {

    public static final SeedBook EMPTY = new SeedBook(Map.of());

    public SeedBook {
        entries = Collections.unmodifiableMap(new TreeMap<>(entries));
    }

    public record Entry(Species species, boolean crossbreed) {
    }

    private static final StreamCodec<ByteBuf, Entry> ENTRY = StreamCodec.of((b, e) -> {
        final Species s = e.species();
        ByteBufCodecs.STRING_UTF8.encode(b, s.id());
        ByteBufCodecs.VAR_INT.encode(b, s.tier());
        ByteBufCodecs.VAR_INT.encode(b, s.difficulty());
        ByteBufCodecs.VAR_INT.encode(b, s.plot());
        b.writeDouble(s.water());
        b.writeDouble(s.growth());
        b.writeDouble(s.hardiness());
        b.writeDouble(s.fertility());
        ByteBufCodecs.VAR_INT.encode(b, s.mana());
        b.writeDouble(s.wilt());
        ByteBufCodecs.STRING_UTF8.encode(b, s.model());
        ByteBufCodecs.STRING_UTF8.encode(b, s.produce());
        b.writeBoolean(e.crossbreed());
    }, b -> new Entry(new Species(ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
            ByteBufCodecs.VAR_INT.decode(b), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), ByteBufCodecs.VAR_INT.decode(b),
            b.readDouble(), ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.STRING_UTF8.decode(b)), b.readBoolean()));

    static final StreamCodec<ByteBuf, SeedBook> STREAM_CODEC = ENTRY.apply(ByteBufCodecs.list()).map(SeedBook::of, book -> List.copyOf(book.entries().values()));

    private static SyncChannel<SeedBook> channel;

    private static SeedBook of(final Collection<Entry> entries) {
        final Map<String, Entry> out = new TreeMap<>();
        for (final Entry e : entries) out.put(e.species().id(), e);
        return new SeedBook(out);
    }

    static SeedBook of(final GardenData data) {
        return of(data.species().values().stream().map(s -> new Entry(s, data.pairs().isCrossbreed(s.id()))).toList());
    }

    static void register(final RegisterHeddleEvent e) {
        channel = e.syncChannel(Trellis.id("species"), STREAM_CODEC, server -> of(TrellisData.get()));
    }

    /**
     * On a client what its server sent, and {@link #EMPTY} before that: never the data a world played earlier left in
     * memory. On a dedicated server, which is sent nothing, its own data.
     */
    public static SeedBook here() {
        final Optional<SeedBook> sent = channel == null ? Optional.empty() : channel.clientValue();
        return sent.orElseGet(() -> FMLEnvironment.dist.isClient() ? EMPTY : of(TrellisData.get()));
    }

    public Optional<Entry> get(final String species) {
        return Optional.ofNullable(entries.get(species));
    }
}
