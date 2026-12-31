package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Mind;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;

/**
 * What is saved with a creature, {@code instinct:mind}: its mind ({@link Mind.Saved}), where it was first put down, what
 * commands told it, and who called it. While it lives in a level its {@link Life} hangs here too, and is asked when the
 * creature is saved.
 */
public final class Kept {
    @Nullable Mind.Saved mind;
    @Nullable Vec3 home;
    /** The world it was in: a place in another is none here. */
    @Nullable String world;
    /** The heights of the bare land about its home, for one with an area ({@link dev.acemagex.instinct.way.Surface}). */
    int @Nullable [] land;
    /** Where it last stood well ({@link Stands}), for one that comes back fresh or has an area. */
    @Nullable Vec3 stood;
    /** The guardian that it is, by the name of its record: whatever carries that name and was not put there by the record is a copy ({@link Keeper#copy}). */
    @Nullable UUID guardian;
    /** It was read from the disk and has not been put back yet. */
    boolean loaded;
    /** Something carried it, a jar say, and let it out again in this world: it joined with a mind, and not from the disk. Not saved. */
    boolean carried;
    /** It is whole again and in a wall, until its home can be looked at. */
    boolean waits;
    final Set<String> told = new LinkedHashSet<>();
    @Nullable UUID caller;
    /** Who called it in, for one that came by a `summon`; and for how many ticks it stays once neither of them hunts anybody. */
    @Nullable UUID summoner;
    int stays;
    /** Blocks from every player at which it is gone then, and ticks after which it is gone wherever it is. */
    double beyond;
    int most;
    /** Whether that is over and it runs off, and for how many ticks it has. Not saved: it does not come back with its land. */
    boolean leaves;
    int ran;
    /** It came up out of the ground as it left the level or lost its files, and is still in it. */
    @Nullable Rising rising;
    /** Where it was to stand, for one that was saved in the ground. */
    @Nullable Vec3 rises;
    @Nullable Life life;

    /** Memory of nobody has no value to write: its name stands in this list. */
    private static final String NOBODY = "nobody";

    static final IAttachmentSerializer<CompoundTag, Kept> SERIALIZER = new IAttachmentSerializer<>() {
        @Override
        public Kept read(final IAttachmentHolder holder, final CompoundTag tag, final HolderLookup.Provider provider) {
            return Kept.read(tag);
        }

        @Override
        public CompoundTag write(final Kept kept, final HolderLookup.Provider provider) {
            return kept.write();
        }
    };

    public static AttachmentType<Kept> type() {
        return AttachmentType.builder(() -> new Kept()).serialize(SERIALIZER).build();
    }

    /** Puts one that was left in the ground on it, or it would smother there or fall out of the world. */
    void up(final Mob mob) {
        if (rising != null) rising.out();
        else if (rises != null) mob.setPos(rises);
        rising = null;
        rises = null;
    }

    CompoundTag write() {
        final CompoundTag out = new CompoundTag();
        final Mind.Saved m = life != null ? life.save() : mind;
        if (m != null) out.put("mind", write(m));
        if (home != null) out.put("home", place(home));
        if (stood != null) out.put("stood", place(stood));
        if (guardian != null) out.putUUID("guardian", guardian); // its land is in its record alone
        else if (land != null) out.putIntArray("land", land.clone());
        final Rising up = life != null ? life.rising : rising;
        if (up != null || rises != null) out.put("rises", place(up != null ? up.where() : rises));
        if (world != null) out.putString("world", world);
        if (!told.isEmpty()) out.put("told", texts(told));
        if (caller != null) out.putUUID("caller", caller);
        if (summoner != null) {
            out.putUUID("summoner", summoner);
            out.putInt("stays", stays);
            out.putDouble("beyond", beyond);
            out.putInt("most", most);
        }
        return out;
    }

