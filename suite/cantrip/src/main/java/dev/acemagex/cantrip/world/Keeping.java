package dev.acemagex.cantrip.world;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.cantrip.engine.CastRecord;
import dev.acemagex.cantrip.engine.Kept;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * {@code cantrip:statuses}, what a creature keeps of a battle [contract 4], by one rule: it writes the state it holds, if it
 * holds one, and else what its level's battle says now. It holds one from the moment its creature leaves a level until a
 * battle has taken it up, because the game stops tracking a creature before it saves it, saves it once more after its level
 * has closed, and may bring it back without a word.
 */
public final class Keeping {

    private static final Logger LOG = LogUtils.getLogger();
    static final int FORMAT = 1;

    /** A level's battle, as far as one creature goes. */
    interface Holder {
        Optional<Kept> keep();

        void gone();
    }

    /** Where it asks: its creature's level's battle, whichever that is now. */
    private final Holder battle;
    private @Nullable Kept held;
    private boolean joined;
    /** What its resistance displays last showed, where that was not 0. */
    private Map<ResourceLocation, Integer> shown = Map.of();
    /** What a later Cantrip wrote: kept as it is, and never taken up. */
    private @Nullable Tag newer;

    Keeping(final Holder battle) {
        this.battle = battle;
    }

    /** A creature's, asking the battle of the level it is in. */
    public static Keeping of(final IAttachmentHolder creature) {
        return new Keeping(Worlds.holder(creature));
    }

    /** Whether a state waits here for a battle. */
    boolean holds() {
        return held != null;
    }

    /** Its creature leaves the level: the state moves from the battle to here. One still waiting here stands, since a battle
     *  that never took it up has nothing of it. */
    void leave() {
        if (held == null) held = battle.keep().orElse(null);
        battle.gone();
    }

    /** The state, for a battle that takes it up now. */
    Optional<Kept> take() {
        final Optional<Kept> k = Optional.ofNullable(held);
        held = null;
        return k;
    }

    /** Whether it has had the statuses its Types and its Species start it with. */
    boolean joined() {
        return joined;
    }

    void markJoined() {
        joined = true;
    }

    Map<ResourceLocation, Integer> shown() {
        return shown;
    }

    void shows(final Map<ResourceLocation, Integer> now) {
        shown = Map.copyOf(now);
    }

    /** What to save now; null for nothing. */
    @Nullable Tag write() {
        if (newer != null) return newer.copy();
        final Optional<Kept> k = held != null ? Optional.of(held) : battle.keep();
        if (k.isEmpty() && !joined && shown.isEmpty()) return null;
        final CompoundTag out = k.map(x -> (CompoundTag) KEPT.encodeStart(NbtOps.INSTANCE, x).getOrThrow()).orElseGet(CompoundTag::new);
        out.putInt("format", FORMAT);
        if (joined) out.putBoolean("joined", true);
        if (!shown.isEmpty()) out.put("shown", SHOWN.encodeStart(NbtOps.INSTANCE, shown).getOrThrow());
        return out;
    }

    static Keeping read(final Holder battle, final Tag tag) {
        final Keeping k = new Keeping(battle);
        if (!(tag instanceof CompoundTag c)) return k;
        if (c.getInt("format") > FORMAT) {
            k.newer = c.copy();
            return k;
        }
        k.joined = c.getBoolean("joined");
        if (c.contains("shown")) k.shown = SHOWN.parse(NbtOps.INSTANCE, c.get("shown")).resultOrPartial(why -> LOG.warn("Cantrip: what a creature's resistances last showed was not all read: {}", why)).orElse(Map.of());
        if (!c.contains("statuses") && !c.contains("wards") && !c.contains("break")) return k;
        k.held = kept(c).orElse(null);
        return k;
    }

    /** The state in a save, as much of it as can be read. */
    public static Optional<Kept> kept(final CompoundTag saved) {
        return KEPT.parse(NbtOps.INSTANCE, saved).resultOrPartial(why -> LOG.warn("Cantrip: a creature's statuses were not all read: {}", why))
                .filter(k -> !k.statuses().isEmpty() || k.wards() > 0 || k.meter().isPresent());
    }

    // ---- the forms ----------------------------------------------------------------------------------------------------------

