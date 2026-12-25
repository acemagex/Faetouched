package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.HandAndHearth;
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

/** What every stack keeps, whichever mod or script made its block, and two placeholders to try: a rack and a heap. */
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

    static {
        ITEMS.registerSimpleBlockItem(TRIAL_RACK);
    }

    /** Knows its blocks only once every mod's are there. */
    public static final Supplier<BlockEntityType<StackEntity>> STACK = ENTITIES.register("stack", () -> BlockEntityType.Builder.of(StackEntity::new).build(null));

    private HearthBlocks() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, StackEntity::onUnload);
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, StackEntity::onStop);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> {
            final Block[] all = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof StackBlock).toArray(Block[]::new);
            e.modify(STACK.get(), all);
        });
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STACK.get(), (here, side) -> new StackHandler(here)));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(TRIAL_RACK);
        });
    }
}
