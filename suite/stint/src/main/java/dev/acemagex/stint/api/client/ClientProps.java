package dev.acemagex.stint.api.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.api.StintProp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import org.slf4j.Logger;

/**
 * The props a client holds (Stint 0.2.0): read back from the shown data of the step that owns them, where Stint puts
 * them under {@link StintProp#SHOWN_KEY}. A line that fails to read (a model this client lacks) is skipped and logged.
 * Client thread only.
 */
public final class ClientProps {

    private static final Logger LOG = LogUtils.getLogger();

    private ClientProps() {
    }

    /** The props a step owns, in the order set. */
    public static List<PropLine> of(final ClientStep step) {
        return step.shown().map(ClientProps::read).orElse(List.of());
    }

    /** Every prop of every step of a record, each with its step, in step order. */
    public static List<StintProp> of(final ClientRecord record) {
        final List<StintProp> out = new ArrayList<>();
        for (final ClientStep s : record.steps()) for (final PropLine l : of(s)) out.add(new StintProp(s.id(), l));
        return out;
    }

    private static List<PropLine> read(final CompoundTag shown) {
        if (!shown.contains(StintProp.SHOWN_KEY, Tag.TAG_LIST)) return List.of();
        final var level = Minecraft.getInstance().level;
        final var ops = level == null ? NbtOps.INSTANCE : RegistryOps.create(NbtOps.INSTANCE, level.registryAccess());
        final List<PropLine> out = new ArrayList<>();
        for (final Tag t : shown.getList(StintProp.SHOWN_KEY, Tag.TAG_COMPOUND)) {
            final Optional<PropLine> l = PropLine.CODEC.parse(ops, t).result();
            if (l.isPresent()) out.add(l.get());
            else LOG.debug("Stint: a prop line could not be read and is skipped: {}", t);
        }
        return out;
    }
}
