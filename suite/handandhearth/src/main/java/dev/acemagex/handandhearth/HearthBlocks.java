package dev.acemagex.handandhearth;

import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.SlotsHandler;
import dev.acemagex.handandhearth.stack.StackBlock;
import dev.acemagex.handandhearth.stack.StackEntity;
import dev.acemagex.handandhearth.surface.Grid;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import dev.acemagex.handandhearth.surface.SurfaceEntity;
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

/** What every stack and every surface keeps, whichever mod or script made its block, and three placeholders to try: a rack, a heap and a table. */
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

    static {
        ITEMS.registerSimpleBlockItem(TRIAL_RACK);
        ITEMS.registerSimpleBlockItem(TRIAL_TABLE);
    }

    /** These two know their blocks only once every mod's are there. */
    public static final Supplier<BlockEntityType<StackEntity>> STACK = ENTITIES.register("stack", () -> BlockEntityType.Builder.of(StackEntity::new).build(null));
    public static final Supplier<BlockEntityType<SurfaceEntity>> SURFACE = ENTITIES.register("surface", () -> BlockEntityType.Builder.of(SurfaceEntity::new).build(null));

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
        });
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STACK.get(), (here, side) -> new SlotsHandler(here));
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SURFACE.get(), (here, side) -> new SlotsHandler(here));
        });
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            e.accept(TRIAL_RACK);
            e.accept(TRIAL_TABLE);
        });
    }

    private static Block[] all(final Class<? extends Block> kind) {
        return BuiltInRegistries.BLOCK.stream().filter(kind::isInstance).toArray(Block[]::new);
    }
}
