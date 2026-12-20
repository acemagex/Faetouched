package dev.acemagex.qualia.value;

import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeChangedEvent;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.attachment.AttachmentType;
import dev.acemagex.qualia.quale.QualeSet;

/**
 * Reading and writing {@code qualia:values} on entities: the one writer of the attachment. A value is immutable: each
 * write lands a new set and calls {@code setData}, or {@code removeData} when nothing is left, so NeoForge saves and syncs
 * it; a write that changes nothing touches nothing (no sync packet, no event).
 */
public final class EntityValues {

    private final Supplier<AttachmentType<QualiaValues>> type;
    private final Consumer<QualeChangedEvent> changed;

    /**
     * @param changed told of each quale whose stored value changed on an entity, on the logical server
     */
    public EntityValues(final Supplier<AttachmentType<QualiaValues>> type, final Consumer<QualeChangedEvent> changed) {
        this.type = type;
        this.changed = changed;
    }

    public AttachmentType<QualiaValues> type() {
        return type.get();
    }

    /** The entity's values, or null when it carries none. Never creates the attachment. */
    public QualiaValues get(final Entity entity) {
        final QualiaValues v = entity.getExistingDataOrNull(type.get());
        return v == null || v.isEmpty() ? null : v;
    }

    /**
     * Puts a landed set on the entity: null or empty removes the attachment. Compares first, so an unchanged set writes
     * nothing; on the server, posts one change per quale that differs.
     *
     * @param qualia the definitions, for the defaults named in the change notices
     */
    public void put(final Entity entity, final QualiaValues values, final Function<ResourceLocation, Optional<Quale>> qualia) {
        final QualiaValues before = get(entity);
        final QualiaValues after = values == null || values.isEmpty() ? null : values;
        if (Objects.equals(before, after)) return;
        if (after == null) entity.removeData(type.get());
        else entity.setData(type.get(), after);
        if (entity.level().isClientSide()) return;
        final TreeSet<ResourceLocation> keys = new TreeSet<>(QualeSet.ORDER);
        if (before != null) keys.addAll(before.map().keySet());
        if (after != null) keys.addAll(after.map().keySet());
        for (final ResourceLocation id : keys) {
            final Integer a = before == null ? null : before.get(id);
            final Integer b = after == null ? null : after.get(id);
            if (Objects.equals(a, b)) continue;
            final int dflt = qualia.apply(id).map(Quale::defaultValue).orElse(0);
            changed.accept(new QualeChangedEvent(entity, id, a == null ? dflt : a, a != null, b == null ? dflt : b, b != null));
        }
    }

    /** Sets one value on an entity; refused changes nothing. Writes are the server's: refused on a client. */
    public DataResult<Unit> set(final Entity entity, final Quale quale, final int value, final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (entity.level().isClientSide()) return DataResult.error(() -> "an entity's qualia are written on the server only (a client's write would be overwritten by the next sync)");
        final DataResult<Optional<QualiaValues>> r = Values.set(get(entity), Carrier.ENTITY, quale, value, qualia);
        if (r.error().isPresent()) return r.map(x -> Unit.INSTANCE);
        put(entity, r.getOrThrow().orElse(null), qualia);
        return DataResult.success(Unit.INSTANCE);
    }

    /** Takes one quale off an entity (server only; nothing on a client). */
    public void clear(final Entity entity, final ResourceLocation quale, final Function<ResourceLocation, Optional<Quale>> qualia) {
        if (entity.level().isClientSide()) return;
        put(entity, Values.clear(get(entity), quale, qualia), qualia);
    }
}
