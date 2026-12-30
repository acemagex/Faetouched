package dev.acemagex.stint.golem;

import dev.acemagex.stint.Stint;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All that golems register, whether they are switched on or not: both sides must know the same things. Names, looks and numbers are placeholders. */
public final class GolemThings {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Stint.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Stint.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Stint.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Stint.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Stint.MOD_ID);

    /** Which recording a stack names, and what it says of it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Craft>> CRAFT = COMPONENTS.register("recorded_craft",
            () -> DataComponentType.<Craft>builder().persistent(Craft.CODEC).networkSynchronized(Craft.STREAM_CODEC).build());

    /** The pieces a charm remembers. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Remembered>> REMEMBERED = COMPONENTS.register("remembered_crafts",
            () -> DataComponentType.<Remembered>builder().persistent(Remembered.CODEC).networkSynchronized(Remembered.STREAM_CODEC).build());

    public static final DeferredBlock<HearthBlock> HEARTH = BLOCKS.register("golem_hearth", () -> new HearthBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_ORANGE).strength(2F, 6F).sound(SoundType.MUD_BRICKS).lightLevel(s -> s.getValue(HearthBlock.LIT) ? 10 : 0)));
    public static final DeferredItem<BlockItem> HEARTH_ITEM = ITEMS.registerSimpleBlockItem(HEARTH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HearthEntity>> HEARTH_ENTITY = BLOCK_ENTITIES.register("golem_hearth",
            () -> BlockEntityType.Builder.of(HearthEntity::new, HEARTH.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<Golem>> GOLEM = ENTITIES.register("golem",
            () -> EntityType.Builder.<Golem>of(Golem::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.55F).clientTrackingRange(8).build("stint:golem"));

    public static final DeferredItem<CharmItem> CHARM = ITEMS.registerItem("golem_charm", CharmItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlankItem> BLANK = ITEMS.registerItem("blank_recording", BlankItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<RecordingItem> RECORDING = ITEMS.registerItem("recording", RecordingItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BodyItem> BODY = ITEMS.registerItem("golem_body", BodyItem::new, new Item.Properties().stacksTo(1));

    private GolemThings() {
    }

    static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
    }
}
