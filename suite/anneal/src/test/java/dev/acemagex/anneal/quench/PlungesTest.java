package dev.acemagex.anneal.quench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.rules.Piece.Plunge;
import dev.acemagex.anneal.rules.Quenched;
import dev.acemagex.anneal.rules.Shaping;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

/** What a smith reads after a plunge: a stroke cut short is told with every result, but for a piece its colour broke. */
class PlungesTest {

    private static final ResourceLocation BLADE = ResourceLocation.fromNamespaceAndPath("anneal", "plain_blade");
    private static final Definitions<String> SHIPPED = Shipped.definitions();
    private static final Shaping SHAPING = SHIPPED.works().get(BLADE).shaping();
    private static final Component WHY = Component.translatable("stint.trace.stroke.released");

    @SuppressWarnings("unchecked")
    private static Component line(final Plunge how, final int burnt, final int cracks, final Optional<Component> cut) {
        // its items are only names here, and nothing asks for them
        final WorkFile<Item> blade = (WorkFile<Item>) (WorkFile<?>) SHIPPED.works().get(BLADE);
        final Piece piece = new Piece(60, 0, burnt, 2, false, SHAPING.blows(), cracks, Piece.UNTOLD, Quenched.NEVER);
        return Plunges.word(how, new Reading(new PieceState(BLADE, piece), blade, SHIPPED.metals().get(blade.metal()), 0, piece), cut);
    }

    private static TranslatableContents word(final Plunge how, final int cracks, final Optional<Component> cut) {
        return (TranslatableContents) line(how, 0, cracks, cut).getContents();
    }

    /** The key of the line, and that the reason comes first in it exactly when the stroke was cut short. */
    private static void says(final String key, final boolean reason, final Plunge how, final int cracks) throws IOException {
        final JsonObject words = JsonParser.parseString(Files.readString(Path.of(System.getProperty("anneal.data"), "anneal").resolve("../../assets/anneal/lang/en_us.json"))).getAsJsonObject();
        final TranslatableContents whole = word(how, cracks, Optional.empty());
        final TranslatableContents cut = word(how, cracks, Optional.of(WHY));
        assertEquals(key, whole.getKey());
        assertEquals(reason ? key + ".cut" : key, cut.getKey());
        assertEquals(reason, Arrays.asList(cut.getArgs()).indexOf(WHY) == 0, cut.getKey());
        for (final TranslatableContents line : new TranslatableContents[] {whole, cut}) {
            assertTrue(words.has(line.getKey()), line.getKey());
            assertEquals(words.get(line.getKey()).getAsString().split("%s", -1).length - 1, line.getArgs().length, "the blanks of " + line.getKey());
        }
    }

    @Test
    void theReasonComesFirstWhateverTheColourMadeOfThePiece() throws IOException {
        final int near = SHAPING.crack().warn();
        says("anneal.quench.hardened", true, Plunge.HARDENED, 0);
        says("anneal.quench.soft", true, Plunge.SOFT, 0);
        says("anneal.quench.cracked", true, Plunge.CRACKED, near - 1);
        says("anneal.quench.cracked.near", true, Plunge.CRACKED, near);
        says("anneal.lost.broken", false, Plunge.BROKEN, SHAPING.crack().most());
    }

    /** Beside the reason there is little room left in the window. */
    @Test
    void afterTheReasonTheDangerIsSaidInFewWords() {
        for (final Plunge how : List.of(Plunge.HARDENED, Plunge.SOFT)) {
            assertEquals("anneal.danger.spent.short", danger(how, Optional.empty()));
            assertEquals("anneal.danger.spent.cut", danger(how, Optional.of(WHY)));
        }
    }

    private static String danger(final Plunge how, final Optional<Component> cut) {
        return ((TranslatableContents) line(how, SHAPING.burn().most(), 0, cut).getSiblings().getLast().getContents()).getKey();
    }
}