    private static final Codec<Map<ResourceLocation, Integer>> SHOWN = Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT);
    private static final Codec<Set<ResourceLocation>> IDS = ResourceLocation.CODEC.listOf().xmap(Set::copyOf, s -> s.stream().sorted().toList());
    private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, s -> s.stream().sorted().toList());
    private static final int PERIODIC = 1;
    private static final int REACTIVE = 2;
    private static final int MINION = 4;
    private static final int FROM_BREAK = 8;

    private static int flags(final CastRecord r) {
        return (r.periodic() ? PERIODIC : 0) | (r.reactive() ? REACTIVE : 0) | (r.minion() ? MINION : 0) | (r.fromBreak() ? FROM_BREAK : 0);
    }

    private static CastRecord.Marks marks(final int flags, final Set<String> sources) {
        return new CastRecord.Marks((flags & PERIODIC) != 0, (flags & REACTIVE) != 0, (flags & MINION) != 0, (flags & FROM_BREAK) != 0, sources);
    }

    /** A record without its own ID, which means nothing elsewhere; its chain's is written so that stacks of one chain are seen
     *  to share it. */
    private static final Codec<CastRecord> RECORD = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("by").forGetter(CastRecord::caster),
            Codec.LONG.optionalFieldOf("chain", 0L).forGetter(CastRecord::rootId),
            Codec.INT.optionalFieldOf("depth", 0).forGetter(CastRecord::depth),
            Codec.BOOL.optionalFieldOf("paid", false).forGetter(CastRecord::paid),
            Codec.INT.optionalFieldOf("marks", 0).forGetter(Keeping::flags),
            NAMES.optionalFieldOf("sources", Set.of()).forGetter(r -> r.marks().sources()),
            ResourceLocation.CODEC.optionalFieldOf("spell").forGetter(CastRecord::spell),
            IDS.optionalFieldOf("tags", Set.of()).forGetter(CastRecord::tags),
            IDS.optionalFieldOf("stats", Set.of()).forGetter(r -> r.about().stats()),
            Codec.INT.optionalFieldOf("face", -1).forGetter(CastRecord::slot)).apply(i,
                    (by, chain, depth, paid, marks, sources, spell, tags, stats, face) ->
                            new CastRecord(chain, chain, depth, paid, marks(marks, sources), by, new CastRecord.About(spell, tags, stats), face)));

    private static final Codec<Kept.Stack> STACK = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("left").forGetter(s -> s.left().isPresent() ? Optional.of(s.left().getAsInt()) : Optional.empty()),
            Codec.INT.optionalFieldOf("age", 0).forGetter(Kept.Stack::age),
            RECORD.fieldOf("record").forGetter(Kept.Stack::record)).apply(i,
                    (left, age, record) -> new Kept.Stack(left.map(OptionalInt::of).orElse(OptionalInt.empty()), age, record)));

    private static final Codec<Kept.Status> STATUS = RecordCodecBuilder.create(i -> i.group(
            STACK.listOf().fieldOf("stacks").forGetter(Kept.Status::stacks),
            Codec.INT.optionalFieldOf("next_pulse", -1).forGetter(Kept.Status::nextPulse)).apply(i, Kept.Status::new));

    private static final Codec<Kept.Meter> METER = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("fill", 0).forGetter(Kept.Meter::fill),
            Codec.INT.optionalFieldOf("step", 0).forGetter(Kept.Meter::step),
            Codec.INT.optionalFieldOf("idle", 0).forGetter(Kept.Meter::idle),
            Codec.INT.optionalFieldOf("broken", 0).forGetter(Kept.Meter::broken),
            Codec.INT.optionalFieldOf("pause", 0).forGetter(Kept.Meter::pause),
            Codec.INT.optionalFieldOf("lockout", 0).forGetter(Kept.Meter::lockout),
            UUIDUtil.CODEC.listOf().xmap(Set::copyOf, List::copyOf).optionalFieldOf("fired", Set.of()).forGetter(Kept.Meter::fired)).apply(i, Kept.Meter::new));

    static final Codec<Kept> KEPT = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, STATUS).optionalFieldOf("statuses", Map.of()).forGetter(Kept::statuses),
            Codec.INT.optionalFieldOf("wards", 0).forGetter(Kept::wards),
            METER.optionalFieldOf("break").forGetter(Kept::meter)).apply(i, Kept::new));
}
