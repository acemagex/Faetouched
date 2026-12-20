package dev.acemagex.knack.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * The value of the component {@code knack:knacks}: which conferred knack sits in which slot, by slot ID. Only conferred
 * knacks are stored (innate and derived ones are picked from the stack each time). Replaced whole; immutable; slots in
 * ID order. Saved as {@code {format: 1, slots: {"<slot id>": {knack: "<id>", fixed: <bool, omitted when false>}}}}. A
 * stack saved by a newer Knack with a newer format fails to load whole (the codec refuses it). Since 0.1.0.
 */
public record KnackSlots(Map<String, Conferred> slots) {

    public static final int FORMAT = 1;
    /** The most slots one stack may hold, saved or sent. */
    public static final int MAX_SLOTS = 64;
    /** A slot ID: 1 to 32 of a-z, 0-9 and _, as a tool type's. */
    public static final java.util.regex.Pattern SLOT_ID = java.util.regex.Pattern.compile("[a-z0-9_]{1,32}");
    public static final KnackSlots EMPTY = new KnackSlots(Map.of());

    /** One stored knack: its ID, and whether {@code knack:swap} leaves it (a fixed knack is removed only with force). */
    public record Conferred(ResourceLocation knack, boolean fixed) {

        public Conferred {
            Objects.requireNonNull(knack, "knack");
        }

        public static final Codec<Conferred> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("knack").forGetter(Conferred::knack),
                Codec.BOOL.optionalFieldOf("fixed", false).forGetter(Conferred::fixed)).apply(i, Conferred::new));

        public static final StreamCodec<ByteBuf, Conferred> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Conferred::knack, ByteBufCodecs.BOOL, Conferred::fixed, Conferred::new);
    }

    /** Throws for a slot ID that is not 1 to 32 of a-z, 0-9 and _, or more than {@link #MAX_SLOTS} slots: no value the
     *  saved or network form refuses can exist, so a stack never saves what it cannot load or send. */
    public KnackSlots {
        if (slots.size() > MAX_SLOTS) throw new IllegalArgumentException("a stack holds at most " + MAX_SLOTS + " slots, not " + slots.size());
        for (final String slot : slots.keySet()) {
            if (slot == null || !SLOT_ID.matcher(slot).matches()) throw new IllegalArgumentException("slot \"" + slot + "\" is not 1 to 32 of a-z, 0-9 and _");
        }
        slots = Collections.unmodifiableMap(new TreeMap<>(slots));
    }

    private static final Codec<Map<String, Conferred>> SLOTS = Codec.unboundedMap(Codec.STRING, Conferred.CODEC);

    /** The saved form, with its format; refuses a newer format, naming it, and an older one that does not exist. */
    public static final Codec<KnackSlots> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
            Codec.INT.fieldOf("format").forGetter(Saved::format),
            SLOTS.optionalFieldOf("slots", Map.of()).forGetter(Saved::slots)).apply(i, Saved::new))
            .flatXmap(KnackSlots::fromSaved, v -> DataResult.success(new Saved(FORMAT, v.slots())));

    /** The network form, versioned by the never-sent {@code knack:format} payload, which NeoForge compares at login. */
    public static final StreamCodec<RegistryFriendlyByteBuf, KnackSlots> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.stringUtf8(32), Conferred.STREAM_CODEC, MAX_SLOTS), v -> new LinkedHashMap<>(v.slots()),
            KnackSlots::new);

    private record Saved(int format, Map<String, Conferred> slots) { }

    private static DataResult<KnackSlots> fromSaved(final Saved s) {
        if (s.format() > FORMAT) return DataResult.error(() -> "knack:knacks format " + s.format() + " is newer than this Knack reads (" + FORMAT + "): it was saved by a newer Knack");
        if (s.format() < 1) return DataResult.error(() -> "knack:knacks format " + s.format() + " does not exist");
        // what the network form cannot send is refused here, or a stack made by a command would disconnect its viewers
        if (s.slots().size() > MAX_SLOTS) return DataResult.error(() -> "knack:knacks holds " + s.slots().size() + " slots, more than " + MAX_SLOTS);
        for (final String slot : s.slots().keySet()) {
            if (!SLOT_ID.matcher(slot).matches()) return DataResult.error(() -> "knack:knacks: slot \"" + slot + "\" is not 1 to 32 of a-z, 0-9 and _");
        }
        return DataResult.success(new KnackSlots(s.slots()));
    }

    public Optional<Conferred> get(final String slot) {
        return Optional.ofNullable(slots.get(slot));
    }

    /** Throws (as the constructor) for a slot ID that is not 1 to 32 of a-z, 0-9 and _, or a 65th slot. */
    public KnackSlots with(final String slot, final Conferred conferred) {
        final Map<String, Conferred> m = new TreeMap<>(slots);
        m.put(Objects.requireNonNull(slot, "slot"), Objects.requireNonNull(conferred, "conferred"));
        return new KnackSlots(m);
    }

    public KnackSlots without(final String slot) {
        if (!slots.containsKey(slot)) return this;
        final Map<String, Conferred> m = new TreeMap<>(slots);
        m.remove(slot);
        return new KnackSlots(m);
    }

    public boolean isEmpty() {
        return slots.isEmpty();
    }
}
