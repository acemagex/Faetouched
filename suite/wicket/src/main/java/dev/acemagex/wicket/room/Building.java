package dev.acemagex.wicket.room;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.flight.Plan;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.slf4j.Logger;

/**
 * The castle as a file: its land as the game saves it, ready-made and ready-lit, and its {@link Plan}. Wicket brings one of its
 * own. One in {@code config/wicket} takes its place, which is how a player or a pack has a castle of their own.
 */
public final class Building {

    /** In the settings of the game, and so among the copies that the castle's server gets. */
    public static final String OWN = "config/wicket/castle.zip";
    public static final String PLAN = "castle.json";

    private static final Logger LOG = LogUtils.getLogger();
    private static final String WICKETS = "/wicket/castle.zip";
    /** What a world keeps in its folder of the land, and nothing else: a file from somewhere else can't put anything elsewhere. */
    private static final Pattern LAND = Pattern.compile("(region|entities)/(r\\.(-?\\d{1,4})\\.(-?\\d{1,4})\\.mca|c\\.-?\\d{1,5}\\.-?\\d{1,5}\\.mcc)");
    private static final Set<String> AIR = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");
    private static final String[] KINDS = {"region", "entities"};
    private static final int REGION = 32;

    private Building() {
    }

    /** Puts the castle into a world that isn't open yet. {@code folder} is the one that holds {@link #OWN}, if there is one. */
    public static Plan put(final Path folder, final Path world) throws IOException {
        final Path own = folder.resolve(OWN);
        if (Files.isRegularFile(own)) {
            try (InputStream in = Files.newInputStream(own)) {
                final Plan p = unpack(in, world);
                LOG.info("Wicket: the castle is the one in {}", OWN);
                return p;
            } catch (final IOException | IllegalArgumentException e) {
                LOG.error("Wicket: {} is no castle, so Wicket's own stands in its place", OWN, e);
            }
        }
        return putWickets(world);
    }

    private static Plan putWickets(final Path world) throws IOException {
        try (InputStream in = Building.class.getResourceAsStream(WICKETS)) {
            if (in == null) throw new IOException("Wicket's jar holds no " + WICKETS);
            return unpack(in, world);
        }
    }

    /** The door as Wicket brings it. Any other castle may have been saved with a damaged one. */
    public static Frame door() throws IOException {
        final Path work = Files.createTempDirectory("wicket-door");
        try {
            putWickets(work);
            return Frame.of(new Land(work));
        } finally {
            sweep(work);
        }
    }

    /** Takes away a folder of our own, with nothing in it that isn't a copy. */
    public static void sweep(final Path work) {
        try (var all = Files.walk(work)) {
            for (final Path p : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        } catch (final IOException x) {
            LOG.warn("Wicket: {} could not be taken away", work, x);
        }
    }

    /**
     * Makes room for a new world where something lies that is none. It is kept under another name beside it, since nobody knows
     * what it is: somebody's building, perhaps, whose {@code level.dat} was lost.
     *
     * @return where it lies now; null if nothing was there
     */
    public static Path aside(final Path world) throws IOException {
        if (!Files.exists(world, LinkOption.NOFOLLOW_LINKS)) return null;
        int n = 1;
        while (Files.exists(left(world, n), LinkOption.NOFOLLOW_LINKS)) n++;
        return Files.move(world, left(world, n));
    }

    private static Path left(final Path world, final int n) {
        return world.resolveSibling(world.getFileName() + "-left-" + n);
    }

    /** All of it is read before the first piece is written: a broken file leaves the world as it was. */
    static Plan unpack(final InputStream from, final Path world) throws IOException {
        final Map<String, byte[]> land = new TreeMap<>();
        Plan plan = null;
        byte[] words = null;
        final ZipInputStream in = new ZipInputStream(from);
        for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
            if (e.getName().equals(PLAN)) plan = Plan.read(new String(words = in.readAllBytes(), StandardCharsets.UTF_8));
            else if (LAND.matcher(e.getName()).matches()) land.put(e.getName(), in.readAllBytes());
        }
        if (plan == null) throw new IOException("it has no " + PLAN);
        if (land.keySet().stream().noneMatch(n -> n.startsWith(KINDS[0]))) throw new IOException("it has no land");
        for (final Map.Entry<String, byte[]> e : land.entrySet()) {
            final Path f = world.resolve(e.getKey());
            Files.createDirectories(f.getParent());
            Files.write(f, e.getValue());
        }
        Files.write(world.resolve(PLAN), words);
        return plan;
    }

