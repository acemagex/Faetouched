package dev.acemagex.knack.run;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.knack.api.KnackRuns;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * The value of {@code knack:state} (a Heddle {@code PlayerData}, format 1, kept on death): per knack, its cooldown's
 * end on the player's clock, its small data, and a fall in its margin ({@code held}). Saved inside Heddle's envelope as
 * {@code {knacks: {"<id>": {cooldown_until?, data?, held?: {data, until}}}}}; an entry with none of the three is
 * dropped. Immutable; every change makes a new value. Pure, so the margin's rules are tested without a game
 * (api-sketch-0.1.md, section 3.4).
 */
public record KnackState(Map<ResourceLocation, Entry> knacks) {

    public static final KnackState EMPTY = new KnackState(Map.of());

    /** A fall in its margin: the server reads {@code data} until the clock reaches {@code until}. */
    public record Held(CompoundTag data, long until) {
        public Held {
            data = data.copy();
        }

        /** A copy: the stored tag is never handed out. */
        @Override
        public CompoundTag data() {
            return data.copy();
        }

        public static final Codec<Held> CODEC = RecordCodecBuilder.create(i -> i.group(
                CompoundTag.CODEC.fieldOf("data").forGetter(Held::data),
                Codec.LONG.fieldOf("until").forGetter(Held::until)).apply(i, Held::new));
    }

    /** One knack's state. */
    public record Entry(long cooldownUntil, CompoundTag data, Optional<Held> held) {
        public static final Entry EMPTY = new Entry(0, new CompoundTag(), Optional.empty());

        public Entry {
            data = data.copy();
        }

        /** A copy: the stored tag (and the shared empty entry's) is never handed out. */
        @Override
        public CompoundTag data() {
            return data.copy();
        }

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("cooldown_until", 0L).forGetter(Entry::cooldownUntil),
                CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(Entry::data),
                Held.CODEC.optionalFieldOf("held").forGetter(Entry::held)).apply(i, Entry::new));

        /** Holds none of the three, so it is dropped. */
        public boolean empty() {
            return cooldownUntil == 0 && data.isEmpty() && held.isEmpty();
        }

        /** The data the server reads at this clock time: the held value during a fall's margin. */
        public CompoundTag serverData(final long clock) {
            return held.filter(h -> clock < h.until()).map(Held::data).orElse(data).copy();
        }
    }

    public KnackState {
        final Map<ResourceLocation, Entry> m = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Entry> e : knacks.entrySet()) if (!e.getValue().empty()) m.put(e.getKey(), e.getValue());
        knacks = Collections.unmodifiableMap(m);
    }

    /** The saved form inside Heddle's envelope (Heddle adds the format). */
    public static final Codec<KnackState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Entry.CODEC).optionalFieldOf("knacks", Map.of()).forGetter(KnackState::knacks))
            .apply(i, KnackState::new));

    public Entry entry(final ResourceLocation knack) {
        return knacks.getOrDefault(knack, Entry.EMPTY);
    }

    private KnackState with(final ResourceLocation knack, final Entry entry) {
        final Map<ResourceLocation, Entry> m = new TreeMap<>(knacks);
        m.put(knack, entry);
        return new KnackState(m);
    }

    public KnackState withCooldown(final ResourceLocation knack, final long until) {
        final Entry e = entry(knack);
        return with(knack, new Entry(Math.max(0, until), e.data(), e.held()));
    }

    /** A rise: both sides take the new value at once, and any open margin ends. */
    public KnackState rise(final ResourceLocation knack, final long clock, final UnaryOperator<CompoundTag> change) {
        final Entry e = entry(knack);
        final CompoundTag next = change.apply(e.serverData(clock));
        return with(knack, new Entry(e.cooldownUntil(), next == null ? new CompoundTag() : next, Optional.empty()));
    }

    /**
     * A fall the server decides: the client's value changes at once, while the server keeps reading the value before it
     * until {@code clock + MARGIN_TICKS}. A fall inside an open margin replaces the client's value and keeps the held
     * value and its end: the margin counts from the first fall.
     */
    public KnackState fall(final ResourceLocation knack, final long clock, final UnaryOperator<CompoundTag> change) {
        final Entry e = entry(knack);
        final boolean open = e.held().filter(h -> clock < h.until()).isPresent();
        final CompoundTag next = change.apply(e.data().copy());
        final CompoundTag value = next == null ? new CompoundTag() : next;
        // outside an open margin, a fall that changes nothing changes nothing: no margin is opened, nothing is sent, so a
        // real fall soon after gets its whole margin (a behaviour may call fallData with a no-op, as a step cap does)
        if (!open && value.equals(e.data())) return this;
        final Held held = open ? e.held().get() : new Held(e.data(), clock + KnackRuns.MARGIN_TICKS);
        return with(knack, new Entry(e.cooldownUntil(), value, Optional.of(held)));
    }

    /** Every knack's data cleared at once, cooldowns kept (death, leaving survival). */
    public KnackState clearData() {
        final Map<ResourceLocation, Entry> m = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, Entry> e : knacks.entrySet()) m.put(e.getKey(), new Entry(e.getValue().cooldownUntil(), new CompoundTag(), Optional.empty()));
        return new KnackState(m);
    }

    /** Every knack's data cleared as a fall (a reload: the client falls first), cooldowns kept. */
    public KnackState fallAll(final long clock) {
        KnackState s = this;
        for (final ResourceLocation k : knacks.keySet()) {
            if (!entry(k).data().isEmpty()) s = s.fall(k, clock, t -> new CompoundTag());
        }
        return s;
    }

    /** Whether any knack holds data (for the once-a-second check outside survival). */
    public boolean holdsData() {
        for (final Entry e : knacks.values()) if (!e.data().isEmpty() || e.held().isPresent()) return true;
        return false;
    }
}
