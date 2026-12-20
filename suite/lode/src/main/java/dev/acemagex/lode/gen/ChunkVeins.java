package dev.acemagex.lode.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.lode.api.VeinRecord;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * What Lode keeps with a chunk (sketch section 6), as a NeoForge data attachment saved with the chunk: the veins it
 * placed, and the mark of a placement still to finish. Only a chunk with a vein or a mark carries one.
 *
 * @param format   the format, 1
 * @param pending  planning threw, or ran off the main thread: try again when the chunk next loads
 * @param attempts the placements tried and failed so far; after {@link #MAX_ATTEMPTS} the mark is dropped
 * @param veins    the veins placed, in order
 */
public record ChunkVeins(int format, boolean pending, int attempts, List<VeinRecord> veins) {

    public static final int FORMAT = 1;
    /** Failed placements of one chunk before Lode gives up on it (one error line each). */
    public static final int MAX_ATTEMPTS = 3;
    public static final ChunkVeins NONE = new ChunkVeins(FORMAT, false, 0, List.of());

    static final Codec<VeinRecord> RECORD = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("ore").forGetter(VeinRecord::ore),
            BlockPos.CODEC.fieldOf("centre").forGetter(VeinRecord::centre),
            Codec.INT.fieldOf("size").forGetter(VeinRecord::size)
    ).apply(i, VeinRecord::new));

    public static final Codec<ChunkVeins> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("format", FORMAT).forGetter(ChunkVeins::format),
            Codec.BOOL.optionalFieldOf("pending", false).forGetter(ChunkVeins::pending),
            Codec.INT.optionalFieldOf("attempts", 0).forGetter(ChunkVeins::attempts),
            RECORD.listOf().optionalFieldOf("veins", List.of()).forGetter(ChunkVeins::veins)
    ).apply(i, ChunkVeins::new));

    public ChunkVeins {
        veins = List.copyOf(veins);
    }
}
