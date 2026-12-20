package dev.acemagex.lode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.gen.ChunkVeins;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The chunk record's codec (sketch section 6): what is saved with a chunk comes back the same. */
class ChunkVeinsTest {

    static final ChunkVeins SAMPLE = new ChunkVeins(1, false, 1, List.of(
            new VeinRecord(ResourceLocation.parse("mypack:tin"), new BlockPos(17, 40, -5), 31),
            new VeinRecord(ResourceLocation.parse("mypack:deepslate_tin"), new BlockPos(20, -30, -9), 12)));

    @Test
    void aRecordComesBackTheSame() {
        final JsonElement saved = ChunkVeins.CODEC.encodeStart(JsonOps.INSTANCE, SAMPLE).getOrThrow();
        assertEquals(SAMPLE, ChunkVeins.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        // Control: the comparison sees a change, so the round trip above is not passing on nothing.
        final JsonElement changed = JsonParser.parseString(saved.toString().replace("31", "30"));
        assertNotEquals(SAMPLE, ChunkVeins.CODEC.parse(JsonOps.INSTANCE, changed).getOrThrow());
    }

    @Test
    void aMarkReadsWithItsDefaults() {
        final ChunkVeins mark = ChunkVeins.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"pending\": true}")).getOrThrow();
        assertEquals(new ChunkVeins(1, true, 0, List.of()), mark);
    }
}
