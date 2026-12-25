package dev.acemagex.effluvia.world;

import java.util.function.Supplier;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The attachment {@code effluvia:gas}: a chunk's {@link GasTable}, saved with the chunk. */
public final class ChunkTables {

    private static final String MOD_ID = "effluvia";
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);
    private static final Supplier<AttachmentType<GasTable>> GAS = ATTACHMENTS.register("gas",
            () -> AttachmentType.builder(() -> GasTable.EMPTY).serialize(GasTable.CODEC, t -> !t.isEmpty()).build());

    private ChunkTables() {
    }

    public static void register(final IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static GasTable read(final LevelChunk chunk) {
        final GasTable t = chunk.getExistingDataOrNull(GAS);
        return t == null ? GasTable.EMPTY : t;
    }

    /**
     * Gives the chunk a new table and marks it for saving. Only for a chunk just fetched from its level, never one kept from
     * an earlier tick: C2ME saves an unloading chunk on another thread, and a first table put in then would break that. An emptied table stays attached (it is not saved): taking the
     * attachment away while C2ME writes the chunk on another thread would break that write.
     */
    public static void write(final LevelChunk chunk, final GasTable table) {
        // A cloud at rest is looked at now and then and waits no longer than that tick: no reason to save its chunk again.
        if (table.equals(read(chunk))) {
            return;
        }
        chunk.setData(GAS, table);
    }
}