    static Kept read(final CompoundTag tag) {
        final Kept k = new Kept();
        if (tag.contains("mind", Tag.TAG_COMPOUND)) k.mind = readMind(tag.getCompound("mind"));
        k.home = place(tag.getList("home", Tag.TAG_DOUBLE));
        k.stood = place(tag.getList("stood", Tag.TAG_DOUBLE));
        if (tag.contains("land", Tag.TAG_INT_ARRAY)) k.land = tag.getIntArray("land").clone();
        if (tag.hasUUID("guardian")) k.guardian = tag.getUUID("guardian");
        k.rises = place(tag.getList("rises", Tag.TAG_DOUBLE));
        if (tag.contains("world", Tag.TAG_STRING)) k.world = tag.getString("world");
        k.loaded = true;
        for (final Tag t : tag.getList("told", Tag.TAG_STRING)) k.told.add(t.getAsString());
        if (tag.hasUUID("caller")) k.caller = tag.getUUID("caller");
        if (tag.hasUUID("summoner")) k.summoner = tag.getUUID("summoner");
        k.stays = tag.getInt("stays");
        k.beyond = tag.getDouble("beyond");
        k.most = tag.getInt("most");
        return k;
    }

    private static ListTag place(final Vec3 at) {
        final ListTag out = new ListTag();
        for (final double d : new double[] {at.x, at.y, at.z}) out.add(DoubleTag.valueOf(d));
        return out;
    }

    @Nullable
    private static Vec3 place(final ListTag at) {
        return at.size() == 3 ? new Vec3(at.getDouble(0), at.getDouble(1), at.getDouble(2)) : null;
    }

    private static ListTag texts(final Iterable<String> of) {
        final ListTag out = new ListTag();
        for (final String s : of) out.add(StringTag.valueOf(s));
        return out;
    }

    private static CompoundTag write(final Mind.Saved m) {
        final CompoundTag out = new CompoundTag();
        if (m.at() != null) out.putString("at", m.at());
        out.putLong("seed", m.seed());
        out.putInt("draws", m.draws());
        final CompoundTag memory = new CompoundTag();
        final Set<String> nobody = new LinkedHashSet<>();
        m.memory().forEach((k, v) -> {
            if (v instanceof Number n) memory.putDouble(k, n.doubleValue());
            else if (v instanceof Boolean b) memory.putBoolean(k, b);
            else if (v instanceof String s) memory.putString(k, s);
            else nobody.add(k);
        });
        if (!memory.isEmpty()) out.put("memory", memory);
        if (!nobody.isEmpty()) out.put(NOBODY, texts(nobody));
        if (!m.rests().isEmpty()) out.put("rests", ticks(m.rests()));
        if (!m.left().isEmpty()) out.put("left", ticks(m.left()));
        return out;
    }

    private static CompoundTag ticks(final Map<String, Integer> of) {
        final CompoundTag out = new CompoundTag();
        of.forEach(out::putInt);
        return out;
    }

    private static Mind.Saved readMind(final CompoundTag tag) {
        final Map<String, Object> memory = new LinkedHashMap<>();
        final CompoundTag m = tag.getCompound("memory");
        for (final String k : m.getAllKeys()) {
            final Tag t = m.get(k);
            if (t instanceof ByteTag b) memory.put(k, b.getAsByte() != 0);
            else if (t instanceof NumericTag n) memory.put(k, n.getAsDouble());
            else if (t instanceof StringTag s) memory.put(k, s.getAsString());
        }
        for (final Tag t : tag.getList(NOBODY, Tag.TAG_STRING)) memory.put(t.getAsString(), null);
        return new Mind.Saved(tag.contains("at", Tag.TAG_STRING) ? tag.getString("at") : null, memory, readTicks(tag.getCompound("rests")), readTicks(tag.getCompound("left")), tag.getLong("seed"), tag.getInt("draws"));
    }

    private static Map<String, Integer> readTicks(final CompoundTag tag) {
        final Map<String, Integer> out = new LinkedHashMap<>();
        for (final String k : tag.getAllKeys()) out.put(k, tag.getInt(k));
        return out;
    }
}
