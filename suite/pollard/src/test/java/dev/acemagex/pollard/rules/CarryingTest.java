package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the data map of carrying says, and what a load costs. */
class CarryingTest {

    private static DataResult<Carrying> read(final String json) {
        return Carrying.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static Timber stem(final int length, final int radius) {
        final List<Timber.Block> wood = new ArrayList<>();
        for (int up = 0; up < length; up++) wood.add(Timber.Block.grown(new BlockPos(0, up, 0), radius, new int[] {up > 0 ? radius : 0, up < length - 1 ? radius : 0, 0, 0, 0, 0}, 0));
        return Timber.felled(ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak"), Direction.NORTH, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet());
    }

    /** As the author has it: lengths of 1 or 2 blocks go on the shoulder and slow the carrier, longer ones are dragged. */
    @Test
    void theShippedFileIsTheAuthors() throws IOException {
        final Path file = Path.of(System.getProperty("pollard.data"), "data_maps/entity_type/carrying.json");
        final Carrying shipped = Carrying.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("values").get("pollard:felled_log")).getOrThrow();
        assertTrue(shipped.shoulders(stem(1, 8)) && shipped.shoulders(stem(2, 24)));
        assertFalse(shipped.shoulders(stem(3, 4)));
        for (int length = 1; length < 12; length++) assertTrue(shipped.load(stem(length, 8)).speed(stem(length, 8)) < 1, length + " blocks cost nothing");
    }

    @Test
    void moreWoodIsSlowerDownToTheLeast() {
        final Carrying.Load load = new Carrying.Load(0.1, 0.4);
        // 8 pixels are a block thick, a log's worth to each block
        assertEquals(0.9, load.speed(stem(1, 8)), 1e-9);
        assertEquals(0.8, load.speed(stem(2, 8)), 1e-9);
        assertEquals(1 - 0.1 / 4, load.speed(stem(1, 4)), 1e-9);
        assertEquals(0.4, load.speed(stem(2, 24)), 1e-9);
    }

    @Test
    void aSlipIsRefused() {
        final String load = "{\"slows\":0.1,\"least\":0.4}";
        assertEquals(new Carrying(2, new Carrying.Load(0.1, 0.4), new Carrying.Load(0, 1)),
                read("{\"shoulder_length\":2,\"shoulder\":" + load + ",\"drag\":{\"slows\":0,\"least\":1}}").getOrThrow());
        for (final String bad : new String[] {"{}", "{\"shoulder_length\":2,\"shoulder\":" + load + "}", "{\"shoulder_length\":1.5,\"shoulder\":" + load + ",\"drag\":" + load + "}",
                "{\"shoulder_length\":-1,\"shoulder\":" + load + ",\"drag\":" + load + "}", "{\"shoulder_length\":2,\"shoulder\":" + load + ",\"drag\":" + load + ",\"heavy\":1}",
                "{\"shoulder_length\":2,\"shoulder\":" + load + ",\"drag\":{\"slows\":0.1,\"least\":0}}", "{\"shoulder_length\":2,\"shoulder\":" + load + ",\"drag\":{\"slows\":0.1,\"least\":0.4,\"most\":1}}"}) {
            assertTrue(read(bad).isError(), bad + " was taken");
        }
    }
}
