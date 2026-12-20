package dev.acemagex.cantrip.staff;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.cantrip.engine.ChargeBook;
import dev.acemagex.cantrip.engine.Loadout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * {@code cantrip:staff}, what a staff is [contract 3.1], format {@value #FORMAT}: replaced whole, never changed in place.
 *
 * @param id          what attunement names; absent until the staff is first attuned
 * @param frame       the stave pattern's frame; like the wood, the enchantment and the glyphs an ID, kept though its file is gone
 * @param faces       always four
 * @param charges     what was spent, and on whose clock its waits run
 * @param rest        fields this version does not know, written back as they were
 * @param newer       the whole of a staff written in a later format: kept as it is, and it does nothing here
 */
public record StaffData(Optional<UUID> id, Optional<ResourceLocation> frame, Optional<ResourceLocation> wood, Optional<ResourceLocation> enchantment,
        List<Face> faces, Charges charges, CompoundTag rest, Optional<CompoundTag> newer) {

    public static final int FORMAT = 1;

    private static final Logger LOG = LogUtils.getLogger();
    /** Said once, whatever number of them there are. */
    private static final AtomicBoolean TOLD = new AtomicBoolean();

    private static final CompoundTag NONE = new CompoundTag();

    public static final StaffData BARE = new StaffData(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of(), Charges.FULL, NONE, Optional.empty());

    public StaffData {
        if (faces.size() > Loadout.FACES) throw new IllegalArgumentException("a staff has " + Loadout.FACES + " faces, not " + faces.size());
        final List<Face> four = new ArrayList<>(faces);
        while (four.size() < Loadout.FACES) four.add(Face.EMPTY);
        faces = List.copyOf(four);
    }

    /** One face: a glyph, a gem, both or neither. */
    public record Face(Optional<ResourceLocation> glyph, GemStack gem, CompoundTag rest) {
        public static final Face EMPTY = new Face(Optional.empty(), GemStack.EMPTY, NONE);

        public Face withGlyph(final Optional<ResourceLocation> next) {
            return new Face(next, gem, rest);
        }

        public Face withGem(final GemStack next) {
            return new Face(glyph, next, rest);
        }

        static final Codec<Face> CODEC = new KeepUnknown<Face>(RecordCodecBuilder.mapCodec(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("glyph").forGetter(Face::glyph),
                GemStack.CODEC.optionalFieldOf("gem", GemStack.EMPTY).forGetter(Face::gem)).apply(i, (glyph, gem) -> new Face(glyph, gem, NONE))),
                Face::rest, (f, rest) -> new Face(f.glyph(), f.gem(), rest)).codec();
    }

    /**
     * The staff's charges: by spell, not by gem, so a gem taken out leaves its spell's debt behind [contract 2.7].
     *
     * @param bearer whose clock the waits are written on; absent until someone has borne it
     * @param clock  that clock when this was written, which another bearer needs to take the waits over
     * @param rests  each spell's fields this version does not know
     * @param rest   and those beside the spells
     */
    public record Charges(Map<ResourceLocation, ChargeBook.SpellState> spells, Optional<UUID> bearer, long clock, Map<ResourceLocation, CompoundTag> rests, CompoundTag rest) {
        public static final Charges FULL = new Charges(Map.of(), Optional.empty(), 0);

        public Charges {
            spells = Collections.unmodifiableMap(new TreeMap<>(spells));
            rests = Map.copyOf(rests);
        }

        public Charges(final Map<ResourceLocation, ChargeBook.SpellState> spells, final Optional<UUID> bearer, final long clock) {
            this(spells, bearer, clock, Map.of(), NONE);
        }

        /** Other charges on the same staff: what this version does not know of it stays. */
        public Charges next(final Map<ResourceLocation, ChargeBook.SpellState> now, final UUID by, final long at) {
            return new Charges(now, Optional.of(by), at, rests, rest);
        }

        /** One spell's, with what is not known of it. */
        private record Entry(ChargeBook.SpellState state, CompoundTag rest) {
            static final Codec<Entry> CODEC = new KeepUnknown<Entry>(RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("spent", 0).forGetter(e -> e.state().spent()),
                    Codec.LONG.optionalFieldOf("next", -1L).forGetter(e -> e.state().nextRecharge()),
                    Codec.LONG.optionalFieldOf("ready", 0L).forGetter(e -> e.state().readyAt())).apply(i,
                            (spent, next, ready) -> new Entry(new ChargeBook.SpellState(spent, next, ready), NONE))), Entry::rest, (e, rest) -> new Entry(e.state(), rest)).codec();
        }

        private Map<ResourceLocation, Entry> entries() {
            final Map<ResourceLocation, Entry> out = new TreeMap<>();
            spells.forEach((id, s) -> out.put(id, new Entry(s, rests.getOrDefault(id, NONE))));
            return out;
        }

        private static Charges of(final Map<ResourceLocation, Entry> entries, final Optional<UUID> bearer, final long clock) {
            final Map<ResourceLocation, ChargeBook.SpellState> spells = new TreeMap<>();
            final Map<ResourceLocation, CompoundTag> rests = new TreeMap<>();
            entries.forEach((id, e) -> {
                spells.put(id, e.state());
                if (!e.rest().isEmpty()) rests.put(id, e.rest());
            });
            return new Charges(spells, bearer, clock, rests, NONE);
        }

        static final Codec<Charges> CODEC = new KeepUnknown<Charges>(RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.unboundedMap(ResourceLocation.CODEC, Entry.CODEC).optionalFieldOf("spells", Map.of()).forGetter(Charges::entries),
                UUIDUtil.CODEC.optionalFieldOf("bearer").forGetter(Charges::bearer),
                Codec.LONG.optionalFieldOf("clock", 0L).forGetter(Charges::clock)).apply(i, Charges::of)),
                Charges::rest, (c, rest) -> new Charges(c.spells(), c.bearer(), c.clock(), c.rests(), rest)).codec();
    }

    public StaffData withId(final UUID next) {
        return new StaffData(Optional.of(next), frame, wood, enchantment, faces, charges, rest, newer);
    }

    public StaffData withFrame(final Optional<ResourceLocation> next) {
        return new StaffData(id, next, wood, enchantment, faces, charges, rest, newer);
    }

    public StaffData withWood(final Optional<ResourceLocation> next) {
        return new StaffData(id, frame, next, enchantment, faces, charges, rest, newer);
    }

    public StaffData withEnchantment(final Optional<ResourceLocation> next) {
        return new StaffData(id, frame, wood, next, faces, charges, rest, newer);
    }

    public StaffData withFace(final int slot, final Face next) {
        final List<Face> all = new ArrayList<>(faces);
        all.set(slot, next);
        return new StaffData(id, frame, wood, enchantment, all, charges, rest, newer);
    }

    public StaffData withCharges(final Charges next) {
        return new StaffData(id, frame, wood, enchantment, faces, next, rest, newer);
    }

    /** Whether this version can act on it. */
    public boolean readable() {
        return newer.isEmpty();
    }

    /** The same staff but for its charges: what a loadout is made from. */
    public boolean sameParts(final StaffData o) {
        return frame.equals(o.frame) && wood.equals(o.wood) && enchantment.equals(o.enchantment) && faces.equals(o.faces) && newer.equals(o.newer);
    }

    private static final Codec<StaffData> KNOWN = new KeepUnknown<StaffData>(RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("format").forGetter(s -> Optional.of(FORMAT)),                // always written; one without it is of the first
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(StaffData::id),
            ResourceLocation.CODEC.optionalFieldOf("frame").forGetter(StaffData::frame),
            ResourceLocation.CODEC.optionalFieldOf("wood").forGetter(StaffData::wood),
            ResourceLocation.CODEC.optionalFieldOf("enchantment").forGetter(StaffData::enchantment),
            Face.CODEC.sizeLimitedListOf(Loadout.FACES).optionalFieldOf("faces", List.of()).forGetter(StaffData::faces),
            Charges.CODEC.optionalFieldOf("charges", Charges.FULL).forGetter(StaffData::charges)).apply(i,
                    (format, id, frame, wood, enchantment, faces, charges) -> new StaffData(id, frame, wood, enchantment, faces, charges, NONE, Optional.empty()))),
            StaffData::rest, (s, rest) -> new StaffData(s.id(), s.frame(), s.wood(), s.enchantment(), s.faces(), s.charges(), rest, Optional.empty())).codec();

    public static final Codec<StaffData> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<StaffData, T>> decode(final DynamicOps<T> ops, final T input) {
            final int format = ops.get(input, "format").flatMap(ops::getNumberValue).result().map(Number::intValue).orElse(1);
            if (format > FORMAT && ops.convertTo(NbtOps.INSTANCE, input) instanceof CompoundTag tag) {
                if (TOLD.compareAndSet(false, true)) LOG.warn("Cantrip: a staff of format {} was written by a later Cantrip (this one reads up to {}): such staves are kept as they are and do nothing", format, FORMAT);
                return DataResult.success(Pair.of(new StaffData(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), List.of(), Charges.FULL, NONE,
                        Optional.of(tag)), input));
            }
            return KNOWN.decode(ops, input);
        }

        @Override
        public <T> DataResult<T> encode(final StaffData staff, final DynamicOps<T> ops, final T prefix) {
            return staff.newer.isPresent() ? DataResult.success(NbtOps.INSTANCE.convertTo(ops, staff.newer.get())) : KNOWN.encode(staff, ops, prefix);
        }
    };

    /** Sent in its saved form, so nothing of it is lost on the way to a client and back (a creative inventory sends stacks back). */
    public static final StreamCodec<RegistryFriendlyByteBuf, StaffData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