    /** Out of a world that was made of it, or of the castle's folder. */
    public static Plan plan(final Path folder) throws IOException {
        return Plan.read(Files.readString(folder.resolve(PLAN)));
    }

    /**
     * Makes the file out of a world that has been saved. Only chunks in which something stands: whoever flies about in it leaves
     * many empty ones behind. {@code work} is an empty folder to work in.
     *
     * @return how many chunks stand in it
     */
    public static int pack(final Path world, final Path file, final Path work) throws IOException {
        // what stands there must be right before it takes the place of the last one
        plan(world);
        int chunks = 0;
        for (final String kind : KINDS) {
            final Path from = world.resolve(kind), copy = work.resolve(kind + "-copy"), to = work.resolve(kind);
            Files.createDirectories(copy);
            Files.createDirectories(to);
            if (!Files.isDirectory(from)) continue;
            // the world may be open: its own files are only read
            try (var files = Files.newDirectoryStream(from)) {
                for (final Path f : files) if (LAND.matcher(kind + "/" + f.getFileName()).matches()) Files.copy(f, copy.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
            try (var files = Files.newDirectoryStream(copy, "*.mca")) {
                for (final Path f : files) {
                    final int n = sift(f, to.resolve(f.getFileName()), kind);
                    if (kind.equals(KINDS[0])) chunks += n;
                }
            }
        }
        if (chunks == 0) throw new IOException("nothing stands in this world");
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(all)) {
            add(out, PLAN, world.resolve(PLAN));
            for (final String kind : KINDS) {
                try (var files = Files.newDirectoryStream(work.resolve(kind))) {
                    for (final Path f : files) add(out, kind + "/" + f.getFileName(), f);
                }
            }
        }
        Files.createDirectories(file.getParent());
        final Path part = file.resolveSibling(file.getFileName() + ".part");
        try {
            Files.write(part, all.toByteArray());
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            // still there if the disk was full
            Files.deleteIfExists(part);
        }
        return chunks;
    }

    private static void add(final ZipOutputStream out, final String name, final Path file) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        Files.copy(file, out);
        out.closeEntry();
    }

    /** The chunks that hold something, into a new file. With none there is no file. */
    private static int sift(final Path from, final Path to, final String kind) throws IOException {
        final Matcher m = LAND.matcher(kind + "/" + from.getFileName());
        if (!m.matches() || m.group(3) == null) return 0;
        final int x = Integer.parseInt(m.group(3)) * REGION, z = Integer.parseInt(m.group(4)) * REGION;
        final RegionStorageInfo info = new RegionStorageInfo("castle", Level.OVERWORLD, kind);
        int n = 0;
        RegionFile out = null;
        try (RegionFile in = new RegionFile(info, from, from.getParent(), false)) {
            for (int i = 0; i < REGION * REGION; i++) {
                final ChunkPos p = new ChunkPos(x + i % REGION, z + i / REGION);
                final CompoundTag chunk;
                try (DataInputStream d = in.getChunkDataInputStream(p)) {
                    if (d == null) continue;
                    chunk = NbtIo.read(d);
                }
                if (!holds(chunk)) continue;
                if (out == null) out = new RegionFile(info, to, to.getParent(), false);
                try (DataOutputStream d = out.getChunkDataOutputStream(p)) {
                    NbtIo.write(chunk, d);
                }
                n++;
            }
        } finally {
            if (out != null) out.close();
        }
        return n;
    }

    /** Whether a block or a thing is in it. */
    static boolean holds(final CompoundTag chunk) {
        if (!chunk.getList("Entities", Tag.TAG_COMPOUND).isEmpty()) return true;
        final ListTag sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            final ListTag kinds = sections.getCompound(i).getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            for (int k = 0; k < kinds.size(); k++) if (!AIR.contains(kinds.getCompound(k).getString("Name"))) return true;
        }
        return false;
    }
}
