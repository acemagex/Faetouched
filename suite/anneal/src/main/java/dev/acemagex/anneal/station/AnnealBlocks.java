package dev.acemagex.anneal.station;

import dev.acemagex.anneal.Anneal;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The stations and what each keeps. */
public final class AnnealBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Anneal.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Anneal.MOD_ID);

    public static final DeferredBlock<HearthBlock> FORGE_HEARTH = BLOCKS.registerBlock("forge_hearth", HearthBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5f).sound(SoundType.STONE).lightLevel(s -> s.getValue(HearthBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<SmithsAnvilBlock> SMITHS_ANVIL = BLOCKS.registerBlock("smiths_anvil", SmithsAnvilBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5, 1200).sound(SoundType.ANVIL).noOcclusion());

    public static final DeferredBlock<QuenchTroughBlock> QUENCH_TROUGH = BLOCKS.registerBlock("quench_trough", QuenchTroughBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<BloomeryBlock> BLOOMERY = BLOCKS.registerBlock("bloomery", BloomeryBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5f).sound(SoundType.STONE).lightLevel(s -> s.getValue(BloomeryBlock.LIT) ? 13 : 0));

    public static final Supplier<BlockEntityType<HearthEntity>> HEARTH = ENTITIES.register("forge_hearth",
            () -> BlockEntityType.Builder.of(HearthEntity::new, FORGE_HEARTH.get()).build(null));
    public static final Supplier<BlockEntityType<AnvilEntity>> ANVIL = ENTITIES.register("smiths_anvil",
            () -> BlockEntityType.Builder.of(AnvilEntity::new, SMITHS_ANVIL.get()).build(null));
    public static final Supplier<BlockEntityType<TroughEntity>> TROUGH = ENTITIES.register("quench_trough",
            () -> BlockEntityType.Builder.of(TroughEntity::new, QUENCH_TROUGH.get()).build(null));

    public static final Supplier<BlockEntityType<BloomeryEntity>> BLOOMERY_ENTITY = ENTITIES.register("bloomery",
            () -> BlockEntityType.Builder.of(BloomeryEntity::new, BLOOMERY.get()).build(null));

    private AnnealBlocks() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        // fuel only, from every side: no hopper reaches the ore or a piece
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BLOOMERY_ENTITY.get(), (furnace, side) -> furnace.machines()));
        modBus.addListener(RegisterCapabilitiesEvent.class, e -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HEARTH.get(), (hearth, side) -> hearth.machines()));
    }
}
