package dev.acemagex.lode.test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Lode's test ores (B-166, rule 8): the folder {@code lode_test/} in Lode's jar, added as server data, always active and
 * on top. Only under {@code -Dlode.test=true}, so no world but a test server ever sees them. The ores use vanilla blocks
 * (stone and deepslate hosts; emerald, diamond, gold and lapis vein blocks) so a bare server with no pack can run them.
 */
public final class TestPack {

    private TestPack() {
    }

    public static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA) return;
        e.addPackFinders(ResourceLocation.fromNamespaceAndPath("lode", "lode_test"), PackType.SERVER_DATA,
                Component.literal("Lode's test ores (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
