package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.Definitions.Files;
import dev.acemagex.handandhearth.data.Definitions.Game;
import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.data.Definitions.Loaded;
import dev.acemagex.handandhearth.data.Definitions.Readers;
import dev.acemagex.handandhearth.data.Definitions.Seen;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/** The data now: loaded with the server's packs, again at each {@code /reload}, and sent to every client by Heddle. */
public final class HearthData {

    private static final Logger LOG = LogUtils.getLogger();
    /** An item by its ID. Air has one too, and would make work vanish without a word. */
    public static final Codec<Item> ITEM = BuiltInRegistries.ITEM.byNameCodec()
            .validate(item -> item == Items.AIR ? DataResult.error(() -> "minecraft:air is no item to work with") : DataResult.success(item));
    /** Trusted, for it comes from the server alone: the other kind refuses to read some 500 processes, and Heddle limits what is sent. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Definitions<Item>> STREAM = ByteBufCodecs.fromCodecWithRegistriesTrusted(Definitions.codec(ITEM));

    /** The game as the files are held against it. */
    public static final Game<Item> GAME = new Game<>() {
        @Override
        public int stack(final Item item) {
            return item.getDefaultMaxStackSize();
        }

        @Override
        public boolean fluid(final ResourceLocation id) {
            return BuiltInRegistries.FLUID.getOptional(id).filter(f -> f != Fluids.EMPTY).isPresent();
        }

        @Override
        public Optional<Kind> block(final ResourceLocation station) {
            return BuiltInRegistries.BLOCK.getOptional(station).map(b -> b instanceof final Stationed here ? here.kind() : Kind.places(true, Set.of()));
        }
    };

    private static volatile Loaded<Item, Quantity, Outcome, PropModel> server = new Loaded<>(Definitions.empty(), Map.of(), Map.of(), Map.of(), 0);
    private static volatile SyncChannel<Definitions<Item>> channel;

    private HearthData() {
    }

    public static void register(final RegisterHeddleEvent e) {
        channel = e.syncChannel(ResourceLocation.fromNamespaceAndPath("handandhearth", "definitions"), STREAM, s -> sent());
    }

    /** What every client is sent on joining and after a reload. */
    public static Definitions<Item> sent() {
        return server.definitions();
    }

    public static void onReload(final AddReloadListenerEvent e) {
        // the lookup the game reads its recipes with: at a server's first start no tag is filled yet, and only this one takes its name
        e.addListener(new Loader(e.getServerResources().getRegistryLookup()));
    }

    /** The definitions on this level's side: the server's own, or what the client was sent (none before it arrives). */
    public static Definitions<Item> of(final Level level) {
        if (!level.isClientSide()) return server.definitions();
        final SyncChannel<Definitions<Item>> c = channel;
        return c == null ? Definitions.empty() : c.clientValue().orElseGet(Definitions::empty);
    }

    /** Everything the server holds, the rules only it runs included. */
    public static Loaded<Item, Quantity, Outcome, PropModel> server() {
        return server;
    }

    /** Puts other files in the place of these until the next reload: for the server rows. */
    public static void use(final Loaded<Item, Quantity, Outcome, PropModel> loaded) {
        server = loaded;
    }

    /** What Heddle does with a thing lifted at this end of a stage. */
    public static Optional<Outcome> run(final End end) {
        return Optional.ofNullable(server.runs().get(end));
    }

    /** How the work of this stage is drawn, if its file says; the server's alone. */
    public static Optional<PropModel> look(final Seen stage) {
        return Optional.ofNullable(server.looks().get(stage));
    }

    /** A prop model as a stage's file has it. */
    public static DataResult<PropModel> look(final HolderLookup.Provider registries, final JsonElement json) {
        return PropModel.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), json);
    }

    private static final class Loader extends SimplePreparableReloadListener<Files> {
        private final HolderLookup.Provider registries;

        Loader(final HolderLookup.Provider registries) {
            this.registries = registries;
        }

        @Override
        protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
            final List<String> unread = new ArrayList<>();
            return new Files(scan(resources, Definitions.STATIONS, unread), scan(resources, Definitions.PROCESSES, unread), unread);
        }

        private static Map<ResourceLocation, JsonElement> scan(final ResourceManager resources, final String folder, final List<String> unread) {
            final FileToIdConverter files = FileToIdConverter.json(folder);
            final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
            for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
                try (Reader reader = e.getValue().openAsReader()) {
                    out.put(files.fileToId(e.getKey()), JsonParser.parseReader(reader));
                } catch (final Exception ex) {
                    unread.add(e.getKey() + " refused: it could not be read (" + ex + ")");
                }
            }
            return out;
        }

        @Override
        protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
            final Predicate<JsonObject> holds = json -> ICondition.conditionsMatched(makeConditionalOps(), json);
            server = Definitions.read(files, new Readers<>(ITEM, json -> HeddleApi.rules(registries).quantity(json), json -> HeddleApi.rules(registries).outcome(json),
                    json -> look(registries, json), holds, GAME), LOG::error, LOG::warn);
            final Definitions<Item> d = server.definitions();
            LOG.info("Hand and Hearth: {} station(s) and {} process(es) loaded, {} file(s) refused", d.stations().size(), d.processes().size(), server.refused());
        }
    }
}
