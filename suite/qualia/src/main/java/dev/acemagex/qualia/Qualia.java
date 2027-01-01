package dev.acemagex.qualia;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.qualia.api.QualiaApi;
import dev.acemagex.qualia.api.RegisterShapesEvent;
import dev.acemagex.qualia.api.ShapeType;
import dev.acemagex.qualia.carry.CarryLoader;
import dev.acemagex.qualia.carry.ClientCarry;
import dev.acemagex.qualia.command.QualiaCommands;
import dev.acemagex.qualia.api.QualeChangedEvent;
import dev.acemagex.qualia.display.QualiaDescriber;
import dev.acemagex.qualia.display.TooltipLines;
import dev.acemagex.qualia.effect.AppliedEffects;
import dev.acemagex.qualia.effect.EffectLoader;
import dev.acemagex.qualia.effect.Effects;
import dev.acemagex.qualia.effect.KeptHealth;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import dev.acemagex.qualia.net.FormatPayload;
import dev.acemagex.qualia.placed.Kept;
import dev.acemagex.qualia.placed.PlacedBlocks;
import dev.acemagex.qualia.placed.PlacedLoot;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeLoader;
import dev.acemagex.qualia.quale.QualeReader;
import dev.acemagex.qualia.quale.ReloadCommands;
import dev.acemagex.qualia.recipe.Demands;
import dev.acemagex.qualia.recipe.QualiaRecipes;
import dev.acemagex.qualia.rule.QualeIs;
import dev.acemagex.qualia.rule.QualeQuantity;
import dev.acemagex.qualia.rule.SetQuale;
import dev.acemagex.qualia.shape.Shapes;
import dev.acemagex.qualia.test.QualiaRows;
import dev.acemagex.qualia.test.TestPack;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.StackValues;
import dev.acemagex.qualia.value.Values;
import java.util.Optional;
import java.util.function.Supplier;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.qualia.life.Life;
import dev.acemagex.qualia.life.LifeLoader;
import dev.acemagex.qualia.life.LifeRule;
import dev.acemagex.qualia.value.EntityValues;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.util.thread.EffectiveSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * Qualia's entry point. Internal: other mods use {@code dev.acemagex.qualia.api} only (suite/README.md, the rules).
 * Registers the {@code qualia:values} component, the shapes (its own three, then {@link RegisterShapesEvent}), the quale
 * files' reload listener, what it gives Heddle (four rule types, the merger, the definitions channel), the
 * {@code qualia:format} payload and the {@code /qualia} commands.
 */
@Mod(Qualia.MOD_ID)
public final class Qualia {

    public static final String MOD_ID = "qualia";
    private static final Logger LOG = LogUtils.getLogger();
    /** {@code -Dqualia.test=true} (0.10.0): the test qualia and the server rows, for a test server only. */
    private static final boolean TEST = Boolean.getBoolean("qualia.test");

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    /** {@code qualia:values}, on item and fluid stacks. */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<QualiaValues>> VALUES = COMPONENTS.registerComponentType("values",
            b -> b.persistent(QualiaValues.CODEC).networkSynchronized(QualiaValues.STREAM_CODEC));

    /**
     * {@code qualia:demand} (0.8.0): the requirements of a recipe ingredient, on the example stacks a recipe viewer shows,
     * for the tooltip's "Purity: 90 or more". Network only, never saved (no persistent codec), read only by Qualia.
     */
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Demands>> DEMAND = COMPONENTS.registerComponentType("demand",
            b -> b.networkSynchronized(Demands.STREAM_CODEC));

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    /**
     * {@code qualia:values}, on entities (0.4.0): the same values a stack's component holds, saved in the entity's data
     * (never when empty) and sent to the players tracking it and to a player itself. No copyOnDeath: Qualia copies what
     * a death or a conversion keeps itself, per quale.
     */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<QualiaValues>> ENTITY_VALUES = ATTACHMENTS.register("values",
            () -> AttachmentType.builder(() -> QualiaValues.EMPTY).serialize(QualiaValues.CODEC, QualiaValues::saved).sync(QualiaValues.STREAM_CODEC).build());

    /**
     * {@code qualia:health} (0.5.0): an entity's real health kept aside across a load while it carries one of Qualia's
     * maximum-health modifiers (every modifier is transient). Built from its entity; saved, not synced, not copied on death.
     */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<KeptHealth>> KEPT_HEALTH = ATTACHMENTS.register("health",
            () -> AttachmentType.builder(KeptHealth::new).serialize(KeptHealth.SERIALIZER).build());
    /** {@code qualia:effects} (0.5.0): the mob effects Qualia applied, with their amplifiers. Saved (never when empty), not synced, not copied on death. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<AppliedEffects>> APPLIED_EFFECTS = ATTACHMENTS.register("effects",
            () -> AttachmentType.builder(() -> AppliedEffects.EMPTY).serialize(AppliedEffects.CODEC, a -> !a.isEmpty()).build());

    /** {@code qualia:placed} (0.12.0), on chunks: the values of the blocks placed there. Saved (never when empty), not synced. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<Kept<Block>>> PLACED = ATTACHMENTS.register("placed",
            () -> AttachmentType.<Kept<Block>>builder(() -> new Kept<>()).serialize(PlacedBlocks.CODEC, k -> !k.isEmpty()).build());

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    static {
        LOOT.register("placed", () -> PlacedLoot.CODEC);
    }

    private static final PlacedBlocks PLACED_BLOCKS = new PlacedBlocks(PLACED::get, VALUES::get);

    private final Shapes shapes = Shapes.withBuiltins();
    private volatile SyncChannel<DefinitionsValue> channel;
    private volatile SyncChannel<DefinitionsValue> effectChannel;
    private volatile SyncChannel<DefinitionsValue> carryChannel;
    private static volatile ClientCarry clientCarry;
    private final Effects effects;
    private final QualiaCore core;
    private static volatile QualiaCore instance;

    /** The entity attachment's type, for Qualia's own commands. Internal. */
    public static AttachmentType<QualiaValues> entityValuesType() {
        return ENTITY_VALUES.get();
    }

