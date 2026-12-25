package dev.acemagex.effluvia.gear;

import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the gear needs registered. The collector's block and the filters are the pack's own, made through the api. */
public final class GearTypes {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "effluvia");
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "effluvia");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "effluvia");

    /** The fluid of the gas a filter lets through. The fluid and not the gas's id: a client has no gas files, and must name it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> FILTERS = COMPONENTS.registerComponentType("filters",
            b -> b.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));

    @SuppressWarnings("DataFlowIssue")
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CollectorEntity>> COLLECTOR = ENTITIES.register("collector",
            () -> BlockEntityType.Builder.of(CollectorEntity::new).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<CollectorMenu>> COLLECTOR_MENU = MENUS.register("collector",
            () -> new MenuType<>(CollectorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private GearTypes() {
    }

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, GearTypes::blocks);
        modBus.addListener(RegisterCapabilitiesEvent.class, GearTypes::capabilities);
    }

    private static void blocks(final BlockEntityTypeAddBlocksEvent e) {
        final Block[] all = BuiltInRegistries.BLOCK.stream().filter(CollectorBlock.class::isInstance).toArray(Block[]::new);
        if (all.length > 0) {
            e.modify(COLLECTOR.get(), all);
        }
    }

    /** Pipes reach the tank from every side, hoppers the filter from above and below alone. */
    private static void capabilities(final RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, COLLECTOR.get(), (collector, side) -> collector.tank());
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, COLLECTOR.get(),
                (collector, side) -> side != null && side.getAxis() == Direction.Axis.Y ? collector.filter() : null);
    }
}
