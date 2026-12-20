package dev.acemagex.lode;

import com.mojang.logging.LogUtils;
import dev.acemagex.lode.api.GeneratorStats;
import dev.acemagex.lode.api.LodeApi;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.command.LodeCommands;
import dev.acemagex.lode.data.VeinSpec;
import dev.acemagex.lode.gen.ChunkVeins;
import dev.acemagex.lode.gen.Generator;
import dev.acemagex.lode.data.RodSpec;
import dev.acemagex.lode.rod.DowsePayload;
import dev.acemagex.lode.rod.DowsingRodItem;
import dev.acemagex.lode.rod.DowsingServer;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import dev.acemagex.lode.test.TestPack;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

/**
 * Lode's entry (docs/api-sketch-0.1.md): the {@code lode:vein} datapack registry, the chunk record's attachment, the
 * generator on NeoForge's chunk load, the api's backend and the {@code /lode} command; since 0.2.0 (B-173) the dowsing
 * rod, its {@code lode:attunement} component, the {@code lode:rod} datapack registry and the {@code lode:dowse} payload,
 * so Lode is needed on both sides. The rods' drawing is {@code dev.acemagex.lode.client.LodeClient}'s.
 */
@Mod(Lode.MOD_ID)
public final class Lode {

    public static final String MOD_ID = "lode";
    private static final Logger LOG = LogUtils.getLogger();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);
    /** {@code lode:veins}: what Lode keeps with a chunk, saved with it (sketch section 6). */
    public static final Supplier<AttachmentType<ChunkVeins>> VEINS = ATTACHMENTS.register("veins",
            () -> AttachmentType.builder(() -> ChunkVeins.NONE).serialize(ChunkVeins.CODEC).build());

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    /** {@code lode:attunement}: the {@code lode:rod} file a dowsing rod is attuned to (B-173); saved and sent with the stack. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> ATTUNEMENT =
            COMPONENTS.registerComponentType("attunement",
                    b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    /** {@code lode:dowsing_rod} (B-173). */
    public static final DeferredItem<DowsingRodItem> DOWSING_ROD = ITEMS.registerItem("dowsing_rod",
            DowsingRodItem::new, new Item.Properties().stacksTo(1));

    static final Generator GENERATOR = new Generator(VEINS);
    static final DowsingServer DOWSING = new DowsingServer();

    /** The rod's server side (B-180: for {@code /lode rod}'s report and the server's test of the flow). */
    public static DowsingServer dowsing() {
        return DOWSING;
    }

    /**
     * {@code -Dlode.test=true}: Lode's test ores (a built-in datapack) and {@code /lode test} are added, for the server
     * rows of rule 8 (suite/lode/testing/; B-166). Off in every other world.
     */
    public static final boolean TEST = Boolean.getBoolean("lode.test");

    public Lode(final IEventBus modBus, final ModContainer container) {
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, DowsePayload::register);
        modBus.addListener(DataPackRegistryEvent.NewRegistry.class, e -> e.dataPackRegistry(RodSpec.REGISTRY, RodSpec.CODEC));
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, DOWSING::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, DOWSING::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> DOWSING.reset());
        if (TEST) {
            modBus.addListener(AddPackFindersEvent.class, TestPack::onAddPackFinders);
            LOG.warn("Lode: -Dlode.test=true: the test ores and /lode test are added");
        }
        modBus.addListener(DataPackRegistryEvent.NewRegistry.class, e -> e.dataPackRegistry(VeinSpec.REGISTRY, VeinSpec.CODEC));
        // LOWEST: Lode sees whatever earlier listeners wrote into the new chunk (sketch section 6).
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ChunkEvent.Load.class, Lode::onChunkLoad);
        // Before the levels load, so the spawn area's chunks are counted (ServerStartingEvent comes after them).
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> GENERATOR.reset());
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> LodeCommands.register(e.getDispatcher(), TEST ? () -> GENERATOR : null));
        LodeApi.install(new LodeApi.Backend() {
            @Override
            public List<VeinRecord> veinsIn(final LevelChunk chunk) {
                return GENERATOR.veinsIn(chunk);
            }

            @Override
            public boolean pending(final LevelChunk chunk) {
                return GENERATOR.pending(chunk);
            }

            @Override
            public GeneratorStats stats() {
                return GENERATOR.stats();
            }
        });
        LOG.info("Lode {} loaded", container.getModInfo().getVersion());
    }

    private static void onChunkLoad(final ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            GENERATOR.onChunkLoad(level, chunk, event.isNewChunk());
        }
    }
}
