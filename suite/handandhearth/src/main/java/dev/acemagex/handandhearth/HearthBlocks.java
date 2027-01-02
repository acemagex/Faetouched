package dev.acemagex.handandhearth;

import dev.acemagex.handandhearth.board.BoardBlock;
import dev.acemagex.handandhearth.board.BoardEntity;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.SlotsHandler;
import dev.acemagex.handandhearth.site.Layout;
import dev.acemagex.handandhearth.site.Layout.Spot;
import dev.acemagex.handandhearth.site.SiteBlock;
import dev.acemagex.handandhearth.site.SiteEntity;
import dev.acemagex.handandhearth.stack.StackBlock;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.surface.Grid;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
import dev.acemagex.handandhearth.vessel.Body;
import dev.acemagex.handandhearth.vessel.VesselBlock;
import dev.acemagex.handandhearth.vessel.VesselEntity;
import dev.acemagex.handandhearth.vessel.VesselFluids;
import dev.acemagex.handandhearth.vessel.VesselHandler;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What every stack, surface, vessel and site keeps, whichever mod or script made its block, and six placeholders to try: a rack, a heap, a table, a pot, a wheel and a clam. And the pattern board, which is no station. */
public final class HearthBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HandAndHearth.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HandAndHearth.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HandAndHearth.MOD_ID);

    /** Lifted off by hand; stays when it is empty. */
    public static final DeferredBlock<StackBlock> TRIAL_RACK = BLOCKS.registerBlock("trial_rack", p -> new StackBlock(p, null, true),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD));
    /** Laid on the ground, cut off with shears; gone when it is empty. */
    public static final DeferredBlock<StackBlock> TRIAL_HEAP = BLOCKS.registerBlock("trial_heap", p -> new StackBlock(p, Tags.Items.TOOLS_SHEAR, false),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(SoundType.WOOL).noLootTable());

    /** Three places side by side and two deep, worked by hand. */
    public static final DeferredBlock<SurfaceBlock> TRIAL_TABLE = BLOCKS.registerBlock("trial_table", p -> new SurfaceBlock(p, null, new Grid(3, 2, 0.5, 0.125)),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD));

    /** A pot of four buckets with a lid. */
    public static final DeferredBlock<VesselBlock> TRIAL_VESSEL = BLOCKS.registerBlock("trial_vessel", p -> new VesselBlock(p, new Body(0.75, 0.125, 4000, true)),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.COPPER));

    /** A place to the right of a wheel that is spun by hand. */
    public static final DeferredBlock<SiteBlock> TRIAL_WHEEL = BLOCKS.registerBlock("trial_wheel", p -> new SiteBlock(p, null, new Layout(new Spot(0, 0, 0, 1, 0.5, 0.75),
                    List.of(new Spot(0.25, 0.5, 0, 0.375, 0.25, 0.375)), Map.of("wheel", new Spot(-0.25, 0.5, 0, 0.25, 0.625, 0.625)), new Spot(0.25, 0.5, 0.3, 0.3, 0.0625, 0.125))),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD));

    /** What grows in it takes water. An anchor: the world would set it, so it has no item and drops nothing. */
    public static final DeferredBlock<SiteBlock> TRIAL_CLAM = BLOCKS.registerBlock("trial_clam", p -> new SiteBlock(p, null, new Layout(new Spot(0, 0, 0, 0.75, 0.25, 0.75),
                    List.of(new Spot(0, 0.25, -0.0625, 0.375, 0.25, 0.375)), Map.of(), new Spot(0, 0.25, 0.25, 0.3, 0.0625, 0.125))),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(1.5F).sound(SoundType.CORAL_BLOCK).noLootTable());

    /** Six patterns on pegs, for a station nearby to go by. */
    public static final DeferredBlock<BoardBlock> PATTERN_BOARD = BLOCKS.registerBlock("pattern_board", BoardBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion());

    static {
        ITEMS.registerSimpleBlockItem(PATTERN_BOARD);
        ITEMS.registerSimpleBlockItem(TRIAL_WHEEL);
        ITEMS.registerSimpleBlockItem(TRIAL_VESSEL);
        ITEMS.registerSimpleBlockItem(TRIAL_RACK);
        ITEMS.registerSimpleBlockItem(TRIAL_TABLE);
    }

    /** These know their blocks only once every mod's are there. */
    public static final Supplier<BlockEntityType<StackEntity>> STACK = ENTITIES.register("stack", () -> BlockEntityType.Builder.of(StackEntity::new).build(null));
    public static final Supplier<BlockEntityType<SurfaceEntity>> SURFACE = ENTITIES.register("surface", () -> BlockEntityType.Builder.of(SurfaceEntity::new).build(null));
    public static final Supplier<BlockEntityType<SiteEntity>> SITE = ENTITIES.register("site", () -> BlockEntityType.Builder.of(SiteEntity::new).build(null));
    public static final Supplier<BlockEntityType<VesselEntity>> VESSEL = ENTITIES.register("vessel", () -> BlockEntityType.Builder.of(VesselEntity::new).build(null));

    public static final Supplier<BlockEntityType<BoardEntity>> BOARD = ENTITIES.register("pattern_board", () -> BlockEntityType.Builder.of(BoardEntity::new, PATTERN_BOARD.get()).build(null));

    private HearthBlocks() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, HostEntity::onUnload);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, HostEntity::onStop);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> {
            e.modify(STACK.get(), all(StackBlock.class));
            e.modify(SURFACE.get(), all(SurfaceBlock.class));
            e.modify(SITE.get(), all(SiteBlock.class));
            e.modify(VESSEL.get(), all(VesselBlock.class));
        });
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STACK.get(), (here, side) -> new SlotsHandler(here));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SURFACE.get(), (here, side) -> new SlotsHandler(here));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SITE.get(), (here, side) -> new SlotsHandler(here));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, VESSEL.get(), (here, side) -> new VesselHandler(here));
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, VESSEL.get(), (here, side) -> new VesselFluids(here, null));
        });
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            e.accept(PATTERN_BOARD);
            e.accept(TRIAL_RACK);
            e.accept(TRIAL_TABLE);
            e.accept(TRIAL_VESSEL);
            e.accept(TRIAL_WHEEL);
        });
    }

    /** Every block of a kind, whichever mod made it. */
    public static Block[] all(final Class<? extends Block> kind) {
        return BuiltInRegistries.BLOCK.stream().filter(kind::isInstance).toArray(Block[]::new);
    }
}
