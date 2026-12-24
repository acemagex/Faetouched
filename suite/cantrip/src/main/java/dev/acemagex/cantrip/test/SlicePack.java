package dev.acemagex.cantrip.test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * The vertical slice's built-in datapack (sketch 8): the folder {@code cantrip_slice/} in Cantrip's jar (with its
 * pack.mcmeta), added as server data, always active and on top, so its Poison override replaces Cantrip's own file. Only
 * under {@code -Dcantrip.test=true}: without it no pack ever sees the slice's placeholder spells. The rows' own folder,
 * {@code cantrip_rows/}, comes the same way.
 */
public final class SlicePack {

    private SlicePack() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("cantrip", "cantrip_slice"), PackType.SERVER_DATA,
                Component.literal("Cantrip's vertical slice (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        // What only the server's rows need, apart from the slice, whose files are counted by tests and copied into the pack.
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("cantrip", "cantrip_rows"), net.minecraft.server.packs.PackType.SERVER_DATA,
                Component.literal("Cantrip's own server rows (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
