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
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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
        private static final long RUNS = -1;

        final Key key;
        int margin;
        Optional<UUID> player;
        HoldState state;
        /** The state its service knows of. */
        HoldState told;
        HoldLimit limit = HoldLimit.NONE;
        /** Game time its state began. */
        long since;
        /** Game time it was made. */
        final long begun;
        /** Whether its service asked for it since the server started; a new one is confirmed at once. */
        boolean confirmed;
        /** How many ticks its block could have asked in while it waited to be confirmed. */
        int waited;
        /** How many ticks the place stood still, without the stretch it may be in now. */
        private long stood;
        /** Game time the stretch it stands still in began, or {@link #RUNS}. */
        private long stopped = RUNS;

        Hold(final Key key, final int margin, final Optional<UUID> player, final HoldState state, final long since, final long begun) {
            this.key = key;
            this.margin = margin;
            this.player = player;
            this.state = state;
            this.told = state;
            this.since = since;
            this.begun = begun;
        }

        HoldView view(final Caps caps, final long now) {
            return new HoldView(key.service(), key.dimension(), key.at(), Math.min(margin, caps.maxMargin()), player, state, since, limit, time(now), begun);
        }

        /** The place's own clock: game time without the ticks it stood still. */
        long time(final long now) {
            return (stopped == RUNS ? now : stopped) - stood;
        }

        /** Lets its clock run or stand still from now on; whether that is a change. */
        boolean run(final boolean runs, final long now) {
            if (runs == (stopped == RUNS)) return false;
            if (runs) {
                stood += Math.max(0, now - stopped);
                stopped = RUNS;
            } else {
                stopped = now;
            }
            return true;
        }

        void save(final CompoundTag t) {
            t.putString("service", key.service().toString());
            t.putString("dimension", key.dimension().location().toString());
            t.putIntArray("at", new int[] {key.at().getX(), key.at().getY(), key.at().getZ()});
            t.putInt("margin", margin);
            player.ifPresent(p -> t.putUUID("player", p));
            t.putBoolean("held", state == HoldState.HELD);
            t.putLong("since", since);
            t.putLong("begun", begun);
            t.putLong("stood", stood);
            if (stopped != RUNS) t.putLong("stopped", stopped);
        }

        /** @throws RuntimeException if it cannot be read */
        static Hold read(final CompoundTag t) {
            final int[] at = t.getIntArray("at");
            if (at.length != 3) throw new IllegalArgumentException("no place");
            if (!t.contains("begun") || !t.contains("stood")) throw new IllegalArgumentException("no clock");
            final Key key = new Key(ResourceLocation.parse(t.getString("service")),
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dimension"))), new BlockPos(at[0], at[1], at[2]));
            final Hold h = new Hold(key, Math.max(0, t.getInt("margin")), t.hasUUID("player") ? Optional.of(t.getUUID("player")) : Optional.empty(),
                    t.getBoolean("held") ? HoldState.HELD : HoldState.FROZEN, t.getLong("since"), t.getLong("begun"));
            h.stood = t.getLong("stood");
            if (t.contains("stopped")) h.stopped = t.getLong("stopped");
            return h;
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

    /** Asks for a hold or confirms one, then settles the line. The caller has the answer, so its service is not told of this one. */
    Hold request(final Key key, final int margin, final Optional<UUID> player, final Caps caps, final long now) {
        final Hold h = line.computeIfAbsent(key, k -> new Hold(k, margin, player, HoldState.FROZEN, now, now));
        h.margin = margin;
        h.player = player;
        h.confirmed = true;
        settle(caps, now);
        h.told = h.state;
        return h;
    }

    /** Takes a hold out of the line; the caller settles it afterwards. */
    @Nullable
    Hold remove(final Key key) {
        return line.remove(key);
    }

    /**
     * Gives room to the first in line, as far as the caps go: a hold is held unless its player or the server already has
     * as many held ones before it. One that waits takes no room, so those behind it may still have some.
     */
    void settle(final Caps caps, final long now) {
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
            }
        }
    }

    /** The holds in another state than their service knows of, in line order: one that changed and changed back is not among them. */
    List<Hold> untold() {
        final List<Hold> out = new ArrayList<>();
        for (final Hold h : line.values()) if (h.told != h.state) out.add(h);
        return out;
    }

    /**
     * Lets every place's clock run or stand still from now on, by whether its dimension is there and whether the game ticks
     * its chunk: a held one runs wherever it is, a frozen one while it is ticked. Whether any changed.
     */
    boolean clocks(final Predicate<Key> there, final Predicate<Key> ticked, final long now) {
        boolean any = false;
        for (final Hold h : line.values()) any |= h.run(there.test(h.key) && (h.state == HoldState.HELD || ticked.test(h.key)), now);
        return any;
    }
}
