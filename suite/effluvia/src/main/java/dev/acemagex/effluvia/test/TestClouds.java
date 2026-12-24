package dev.acemagex.effluvia.test;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.cloud.CloudBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The clouds and the one other block the server rows use, registered only under {@code -Deffluvia.test=true}. */
public final class TestClouds {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("effluvia");
    static final DeferredBlock<CloudBlock> RISING = BLOCKS.register("test_rising", () -> new CloudBlock(new CloudLook(true, 0xE8EEF2, 7)));
    static final DeferredBlock<CloudBlock> SINKING = BLOCKS.register("test_sinking", () -> new CloudBlock(new CloudLook(false, 0x6B8F3A, 0)));
    static final DeferredBlock<CloudBlock> BURNING = BLOCKS.register("test_burning", () -> new CloudBlock(new CloudLook(true, 0xC05020, 0)));
    /** Stands for another mod's broken block. */
    static final DeferredBlock<Block> THROWING = BLOCKS.register("test_throwing", () -> new Block(BlockBehaviour.Properties.of()) {
        @Override
        protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block block, final BlockPos from, final boolean moved) {
            throw new IllegalStateException("effluvia:test_throwing throws on purpose");
        }
    });

    private TestClouds() {
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        modBus.addListener(AddPackFindersEvent.class, TestData::onAddPackFinders);
        final TestCommand command = new TestCommand();
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> command.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> command.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> command.stopped());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerStoppingEvent.class, e -> SaveRow.stopping(e.getServer()));
    }
}
