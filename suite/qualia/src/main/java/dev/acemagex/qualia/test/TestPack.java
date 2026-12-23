package dev.acemagex.qualia.test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Qualia's test qualia (0.10.0): the folder {@code qualia_test/} in Qualia's jar, added as server data, always active and
 * on top. Only under {@code -Dqualia.test=true}, so no world but a test server's ever sees them. Internal: test only.
 */
public final class TestPack {

    private TestPack() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("qualia", "qualia_test"), PackType.SERVER_DATA,
                Component.literal("Qualia's test qualia (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
