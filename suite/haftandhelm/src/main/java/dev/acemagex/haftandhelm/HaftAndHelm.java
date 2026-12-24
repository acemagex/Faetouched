package dev.acemagex.haftandhelm;

import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.api.block.BenchHooks;
import dev.acemagex.haftandhelm.api.item.ItemHooks;
import dev.acemagex.haftandhelm.api.item.WearingItem;
import dev.acemagex.haftandhelm.client.HaftClient;
import dev.acemagex.haftandhelm.command.HaftCommands;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.CatalogLoader;
import dev.acemagex.haftandhelm.data.CatalogValue;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.data.ReadEnv;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.make.Making;
import dev.acemagex.haftandhelm.mend.BenchWork;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.haftandhelm.test.TestMode;
import dev.acemagex.haftandhelm.wear.Wearing;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;

/**
 * Haft and Helm's entry on both sides: the components, the item and block classes' hooks, the part, tool, piece, build, mend and
 * cause files read at each data load and sent to clients, the rule types, the parts of a made tool as Heddle asks for them, and
 * {@code /haftandhelm}. It
 * registers no item and no block: a pack does, with {@link WearingItem} and
 * {@link dev.acemagex.haftandhelm.api.block.MendingBenchBlock}.
 */
@Mod(HaftAndHelm.MOD_ID)
public final class HaftAndHelm {

    public static final String MOD_ID = "haftandhelm";
    private static final Logger LOG = LogUtils.getLogger();

    public HaftAndHelm(final IEventBus modBus, final ModContainer container) {
        HaftTypes.register(modBus);

        // a client reads again what the server accepted; what there is to say about the files, the server's log has said
        final Catalogs catalogs = new Catalogs(value -> Catalog.read(value.files(), env(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)), line -> { }));
        final Wearing wearing = new Wearing(catalogs, HaftTypes.WEAR, HaftTypes.MADE_OF, HaftTypes.HEAD);
        ItemHooks.install(wearing);
        final Making making = new Making(wearing, HaftTypes.BORE, HaftTypes.GIVEN, HaftTypes.OFF);
        final BenchWork benches = new BenchWork(wearing, making, HaftTypes.BENCH, HaftTypes.LAID);
        BenchHooks.install(benches);

        modBus.addListener(RegisterHeddleEvent.class, e -> {
            HaftRules.register(e, wearing);
            BuiltInRegistries.ITEM.stream().filter(i -> i instanceof WearingItem).forEach(i -> e.parts(i, making::parts));
            catalogs.channel(e.syncChannel(id("catalog"), CatalogValue.STREAM_CODEC, server -> CatalogValue.of(catalogs.server())));
        });
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new CatalogLoader(() -> env(e.getRegistryAccess()), catalogs::server)));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(HaftCommands.node(catalogs::server, wearing)));
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> MadeOf.tagsBound());
        NeoForge.EVENT_BUS.addListener(ItemAttributeModifierEvent.class, wearing::attributes);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.BreakSpeed.class, wearing::digs);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, benches::tick);
        if (FMLEnvironment.dist.isClient()) HaftClient.start(modBus, wearing, making, catalogs::client, HaftTypes.HEAD, HaftTypes.BENCH);
        if (TestMode.ON) TestMode.start(modBus, wearing);
        LOG.info("Haft and Helm {} loaded", container.getModInfo().getVersion());
    }

    private static ReadEnv env(final HolderLookup.Provider registries) {
        return new ReadEnv(HeddleApi.rules(registries), BuiltInRegistries.ITEM::containsKey,
                item -> BuiltInRegistries.ITEM.get(item) instanceof WearingItem,
                ability -> ItemAbility.getActions().stream().anyMatch(a -> a.name().equals(ability)), BuiltInRegistries.ATTRIBUTE::containsKey);
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
