package dev.acemagex.handandhearth.client;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.board.Served;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.vessel.VesselBlock;
import dev.acemagex.handandhearth.vessel.VesselEntity;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Hand and Hearth's client half: a half-worked piece says so, since any item may be one, what is in a vessel has its colour, and the station a board serves is outlined. */
@Mod(value = HandAndHearth.MOD_ID, dist = Dist.CLIENT)
public final class HearthClient {

    public HearthClient(final IEventBus modBus) {
        final ServedOutline served = new ServedOutline();
        Served.shown = served::show;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> served.tick());
        modBus.addListener(RegisterColorHandlersEvent.Block.class, e -> e.register(HearthClient::tint, HearthBlocks.all(VesselBlock.class)));
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> {
            if (e.getItemStack().has(Pieces.WORK.get())) e.getToolTip().add(Component.translatable("handandhearth.piece.half_worked").withStyle(ChatFormatting.GRAY));
        });
    }

    /** The colour a file gives what is in a vessel, else the fluid's own as it is at that place. */
    private static int tint(final BlockState state, @Nullable final BlockAndTintGetter level, @Nullable final BlockPos pos, final int index) {
        if (index != 0 || level == null || pos == null || !(level.getBlockEntity(pos) instanceof final VesselEntity here)) return -1;
        if (here.colour().isPresent()) return here.colour().getAsInt();
        final Fluid fluid = here.tinted();
        return fluid == Fluids.EMPTY ? -1 : IClientFluidTypeExtensions.of(fluid).getTintColor(fluid.defaultFluidState(), level, pos);
    }
}
