package dev.acemagex.haftandhelm;

import com.mojang.logging.LogUtils;
import dev.acemagex.haftandhelm.api.block.BenchHooks;
import dev.acemagex.haftandhelm.api.item.ItemHooks;
import dev.acemagex.haftandhelm.api.item.PartedItem;
import dev.acemagex.haftandhelm.api.item.WearingArmor;
import dev.acemagex.haftandhelm.api.item.WearingItem;
import dev.acemagex.haftandhelm.client.HaftClient;
import dev.acemagex.haftandhelm.command.HaftCommands;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.CatalogLoader;
import dev.acemagex.haftandhelm.data.CatalogValue;
import dev.acemagex.haftandhelm.data.Catalogs;
import dev.acemagex.haftandhelm.data.ReadEnv;
import dev.acemagex.haftandhelm.form.WorldForms;
import dev.acemagex.haftandhelm.make.MadeOf;
import dev.acemagex.haftandhelm.make.Making;
import dev.acemagex.haftandhelm.mend.BenchWork;
import dev.acemagex.haftandhelm.rule.HaftRules;
import dev.acemagex.haftandhelm.test.TestMode;
import dev.acemagex.haftandhelm.wear.Bodies;
import dev.acemagex.haftandhelm.wear.Garments;
import dev.acemagex.haftandhelm.wear.Wearing;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Haft and Helm's entry on both sides: the components, the item and block classes' hooks, the part, tool, piece, build, mend and
 * cause files read at each data load and sent to clients, the rule types, the parts of a made tool as Heddle asks for them, and
 * {@code /haftandhelm}. It
 * registers no item and no block: a pack does, with {@link WearingItem}, {@link WearingArmor} and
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
            BuiltInRegistries.ITEM.stream().filter(i -> i instanceof PartedItem).forEach(i -> e.parts(i, making::parts));
            catalogs.channel(e.syncChannel(id("catalog"), CatalogValue.STREAM_CODEC, server -> CatalogValue.of(catalogs.server())));
        });
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(
                // the lookup the game reads its recipes with: as a server starts, it knows a tag before the tag is filled
                new CatalogLoader(() -> env(e.getServerResources().getRegistryLookup()), catalogs::server)));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(HaftCommands.node(catalogs::server, wearing)));
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> MadeOf.tagsBound());
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, Bodies::reloaded);
        NeoForge.EVENT_BUS.addListener(ItemAttributeModifierEvent.class, wearing::attributes);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.BreakSpeed.class, wearing::digs);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, wearing::ticked);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, benches::tick);
        final Garments garments = new Garments(wearing);
        // last, so that what other mods make armour take off is known
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingIncomingDamageEvent.class, garments::incoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ArmorHurtEvent.class, garments::counted);
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, garments::pricks);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, garments::tick);
        final WorldForms forms = new WorldForms(HaftTypes.MOVES);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, forms::starts);
        NeoForge.EVENT_BUS.addListener(LevelEvent.Save.class, forms::saves);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, forms::stopped);
        if (FMLEnvironment.dist.isClient()) HaftClient.start(modBus, wearing, making, catalogs::client, HaftTypes.HEAD, HaftTypes.BENCH);
        if (TestMode.ON) TestMode.start(modBus, wearing, catalogs, forms, HaftTypes.SEAMS);
        LOG.info("Haft and Helm {} loaded", container.getModInfo().getVersion());
    }

    private static ReadEnv env(final HolderLookup.Provider registries) {
        return new ReadEnv(HeddleApi.rules(registries), BuiltInRegistries.ITEM::containsKey,
                item -> BuiltInRegistries.ITEM.get(item) instanceof PartedItem, item -> BuiltInRegistries.ITEM.get(item) instanceof WearingArmor,
                ability -> ItemAbility.getActions().stream().anyMatch(a -> a.name().equals(ability)), BuiltInRegistries.ATTRIBUTE::containsKey,
                // a client's built-in registries hold no damage types; what the server accepted it need not check
                damage -> registries.lookup(Registries.DAMAGE_TYPE).map(all -> all.get(ResourceKey.create(Registries.DAMAGE_TYPE, damage)).isPresent()).orElse(true));
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
