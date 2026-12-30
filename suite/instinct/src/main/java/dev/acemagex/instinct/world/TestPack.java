package dev.acemagex.instinct.world;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Instinct's test creatures: the folder {@code instinct_test/} in its jar as server data, and the rows that play them
 * ({@link Rows}). Only under {@code -Dinstinct.test=true}: they give minds to creatures of the game itself.
 */
public final class TestPack {
    public static final boolean ON = Boolean.getBoolean("instinct.test");

    private TestPack() {
    }

    public static void register(final IEventBus mod, final IEventBus game, final Minds minds) {
        if (!ON) return;
        mod.addListener(AddPackFindersEvent.class, e -> {
            if (e.getPackType() != PackType.SERVER_DATA) return;
            e.addPackFinders(ResourceLocation.fromNamespaceAndPath("instinct", "instinct_test"), PackType.SERVER_DATA,
                    Component.literal("Instinct's test creatures (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        });
        Tasks.forTests("break_down", life -> {
            throw new IllegalStateException("a planned fault");
        });
        mod.addListener(RegisterHeddleEvent.class, Rows::registerHeddle);
        new Rows(minds).register(game);
        WayRows.register(game);
        new LandRows().register(game);
        new WayCost().register(game);
        new PlaceTrial(minds).register(game);
    }
}
