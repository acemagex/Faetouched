package dev.acemagex.knack.test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Knack's test data (0.4.4): the folder {@code knack_test/} in Knack's jar, added as server data, always active and on top.
 * Only under {@code -Dknack.test=true}, so no world but a test server's ever sees it. Internal: test only.
 */
public final class TestPack {

    private TestPack() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("knack", "knack_test"), PackType.SERVER_DATA,
                Component.literal("Knack's test data"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
