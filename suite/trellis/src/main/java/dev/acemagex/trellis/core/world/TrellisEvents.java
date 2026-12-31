package dev.acemagex.trellis.core.world;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.trellis.Trellis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The game's events Trellis listens to: data loads, the test host's ticks, held tiles, the pests' attributes, a seed's tooltip. */
public final class TrellisEvents {

    private TrellisEvents() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(TrellisRegistry.WALKING_PEST.get(), PestEntity.attributes().build());
            e.put(TrellisRegistry.FLYING_PEST.get(), PestEntity.attributes().build());
            e.put(TrellisRegistry.BURROWING_PEST.get(), PestEntity.attributes().build());
        });
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            SeedBook.register(e);
            e.describer(TrellisRegistry.SPECIES.get(), SeedLines::describe);
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            Picked.register(e);
            Pressed.register(e);
            Turned.register(e);
            LastPlanted.register(e);
        });
        TileEffect.Sounds.register(modBus);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, SeedLines::tooltip);
        Boards.finder((level, pos) -> WorldHost.at(level, pos).map(h -> h));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new TrellisData()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            WorldHost.tickAll();
            if (Trellis.TEST) {
                Watches.tickAll();
                Probes.tickAll();
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> {
            WorldHost.forgetAll();
            GardeningTool.forgetAll();
            LastPlanted.forgetAll();
            Watches.forgetAll();
            Probes.forgetAll();
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            GardeningTool.forget(e.getEntity().getUUID());
            LastPlanted.forget(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> GardeningTool.forget(e.getEntity().getUUID()));
        // a player's break of a held tile is cancelled: the garden's acts are its tool's clicks, so a punch changes
        // nothing and fails nothing (the contract's "The tile blocks and their states"). Only where a garden stands: tiles
        // left held by a record pruned from under them can be cleared by hand
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
            final BlockState s = e.getState();
            if (TrellisRegistry.isTile(s.getBlock()) && s.getValue(TileBlocks.HELD) && e.getLevel() instanceof ServerLevel level
                    && Boards.at(level, e.getPos()).isPresent()) e.setCanceled(true);
        });
        if (Trellis.TEST) NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> TrellisCommands.register(e.getDispatcher()));
    }

    /** For a check from outside: is this position a held tile of a board. */
    public static boolean held(final ServerLevel level, final net.minecraft.core.BlockPos pos) {
        final BlockState s = level.getBlockState(pos);
        return TrellisRegistry.isTile(s.getBlock()) && s.getValue(TileBlocks.HELD);
    }
}
