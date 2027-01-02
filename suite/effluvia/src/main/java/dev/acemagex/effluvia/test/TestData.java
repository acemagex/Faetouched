package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.data.DefinitionReader;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.world.GasData;
import dev.acemagex.effluvia.world.SharedData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * The test gases in the jar's folder {@code effluvia_test/}, added as server data only under {@code -Deffluvia.test=true}, and
 * the row that reads them. The files named {@code bad_}, {@code wrong_way} and {@code into_air} are wrong on purpose.
 * {@code foreign} is right, and has a block for its cloud that Effluvia did not make.
 */
final class TestData {

    /** Each file that is wrong, and what must be said of it. */
    private static final Map<String, List<String>> WRONG = Map.of(
            "emission bad_block", List.of("block: minecraft:stone is not made by EffluviaApi.giving"),
            "gas bad_names", List.of("cloud: there is no block", "fluid: there is no fluid", "settles.into: there is no fluid",
                    "effects[0].effect: there is no mob effect", "effects[1].damage: there is no damage type"),
            "gas wrong_way", List.of("density: makes the gas sink"),
            "reaction bad_names", List.of("with[0].block: there is no block", "burst.particle: there is no particle", "vibration: there is no game event"),
            "reaction bad_state", List.of("with[0].state: minecraft:furnace cannot have litt=true", "result.fluid: minecraft:empty has no block",
                    "burst.particle: there is no particle"),
            "mask bad_names", List.of("item: there is no item"),
            "bleach into_air", List.of("to: must not be air"));

    private TestData() {
    }

    static void onAddPackFinders(final AddPackFindersEvent e) {
        if (e.getPackType() == PackType.SERVER_DATA) {
            e.addPackFinders(ResourceLocation.fromNamespaceAndPath("effluvia", "effluvia_test"), PackType.SERVER_DATA,
                    Component.literal("Effluvia's test gases (test data)"), PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }

    static String row(final MinecraftServer server) {
        final DefinitionReader.Loaded before = GasData.loaded();
        server.reloadResources(server.getPackRepository().getSelectedIds()).join();
        final DefinitionReader.Loaded l = GasData.loaded();
        require(l != before, "a reload did not read the files again");
        final Definitions d = l.definitions();
        require(d.gasIndex("effluvia_test:rising") >= 0 && d.gasIndex("effluvia_test:sinking") >= 0, "a test gas is not loaded: " + l.refused());
        require(d.reactions().stream().anyMatch(r -> r.id().equals("effluvia_test:freeze")), "the test reaction is not loaded: " + l.refused());
        final List<String> sensors = d.sensors().stream().map(Definitions.Sensor::id).sorted().toList();
        require(sensors.equals(List.of("effluvia_test:lit", "effluvia_test:spends")), "the sensors loaded are " + sensors + ": " + l.refused());
        WRONG.forEach((file, faults) -> {
            final List<String> told = l.refused().getOrDefault(file.replace(" ", " effluvia_test:"), List.of());
            faults.forEach(f -> require(told.stream().anyMatch(t -> t.startsWith(f)), file + " should say \"" + f + "\", and says " + told));
        });
        final ByteBuf sent = Unpooled.buffer();
        SharedData.CODEC.encode(sent, GasData.text());
        final String got = SharedData.CODEC.decode(sent);
        require(SharedData.read(got).equals(d), "a client would not read what the server has");
        // As beside a script that runs its own clouds: the file is good, and nothing here moves its gas.
        require(d.gasIndex("effluvia_test:foreign") >= 0, "the gas with another mod's cloud is not loaded: " + l.refused());
        final Definitions shown = SharedData.shown(got);
        require(shown.gasIndex("effluvia_test:foreign") < 0, "a client would show a gas that Effluvia does not run");
        require(shown.gases().size() == d.gases().size() - 1, "a client would show " + shown.gases().size() + " of " + d.gases().size() + " gases");
        return d.gases().size() + " gases and " + d.reactions().size() + " reactions, " + l.refused().size() + " files left out";
    }
}
