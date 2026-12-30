package dev.acemagex.qualia.effect;

import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

/**
 * {@code qualia:health}, on an entity that carries one of Qualia's maximum-health modifiers: its real health kept aside
 * across a load (suite/qualia/docs/effects-attributes.md, "Health"). Every modifier is transient, so during a load the game clamps
 * the saved health to the maximum without Qualia's modifier; this attachment holds the saved health as a pending value
 * until the join step has put the modifiers back and then the health. Saved with the entity, not synced, not copied on
 * death (NeoForge copies it on a clone that is not a death, which brings a player's health out of the End).
 *
 * <p>Saved as {@code {format: 1, health: <float>}} since 0.8.2 (B-114); the bare {@code {health: <float>}} of 0.5.0 to
 * 0.8.1 is still read. A newer format holds nothing (the health is then the game's own, clamped), and the next save
 * writes the current form.
 */
public final class KeptHealth {

    /** The saved form's format: read and written. */
    public static final int FORMAT = 1;
    private static final String KEY = "health";
    private static final String FORMAT_KEY = "format";

    private final IAttachmentHolder holder;
    @Nullable
    private Float pending;

    public KeptHealth(final IAttachmentHolder holder) {
        this.holder = holder;
    }

    /** The health read at a load, held until the join step puts it back; null when none is held. */
    @Nullable
    public Float pending() {
        return pending;
    }

    public void clearPending() {
        pending = null;
    }

    /** Written: the pending value while one is held (a mob loaded and saved again before it joins), else the health now. */
    public static final IAttachmentSerializer<CompoundTag, KeptHealth> SERIALIZER = new IAttachmentSerializer<>() {
        @Override
        public KeptHealth read(final IAttachmentHolder holder, final CompoundTag tag, final HolderLookup.Provider provider) {
            final KeptHealth kept = new KeptHealth(holder);
            // A load into an entity already in a level (/data merge) clamps nothing, so keeps no pending value.
            final boolean readable = !tag.contains(FORMAT_KEY) || tag.getInt(FORMAT_KEY) == FORMAT;
            if (readable && tag.contains(KEY) && !(holder instanceof Entity e && e.isAddedToLevel())) kept.pending = tag.getFloat(KEY);
            return kept;
        }

        @Override
        @Nullable
        public CompoundTag write(final KeptHealth kept, final HolderLookup.Provider provider) {
            final float health;
            if (kept.pending != null) health = kept.pending;
            else if (kept.holder instanceof LivingEntity living) health = living.getHealth();
            else return null;
            final CompoundTag tag = new CompoundTag();
            tag.putInt(FORMAT_KEY, FORMAT);
            tag.putFloat(KEY, health);
            return tag;
        }
    };
}
