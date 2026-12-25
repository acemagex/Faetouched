package dev.acemagex.nock.stick;

import dev.acemagex.nock.Nock;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The tillering stick and what it keeps. */
public final class NockBlocks {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Nock.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Nock.MOD_ID);

    public static final DeferredBlock<StickBlock> TILLERING_STICK = BLOCKS.registerBlock("tillering_stick", StickBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 3).sound(SoundType.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.BLOCK));

    public static final Supplier<BlockEntityType<StickEntity>> STICK = ENTITIES.register("tillering_stick",
            () -> BlockEntityType.Builder.of(StickEntity::new, TILLERING_STICK.get()).build(null));

    private NockBlocks() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
    }
}