    /** The placed blocks' values (0.12.0), for the loot modifier and the server rows. Internal. */
    public static PlacedBlocks placed() {
        return PLACED_BLOCKS;
    }

    /** The demand marker's component type (0.8.0), for the recipe ingredient and the tooltip. Internal. */
    public static DataComponentType<Demands> demandType() {
        return DEMAND.get();
    }

    /** Qualia's services, for its own compat packages (the KubeJS binding). Internal. */
    public static QualiaCore core() {
        final QualiaCore c = instance;
        if (c == null) throw new IllegalStateException("Qualia is not loaded yet");
        return c;
    }

    /** Joins {@code /qualia}, whose own commands are registered before it. */
    private void listenForRows(final IEventBus modBus) {
        final QualiaRows rows = new QualiaRows(core, VALUES);
        modBus.addListener(AddPackFindersEvent.class, TestPack::onAddPackFinders);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, RegisterCommandsEvent.class, e -> rows.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> rows.tick());
        LOG.warn("Qualia: -Dqualia.test=true: the test qualia and /qualia test are added");
    }

    public Qualia(final IEventBus modBus, final ModContainer container) {
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        LOOT.register(modBus);
        QualiaRecipes.register(modBus);
        final Definitions definitions = new Definitions(new QualeReader(shapes), () -> {
            final SyncChannel<DefinitionsValue> c = channel;
            return c == null ? Optional.empty() : c.clientValue();
        });
        // The calling thread's side: on a dedicated server always the server; on a client, the server's set only for a
        // thread of the integrated server's group (NeoForge's EffectiveSide answers "client" for any other thread).
        // A change on an entity is posted as QualeChangedEvent (0.4.0): a few writes a second at most, each on a real entity.
        core = new QualiaCore(shapes, definitions, new StackValues(VALUES::get), new EntityValues(ENTITY_VALUES::get, NeoForge.EVENT_BUS::post),
                () -> FMLEnvironment.dist.isClient() && EffectiveSide.get().isClient());
        effects = new Effects(core, KEPT_HEALTH::get, APPLIED_EFFECTS::get, () -> {
            final SyncChannel<DefinitionsValue> c = effectChannel;
            return c == null ? Optional.empty() : c.clientValue();
        });
        core.installEffects(effects);
        QualiaApi.install(core);
        instance = core;
        clientCarry = new ClientCarry(() -> {
            final SyncChannel<DefinitionsValue> c = carryChannel;
            return c == null ? Optional.empty() : c.clientValue();
        }, definitions::client);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(this::postShapes));
        modBus.addListener(RegisterHeddleEvent.class, this::registerHeddle);
        modBus.addListener(RegisterPayloadHandlersEvent.class, FormatPayload::register);
        // First among the data listeners, so the definitions are in place before other mods' rules are read.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, AddReloadListenerEvent.class, e -> {
            definitions.beginReload();
            // the lookup the game reads its recipes with: at a server's first start it knows a tag before the tag is filled
            final Supplier<RuleReader> heddle = () -> HeddleApi.rules(e.getServerResources().getRegistryLookup());
            e.addListener(new QualeLoader(definitions, heddle));
            // Right after the quale files: listeners apply one after another in the order added, so each carry,
            // breeding and spawn rule is checked against the qualia of the same load.
            e.addListener(new CarryLoader(definitions, core.carrying().rules(), heddle));
            e.addListener(new LifeLoader(LifeRule.Kind.BREEDING, definitions, core.life().rules(), heddle));
            e.addListener(new LifeLoader(LifeRule.Kind.SPAWN, definitions, core.life().rules(), heddle));
            e.addListener(new EffectLoader(definitions, effects, heddle));
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            definitions.clearServer();
            core.carrying().rules().clear();
            core.life().clear();
            effects.serverStopped();
        });
        // Effects (0.5.0): a write, a join, a reload and the item ask keep every modifier, effect and particle entry true.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, QualeChangedEvent.class, effects::onChanged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EntityJoinLevelEvent.class, effects::onJoin);
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, effects::onLeave);
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, effects::onTick);
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, effects::onTags);
        NeoForge.EVENT_BUS.addListener(ItemAttributeModifierEvent.class, effects::onItemModifiers);
        // Entities (0.4.0): births, spawns and conversions run their rules; a player's death keeps what each quale says.
        final Life life = core.life();
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BabyEntitySpawnEvent.class, life::onBaby);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, FinalizeSpawnEvent.class, life::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingConversionEvent.Post.class, life::onConvert);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, life::onClone);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, life::onRespawn);
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> life.rules().tagsChanged());
        // Placed blocks (0.12.0): the values of the item go into the chunk, along with a piston, and back onto the drop (PlacedLoot).
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, UseItemOnBlockEvent.class, PLACED_BLOCKS::onUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, BlockEvent.EntityPlaceEvent.class, PLACED_BLOCKS::onPlacing);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BlockEvent.EntityPlaceEvent.class, PLACED_BLOCKS::onPlace);
        NeoForge.EVENT_BUS.addListener(PistonEvent.Post.class, PLACED_BLOCKS::onPiston);
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, PLACED_BLOCKS::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> PLACED_BLOCKS.afterTick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> PLACED_BLOCKS.afterTick());
        // Carry rules: a mod that posts Heddle's made notice for a process gets the rule whose target is that process.
        NeoForge.EVENT_BUS.addListener(MadeEvent.class, core.carrying()::onMade);
        // The item tooltip, in common code: getTooltipLines posts the event on whichever side calls it.
        final TooltipLines tooltip = new TooltipLines(core, core::threadIsClient);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, tooltip::onTooltip);
        if (TEST) listenForRows(modBus);
        // On /reload, loot tables (and so any rule inside one) are read before AddReloadListenerEvent fires: start the
        // window when the command that reloads begins, so no rule is checked against the previous load's quale files.
        NeoForge.EVENT_BUS.addListener(CommandEvent.class, e -> {
            if (ReloadCommands.startsDataReload(e.getParseResults())) definitions.beginReload();
        });
        final QualiaCommands commands = new QualiaCommands(core, () -> channel);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> commands.register(e.getDispatcher(), e.getBuildContext()));
        LOG.info("Qualia {} loaded", container.getModInfo().getVersion());
    }

    /** RegisterShapesEvent, to each mod with its container active; then the shape types are fixed. */
    private void postShapes() {
        ModLoader.postEventWrapContainerInModOrder(new RegisterShapesEvent(this::registerShape));
        shapes.fix();
        LOG.info("Qualia: {} shape types", shapes.size());
    }

    private void registerShape(final ResourceLocation id, final ShapeType type) {
        final String active = ModLoadingContext.get().getActiveNamespace();
        if (!id.getNamespace().equals(active)) {
            throw new IllegalArgumentException("Qualia: shape type " + id + " must be in the namespace of the mod registering it (" + active + ")");
        }
        shapes.register(id, type);
    }

    private void registerHeddle(final RegisterHeddleEvent e) {
        e.quantity(QualeQuantity.ID, QualeQuantity.type(core));
        e.condition(QualeIs.ID, QualeIs.type(core));
        e.outcome(SetQuale.FROM_SCORE, SetQuale.fromScore(core));
        e.outcome(SetQuale.TO_VALUE, SetQuale.toValue(core));
        e.outcome(SetQuale.FROM_NUMBER, SetQuale.fromNumber(core));
        e.merger(VALUES.get(), Values.merger(core.definitions(), core::threadIsClient));
        // 0.10.0: the values in lines, for a mod that shows a stack and must not name Qualia
        e.describer(VALUES.get(), new QualiaDescriber(core));
        channel = e.syncChannel(ResourceLocation.fromNamespaceAndPath(MOD_ID, "definitions"), DefinitionsValue.STREAM_CODEC,
                server -> Definitions.toValue(core.definitions().server()));
        channel.onClientCleared(core.definitions()::clearClient);
        // The item effect files (0.5.0), for the tooltip: the same shape as the definitions' value, each file's ID and JSON.
        effectChannel = e.syncChannel(ResourceLocation.fromNamespaceAndPath(MOD_ID, "effect_files"), DefinitionsValue.STREAM_CODEC,
                server -> effects.channelValue());
        effectChannel.onClientUpdate(v -> effects.onClientUpdate());
        effectChannel.onClientCleared(effects::clearClient);
        // The carry files (0.8.0), for a recipe viewer to say what a recipe keeps: each accepted file's ID and JSON.
        carryChannel = e.syncChannel(ResourceLocation.fromNamespaceAndPath(MOD_ID, "carry_files"), DefinitionsValue.STREAM_CODEC,
                server -> core.carrying().rules().channelValue());
        carryChannel.onClientCleared(clientCarry::clearClient);
    }

    /** The carry rules a client holds (0.8.0), for the recipe viewer plugin. Internal. */
    public static ClientCarry clientCarry() {
        final ClientCarry c = clientCarry;
        if (c == null) throw new IllegalStateException("Qualia is not loaded yet");
        return c;
    }

    /** The server's carry channel value now (0.8.0), for {@code /qualia carry channel}. Internal. */
    public static DefinitionsValue carryChannelValue() {
        return core().carrying().rules().channelValue();
    }
}
