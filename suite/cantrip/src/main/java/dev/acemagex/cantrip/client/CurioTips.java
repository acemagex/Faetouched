package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.CurioParts;
import dev.acemagex.cantrip.station.Words;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornSlot;
import dev.acemagex.heddle.api.WornStack;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** What a curio says of itself [contract 3.9]: the effect it starts or adds to, when or how, and which worn curios it meets there.
 *  Any item a pack names in a curio's file, whoever's item it is. */
final class CurioTips {

    private CurioTips() {
    }

    static void add(final ItemTooltipEvent e) {
        final CurioParts parts = CantripItems.sentCurios();
        if (parts.parts().isEmpty()) return;
        for (final CurioParts.Part p : parts.of(e.getItemStack())) {
            final String kind = p.source() ? "curio_source" : "curio_result";
            e.getToolTip().add(Component.translatable(p.source() ? "cantrip.curio.starts" : "cantrip.curio.adds", Words.name("effect", p.effect()).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY));
            final String own = "cantrip." + kind + "_words." + p.id().getNamespace() + "." + p.id().getPath().replace('/', '.');
            if (Language.getInstance().has(own)) e.getToolTip().add(Component.literal(" ").append(Component.translatable(own)).withStyle(ChatFormatting.GRAY));
            final List<ResourceLocation> met = met(e.getEntity(), parts, p);
            final MutableComponent line = met.isEmpty() ? Component.translatable(p.source() ? "cantrip.curio.nothing_adds" : "cantrip.curio.nothing_starts").withStyle(ChatFormatting.DARK_GRAY)
                    : Component.translatable("cantrip.curio.with", Words.all(p.source() ? "curio_result" : "curio_source", met)).withStyle(ChatFormatting.GREEN);
            e.getToolTip().add(Component.literal(" ").append(line));
        }
    }

    /** The other halves of its effect that the reader wears. */
    private static List<ResourceLocation> met(final Player reader, final CurioParts parts, final CurioParts.Part of) {
        if (reader == null) return List.of();
        final TreeSet<ResourceLocation> out = new TreeSet<>();
        for (final WornStack w : HeddleApi.worn().of(reader)) {
            if (!w.slot().group().equals(WornSlot.CURIOS)) continue;
            parts.of(w.stack()).stream().filter(p -> p.source() != of.source() && p.effect().equals(of.effect())).forEach(p -> out.add(p.id()));
        }
        return List.copyOf(out);
    }
}
