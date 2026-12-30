package dev.acemagex.heddle.activity;

import com.mojang.logging.LogUtils;
import java.util.function.LongSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The player's own clock (suite/heddle/docs/activities.md): ticks spent in the world, kept as an offset over the game's
 * time ({@code clock = offset + overworld game time}; every dimension's game time is the overworld's,
 * {@code DerivedLevelData.getGameTime}). The attachment {@code heddle:player_clock} saves, at every save of the
 * player's data, the clock's value at that moment ({@code {format: 1, saved: <ticks>}}); reading it back sets the offset
 * from the game's time then, so the clock stands still while the player is away and, after a crash, resumes from the
 * last autosave. Kept through death; sent to the player only (the offset), by NeoForge on login, respawn and travel. A
 * plain attachment, not a {@code PlayerData}: it never changes during play. Internal.
 */
public final class PlayerClock {

    private static final Logger LOG = LogUtils.getLogger();
    static final int FORMAT = 1;

    /** One player's clock: an offset over a game-time source. */
    public static final class State {
        private final LongSupplier gameTime;
        private final long offset;

        State(final LongSupplier gameTime, final long offset) {
            this.gameTime = gameTime;
            this.offset = offset;
        }

        /** A clock reading {@code clock} now. */
        static State reading(final LongSupplier gameTime, final long clock) {
            return new State(gameTime, clock - gameTime.getAsLong());
        }

        public long now() {
            return offset + gameTime.getAsLong();
        }

        long offset() {
            return offset;
        }
    }

    private PlayerClock() {
    }

    static LongSupplier gameTimeOf(final IAttachmentHolder holder) {
        if (holder instanceof Player p) return () -> p.level().getGameTime();
        throw new IllegalStateException("heddle:player_clock is kept on players only, not " + holder);
    }

    /** The saved form: the clock's value now. */
    static CompoundTag write(final State s) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("format", FORMAT);
        tag.putLong("saved", s.now());
        return tag;
    }

    /** Reads a saved clock against a game-time source; a form it cannot read starts the clock at 0, with a log line. */
    static State read(final LongSupplier gameTime, @Nullable final Tag tag) {
        if (tag instanceof CompoundTag c && c.contains("format", Tag.TAG_ANY_NUMERIC) && c.contains("saved", Tag.TAG_ANY_NUMERIC)) {
            final int format = c.getInt("format");
            if (format == FORMAT) return State.reading(gameTime, c.getLong("saved"));
            LOG.error("Heddle: a player's clock is saved in format {}, which this version does not read ({}); it starts at 0", format, FORMAT);
        } else {
            LOG.error("Heddle: a player's clock could not be read; it starts at 0");
        }
        return State.reading(gameTime, 0);
    }

    static AttachmentType<State> type() {
        return AttachmentType.<State>builder(holder -> State.reading(gameTimeOf(holder), 0))
                .serialize(new IAttachmentSerializer<Tag, State>() {
                    @Override
                    public State read(final IAttachmentHolder holder, final Tag tag, final HolderLookup.Provider provider) {
                        return PlayerClock.read(gameTimeOf(holder), tag);
                    }

                    @Override
                    public Tag write(final State attachment, final HolderLookup.Provider provider) {
                        return PlayerClock.write(attachment);
                    }
                })
                .copyOnDeath()
                .sync(new AttachmentSyncHandler<State>() {
                    @Override
                    public boolean sendToPlayer(final IAttachmentHolder holder, final ServerPlayer to) {
                        return holder == to;
                    }

                    @Override
                    public void write(final RegistryFriendlyByteBuf buf, final State attachment, final boolean initialSync) {
                        buf.writeLong(attachment.offset());
                    }

                    @Override
                    public State read(final IAttachmentHolder holder, final RegistryFriendlyByteBuf buf, @Nullable final State previousValue) {
                        return new State(gameTimeOf(holder), buf.readLong());
                    }
                })
                .build();
    }
}
