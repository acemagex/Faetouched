package dev.acemagex.trellis.core.world;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.Defs.Species;
import dev.acemagex.trellis.core.rules.Defs.WeedType;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.Kinds.Grade;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * What clients are told of the garden's data, which only the server reads: every species, and whether it is a crossbreed;
 * each weed type's model and each pest type's model and grade, by their IDs. Never which two parents make a species: that is the players' to find out. Sent by
 * Heddle as a player joins and after each reload.
 */
public record SeedBook(Map<String, Entry> entries, Map<String, String> weeds, Map<String, Pest> pests) {

    public static final SeedBook EMPTY = new SeedBook(Map.of(), Map.of(), Map.of());

    public SeedBook {
        entries = Collections.unmodifiableMap(new TreeMap<>(entries));
        weeds = Collections.unmodifiableMap(new TreeMap<>(weeds));
        pests = Collections.unmodifiableMap(new TreeMap<>(pests));
    }

    public record Entry(Species species, boolean crossbreed) {
    }

    /** What a pest type is drawn by. */
    public record Pest(String model, Grade grade) {
        private static final StreamCodec<ByteBuf, Pest> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Pest::model,
                ByteBufCodecs.VAR_INT.map(i -> Grade.values()[Math.floorMod(i, Grade.values().length)], Grade::ordinal), Pest::grade, Pest::new);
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

    static final StreamCodec<ByteBuf, SeedBook> STREAM_CODEC = StreamCodec.composite(
            ENTRY.apply(ByteBufCodecs.list()), book -> List.copyOf(book.entries().values()),
            ByteBufCodecs.map(n -> new TreeMap<>(), ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), book -> new TreeMap<>(book.weeds()),
            ByteBufCodecs.map(n -> new TreeMap<>(), ByteBufCodecs.STRING_UTF8, Pest.STREAM_CODEC), book -> new TreeMap<>(book.pests()),
            SeedBook::of);

    private static SyncChannel<SeedBook> channel;

    private static SeedBook of(final Collection<Entry> entries, final Map<String, String> weeds, final Map<String, Pest> pests) {
        final Map<String, Entry> out = new TreeMap<>();
        for (final Entry e : entries) out.put(e.species().id(), e);
        return new SeedBook(out, weeds, pests);
    }

    static SeedBook of(final GardenData data) {
        final Map<String, String> weeds = new TreeMap<>();
        for (final WeedType w : data.weeds().values()) weeds.put(w.id(), w.model());
        final Map<String, Pest> pests = new TreeMap<>();
        for (final PestType p : data.pests().values()) pests.put(p.id(), new Pest(p.model(), p.grade()));
        return of(data.species().values().stream().map(s -> new Entry(s, data.pairs().isCrossbreed(s.id()))).toList(), weeds, pests);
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

    /** On a client: told each time its server sends the book, and with {@link #EMPTY} as it leaves. Asked for once the channels are made. */
    public static void onClient(final Consumer<SeedBook> listener) {
        channel.onClientUpdate(listener);
        channel.onClientCleared(() -> listener.accept(EMPTY));
    }

    public Optional<Entry> get(final String species) {
        return Optional.ofNullable(entries.get(species));
    }
}
