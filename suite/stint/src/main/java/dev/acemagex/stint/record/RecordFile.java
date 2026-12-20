package dev.acemagex.stint.record;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * The record file: Stint's one saved file for the world ({@code data/stint_records.dat} in the overworld's storage,
 * the author's call A7: "Let's do the saved file per world."), with its indexes kept in memory (member to record, chunk
 * to records, entity to record). Server thread only.
 *
 * <p>A record whose stored form cannot be read is kept as it was in the file and skipped, never dropped; a record that
 * cannot be written keeps its last good stored form. A step's own state is kept raw ({@code Rec.Step.data}, rewritten
 * on every change of the state) and read by the engine only when the step is next used, so a state of a newer format
 * than its step type reads fails that step's call (logged, the record unchanged), not the file. A file of a newer format than this version knows is not read at all, and Stint refuses to
 * write over it (the world runs with no records, and says so in the log): a world opened with an older Stint never
 * destroys a newer file.
 */
public final class RecordFile extends SavedData {

    public static final String NAME = "stint_records";
    private static final Logger LOG = LogUtils.getLogger();

    private final Map<String, Rec> records = new LinkedHashMap<>();
    private final List<CompoundTag> unreadable = new ArrayList<>();
    /** Each record's last stored form that was written (or read): written again if the record cannot be written now. */
    private final Map<String, CompoundTag> lastSaved = new HashMap<>();
    /** What each record was indexed under, so it is removed exactly, whatever the record holds now. */
    private final Map<String, Indexed> indexed = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<Long, String>> members = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<Long, Set<String>>> chunks = new HashMap<>();
    private final Map<UUID, String> entities = new HashMap<>();
    /** Set when the file on disk is of a newer format: never written over. */
    private boolean frozen;

    public RecordFile() {
    }

    public static SavedData.Factory<RecordFile> factory() {
        return new SavedData.Factory<>(RecordFile::new, RecordFile::load, null);
    }

    // ---- reading and writing --------------------------------------------------------------------------------------

