package dev.acemagex.anneal.strike;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Quenched;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

/** 0.2.1: a good blow on a bar is counted out, one on a plate is not: its rings show how far it is. */
class ShapedLineTest {

    private static final Path KNEE = Path.of(System.getProperty("anneal.data")).resolveSibling("anneal_test/data/anneal_test/anneal/work/knee.json");
    private static final ResourceLocation BLADE = ResourceLocation.fromNamespaceAndPath("anneal", "plain_blade");
    private static final Definitions<String> SHIPPED = Shipped.definitions();

    private static WorkFile<String> knee() throws IOException {
        final JsonObject o = JsonParser.parseString(Files.readString(KNEE)).getAsJsonObject();
        // read by Definitions, before the rest
        o.remove("format");
        return WorkFile.codec(Codec.STRING).parse(JsonOps.INSTANCE, o).getOrThrow();
    }

    @SuppressWarnings("unchecked")
    private static Component said(final WorkFile<String> work, final int blows) {
        final Piece piece = new Piece(800, 0, 0, 1, false, blows, 0, Piece.UNTOLD, Quenched.NEVER);
        // its items are only names here, and nothing asks for them
        final WorkFile<Item> file = (WorkFile<Item>) (WorkFile<?>) work;
        return StrikeStep.shaped(new Reading(new PieceState(BLADE, piece), file, SHIPPED.metals().get(SHIPPED.works().get(BLADE).metal()), 0, piece), Component.literal("a name"));
    }

    private static List<Object> counted(final Component line) {
        final TranslatableContents words = (TranslatableContents) line.getContents();
        return List.of(words.getKey(), List.of(words.getArgs()));
    }

    @Test
    void aBarIsCountedOut() {
        final WorkFile<String> blade = SHIPPED.works().get(BLADE);
        assertEquals(List.of("anneal.strike.shaped", List.of(Component.literal("a name"), 1, blade.shaping().blows())), counted(said(blade, 1)));
    }

    @Test
    void aPlateIsNot() throws IOException {
        final WorkFile<String> knee = knee();
        for (int blows = 1; blows < knee.shaping().blows(); blows++) {
            assertEquals(CommonComponents.EMPTY, said(knee, blows), "after " + blows);
        }
        assertEquals(List.of("anneal.plate.dents_left", List.of()), counted(said(knee, knee.shaping().blows())), "in shape, with a dent left");
    }
}
