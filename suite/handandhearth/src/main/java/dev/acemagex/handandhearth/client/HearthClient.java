package dev.acemagex.handandhearth.client;

import dev.acemagex.handandhearth.HandAndHearth;
import dev.acemagex.handandhearth.stack.Pieces;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Hand and Hearth's client half: a half-worked piece says so, since any item may be one. */
@Mod(value = HandAndHearth.MOD_ID, dist = Dist.CLIENT)
public final class HearthClient {

    public HearthClient() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> {
            if (e.getItemStack().has(Pieces.WORK.get())) e.getToolTip().add(Component.translatable("handandhearth.piece.half_worked").withStyle(ChatFormatting.GRAY));
        });
    }
}