    public static RecordFile load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final RecordFile f = new RecordFile();
        final int format = tag.getInt("format");
        if (format > Rec.FORMAT) {
            LOG.error("Stint: the record file is format {}, newer than this version reads ({}): it was written by a newer Stint. No records are read, and the file is not written over.",
                    format, Rec.FORMAT);
            f.frozen = true;
            return f;
        }
        final RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (final Tag e : tag.getList("targets", Tag.TAG_COMPOUND)) {
            try {
                final Rec r = Rec.load((CompoundTag) e, ops);
                f.put(r);
                f.lastSaved.put(r.identity().asKey(), ((CompoundTag) e).copy());
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a record could not be read ({}): kept in the file as it is, and skipped", ex.getMessage());
                f.unreadable.add(((CompoundTag) e).copy());
            }
        }
        LOG.info("Stint: {} record(s) read{}", f.records.size(), f.unreadable.isEmpty() ? "" : ", " + f.unreadable.size() + " kept unread");
        return f;
    }

    /** 0.9.0: run before the records are written, so live sessions' states in memory go into them; null between servers. */
    private Runnable beforeSave;

    public void beforeSave(final Runnable what) {
        this.beforeSave = what;
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        if (frozen) throw new IllegalStateException("Stint: the record file on disk is of a newer format and is not written over");
        if (beforeSave != null) beforeSave.run();
        final RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.putInt("format", Rec.FORMAT);
        final ListTag list = new ListTag();
        for (final Rec r : records.values()) {
            final String key = r.identity().asKey();
            try {
                final CompoundTag saved = r.save(ops);
                lastSaved.put(key, saved.copy());
                list.add(saved);
            } catch (final RuntimeException ex) {
                final CompoundTag last = lastSaved.get(key);
                LOG.error("Stint: the record {} could not be written ({}); {}", key, ex.toString(),
                        last != null ? "its last good form is written instead" : "it has no earlier form and is left out of this save");
                if (last != null) list.add(last.copy());
            }
        }
        unreadable.forEach(u -> list.add(u.copy()));
        tag.put("targets", list);
        return tag;
    }

    @Override
    public void setDirty() {
        if (!frozen) super.setDirty();
    }

    @Override
    public void setDirty(final boolean dirty) {
        super.setDirty(dirty && !frozen);
    }

    public boolean frozen() {
        return frozen;
    }

    // ---- records and indexes --------------------------------------------------------------------------------------

    public Collection<Rec> all() {
        return Collections.unmodifiableCollection(records.values());
    }

    public int size() {
        return records.size();
    }

    public Optional<Rec> get(final TargetIdentity identity) {
        return Optional.ofNullable(records.get(identity.asKey()));
    }

    /** Adds or replaces a record (by identity) and indexes it. */
    public void put(final Rec r) {
        final String key = r.identity().asKey();
        unindex(key);
        records.put(key, r);
        index(r);
        setDirty();
    }

    public void remove(final Rec r) {
        final String key = r.identity().asKey();
        if (records.remove(key) != null) {
            unindex(key);
            lastSaved.remove(key);
            setDirty();
        }
    }

    /** Called after a record's target changed in place (members): re-indexes it. */
    public void reindex(final Rec r) {
        unindex(r.identity().asKey());
        index(r);
        setDirty();
    }

    /** The record a blob's member belongs to, or the zone whose box holds the position. */
    public Optional<Rec> at(final ResourceKey<Level> dimension, final BlockPos pos) {
        final String key = members.getOrDefault(dimension, Map.of()).get(pos.asLong());
        if (key != null) return Optional.ofNullable(records.get(key));
        for (final String k : chunks.getOrDefault(dimension, Map.of()).getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            final Rec r = records.get(k);
            if (r != null && r.identity().id() instanceof TargetId.Zone z && inside(z, pos)) return Optional.of(r);
        }
        return Optional.empty();
    }

    public Optional<Rec> of(final UUID entity) {
        final String key = entities.get(entity);
        return key == null ? Optional.empty() : Optional.ofNullable(records.get(key));
    }

    /** Every block or zone record indexed in a chunk (entity records are found by their entity). */
    public List<Rec> inChunk(final ResourceKey<Level> dimension, final ChunkPos chunk) {
        final List<Rec> out = new ArrayList<>();
        for (final String k : chunks.getOrDefault(dimension, Map.of()).getOrDefault(chunk.toLong(), Set.of())) {
            final Rec r = records.get(k);
            if (r != null) out.add(r);
        }
        return out;
    }

    /** The chunks a block or zone record touches. */
    public static Set<ChunkPos> chunksOf(final Rec r) {
        final Set<ChunkPos> out = new HashSet<>();
        switch (r.identity().id()) {
            case TargetId.AtBlock b -> {
                out.add(new ChunkPos(b.pos()));
                for (final BlockPos m : r.target.members()) out.add(new ChunkPos(m));
            }
            case TargetId.Zone z -> {
                final int x0 = z.corner().getX() >> 4;
                final int z0 = z.corner().getZ() >> 4;
                final int x1 = (z.corner().getX() + z.size().getX() - 1) >> 4;
                final int z1 = (z.corner().getZ() + z.size().getZ() - 1) >> 4;
                for (int x = x0; x <= x1; x++) for (int c = z0; c <= z1; c++) out.add(new ChunkPos(x, c));
            }
            case TargetId.OfEntity e -> { }
        }
        return out;
    }

    private record Indexed(ResourceKey<Level> dim, List<Long> members, List<Long> chunks, UUID entity) { }

    private void index(final Rec r) {
        final String key = r.identity().asKey();
        if (r.identity().id() instanceof TargetId.OfEntity e) {
            entities.put(e.uuid(), key);
            indexed.put(key, new Indexed(null, List.of(), List.of(), e.uuid()));
            return;
        }
        final ResourceKey<Level> dim = r.identity().dimension().orElseThrow();
        final List<Long> ms = new ArrayList<>();
        if (r.identity().id() instanceof TargetId.AtBlock) {
            final Map<Long, String> m = members.computeIfAbsent(dim, d -> new HashMap<>());
            // 0.7.0: a carved-away identity block is no member (the guard, touches and at() never find it); 0.11.0: nor is one
            // a finish has taken
            for (final BlockPos p : r.liveMembers()) {
                m.put(p.asLong(), key);
                ms.add(p.asLong());
            }
        }
        final List<Long> cs = new ArrayList<>();
        final Map<Long, Set<String>> c = chunks.computeIfAbsent(dim, d -> new HashMap<>());
        for (final ChunkPos cp : chunksOf(r)) {
            c.computeIfAbsent(cp.toLong(), x -> new HashSet<>()).add(key);
            cs.add(cp.toLong());
        }
        indexed.put(key, new Indexed(dim, ms, cs, null));
    }

    private void unindex(final String key) {
        final Indexed was = indexed.remove(key);
        if (was == null) return;
        if (was.entity() != null) {
            entities.remove(was.entity(), key);
            return;
        }
        final Map<Long, String> m = members.get(was.dim());
        if (m != null) for (final long p : was.members()) m.remove(p, key);
        final Map<Long, Set<String>> c = chunks.get(was.dim());
        if (c != null) {
            for (final long cp : was.chunks()) {
                final Set<String> s = c.get(cp);
                if (s != null) {
                    s.remove(key);
                    if (s.isEmpty()) c.remove(cp);
                }
            }
        }
    }

    private static boolean inside(final TargetId.Zone z, final BlockPos p) {
        return p.getX() >= z.corner().getX() && p.getX() < z.corner().getX() + z.size().getX()
                && p.getY() >= z.corner().getY() && p.getY() < z.corner().getY() + z.size().getY()
                && p.getZ() >= z.corner().getZ() && p.getZ() < z.corner().getZ() + z.size().getZ();
    }
}
