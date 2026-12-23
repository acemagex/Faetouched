package dev.acemagex.heddle.hold;

import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldState;
import dev.acemagex.heddle.api.HoldView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The line of chunk holds (0.22.0) and which of them have room. The state of every hold follows from its place in line
 * and the caps alone ({@link #settle}), so a release, a lowered cap and a new request are one rule. No world in here.
 * Server thread only.
 */
final class HoldBook {

    /** What a hold is found by: one per service and block. */
    record Key(ResourceLocation service, ResourceKey<Level> dimension, BlockPos at) {
        Key {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(dimension, "dimension");
            at = at.immutable();
        }
    }

    /** The server's limits, as its config file has them now. */
    record Caps(int perPlayer, int perServer, int maxMargin) { }

    /** One hold. {@code margin} is what was asked for; what it gets is bounded by the caps when it is read. */
    static final class Hold {
        final Key key;
        int margin;
        Optional<UUID> player;
        HoldState state;
        HoldLimit limit;
        /** Game time its state began. */
        long since;
        /** Whether its service asked for it since the server started; a new one is confirmed at once. */
        boolean confirmed;
        /** How many ticks its chunk has been loaded while it waited to be confirmed. */
        int waited;

        Hold(final Key key, final int margin, final Optional<UUID> player, final HoldState state, final HoldLimit limit, final long since) {
            this.key = key;
            this.margin = margin;
            this.player = player;
            this.state = state;
            this.limit = limit;
            this.since = since;
        }

        HoldView view(final Caps caps) {
            return new HoldView(key.service(), key.dimension(), key.at(), Math.min(margin, caps.maxMargin()), player, state, since, limit);
        }
    }

    /** In line order: the order of each hold's first request. */
    private final Map<Key, Hold> line = new LinkedHashMap<>();

    Collection<Hold> all() {
        return Collections.unmodifiableCollection(line.values());
    }

    @Nullable
    Hold get(final Key key) {
        return line.get(key);
    }

    /** Puts a hold read from a save at the end of the line, unconfirmed. */
    void read(final Hold hold) {
        line.putIfAbsent(hold.key, hold);
    }

    /**
     * Asks for a hold or confirms one, then settles the line.
     *
     * @return the other holds whose state changed by it (one that was moved to another player can make or take room)
     */
    List<Hold> request(final Key key, final int margin, final Optional<UUID> player, final Caps caps, final long now) {
        final Hold there = line.get(key);
        if (there == null) {
            final Hold made = new Hold(key, margin, player, HoldState.FROZEN, HoldLimit.NONE, now);
            made.confirmed = true;
            line.put(key, made);
        } else {
            there.margin = margin;
            there.player = player;
            there.confirmed = true;
        }
        final List<Hold> changed = settle(caps, now);
        changed.removeIf(h -> h.key.equals(key));
        return changed;
    }

    /** Takes a hold out of the line; the caller settles it afterwards. */
    @Nullable
    Hold remove(final Key key) {
        return line.remove(key);
    }

    /**
     * Gives room to the first in line, as far as the caps go: a hold is held unless its player or the server already has
     * as many held ones before it. One that waits takes no room, so those behind it may still have some.
     *
     * @return the holds whose state changed, in line order
     */
    List<Hold> settle(final Caps caps, final long now) {
        final List<Hold> changed = new ArrayList<>();
        final Map<UUID, Integer> byPlayer = new HashMap<>();
        int held = 0;
        for (final Hold h : line.values()) {
            final int his = h.player.map(p -> byPlayer.getOrDefault(p, 0)).orElse(0);
            final HoldLimit limit;
            if (h.player.isPresent() && his >= caps.perPlayer()) limit = HoldLimit.PLAYER;
            else if (held >= caps.perServer()) limit = HoldLimit.SERVER;
            else limit = HoldLimit.NONE;
            if (limit == HoldLimit.NONE) {
                held++;
                h.player.ifPresent(p -> byPlayer.merge(p, 1, Integer::sum));
            }
            h.limit = limit;
            final HoldState state = limit == HoldLimit.NONE ? HoldState.HELD : HoldState.FROZEN;
            if (state != h.state) {
                h.state = state;
                h.since = now;
                changed.add(h);
            }
        }
        return changed;
    }
}
