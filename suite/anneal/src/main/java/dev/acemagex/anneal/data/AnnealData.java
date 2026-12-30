package dev.acemagex.anneal.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.data.Definitions.Files;
import dev.acemagex.anneal.data.Definitions.Loaded;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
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
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/** The data now: loaded with the server's packs, again at each {@code /reload}, and sent to every client by Heddle. */
public final class AnnealData {

    private static final Logger LOG = LogUtils.getLogger();
    /** An item by its ID. Air has one too, and would make metal vanish without a word. */
    public static final Codec<Item> ITEM = BuiltInRegistries.ITEM.byNameCodec()
            .validate(item -> item == Items.AIR ? DataResult.error(() -> "minecraft:air is no item to work with") : DataResult.success(item));
    private static final StreamCodec<RegistryFriendlyByteBuf, Definitions<Item>> STREAM = ByteBufCodecs.fromCodecWithRegistries(Definitions.codec(ITEM));

    private static volatile Loaded<Item, Outcome> server = new Loaded<>(Definitions.empty(), Map.of(), 0);
    private static volatile SyncChannel<Definitions<Item>> channel;

    private AnnealData() {
    }

    public static void register(final RegisterHeddleEvent e) {
        channel = e.syncChannel(ResourceLocation.fromNamespaceAndPath("anneal", "definitions"), STREAM, s -> server.definitions());
    }

    public static void onReload(final AddReloadListenerEvent e) {
        // the lookup the game reads its recipes with: as a server starts, it knows a tag before the tag is filled
        e.addListener(new Loader(e.getServerResources().getRegistryLookup()));
    }

    /** The definitions on this level's side: the server's own, or what the client was sent (none before it arrives). */
    public static Definitions<Item> of(final Level level) {
        return level.isClientSide() ? client() : server.definitions();
    }

    public static Definitions<Item> server() {
        return server.definitions();
    }

    public static Definitions<Item> client() {
        final SyncChannel<Definitions<Item>> c = channel;
        return c == null ? Definitions.empty() : c.clientValue().orElseGet(Definitions::empty);
    }

    /** What runs on a work's result as it is made. */
    public static Optional<Outcome> finish(final ResourceLocation work) {
        return Optional.ofNullable(server.finishes().get(work));
    }

    /** Does something as if other files had loaded: for the server's own rows, on the server's thread. No client hears of it. */
    public static void tried(final UnaryOperator<Definitions<Item>> as, final Runnable what) {
        final Loaded<Item, Outcome> was = server;
        server = new Loaded<>(as.apply(was.definitions()), was.finishes(), was.refused());
        try {
            what.run();
        } finally {
            server = was;
        }
    }

    private static final class Loader extends SimplePreparableReloadListener<Files> {
        private final HolderLookup.Provider registries;

        Loader(final HolderLookup.Provider registries) {
            this.registries = registries;
        }

        @Override
        protected Files prepare(final ResourceManager resources, final ProfilerFiller profiler) {
            final List<String> unread = new ArrayList<>();
            return new Files(scan(resources, Definitions.METALS, unread), scan(resources, Definitions.WORKS, unread), scan(resources, Definitions.FIRES, unread),
                    scan(resources, Definitions.BATHS, unread), scan(resources, Definitions.BLOOMERIES, unread),
                    scan(resources, Definitions.CHARGES, unread), scan(resources, Definitions.FUELS, unread), unread);
        }

        private static Map<ResourceLocation, JsonElement> scan(final ResourceManager resources, final String folder, final List<String> unread) {
            final FileToIdConverter files = FileToIdConverter.json(folder);
            final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
            for (final Map.Entry<ResourceLocation, Resource> e : files.listMatchingResources(resources).entrySet()) {
                try (Reader reader = e.getValue().openAsReader()) {
                    out.put(files.fileToId(e.getKey()), JsonParser.parseReader(reader));
                } catch (final Exception ex) {
                    unread.add("Anneal: " + e.getKey() + " refused: it could not be read (" + ex + ")");
                }
            }
            return out;
        }

        @Override
        protected void apply(final Files files, final ResourceManager resources, final ProfilerFiller profiler) {
            server = Definitions.read(files, ITEM, Item::getDefaultMaxStackSize, json -> HeddleApi.rules(registries).outcome(json),
                    json -> ICondition.conditionsMatched(makeConditionalOps(), json), LOG::error);
            final Definitions<Item> d = server.definitions();
            LOG.info("Anneal: {} metal(s), {} work(s), {} fire(s), {} bath(s), {} bloomery file(s), {} charge(s) and {} fuel(s) loaded, {} file(s) refused",
                    d.metals().size(), d.works().size(), d.fires().size(), d.baths().size(), d.bloomeries().size(), d.charges().size(), d.fuels().size(),
                    server.refused());
        }
    }
}
