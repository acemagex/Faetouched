package dev.acemagex.wicket.room;

import com.google.common.hash.Hashing;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.flight.Plan;
import java.io.ByteArrayInputStream;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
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
 * own. One in {@code config/wicket} takes its place, which is how a player has a castle of their own. A pack may bring others
 * beside it, each under a name, and a setting says which one counts.
 *
 * <p>A castle may have a painted picture in its file, for the time in which it is made ({@code picture.Scene}).
 */
public final class Building {

    /** In the settings of the game, and so among the copies that the castle's server gets. */
    public static final String OWN = "config/wicket/castle.zip";
    /** Where castles lie that have a name. */
    public static final String NAMED = "config/wicket/castles/";
    public static final String PLAN = "castle.json";

    private static final Logger LOG = LogUtils.getLogger();
    private static final String WICKETS = "/wicket/castle.zip";
    /** What a world keeps in its folder of the land, and nothing else: a file from somewhere else can't put anything elsewhere. */
    private static final Pattern LAND = Pattern.compile("(region|entities)/(r\\.(-?\\d{1,4})\\.(-?\\d{1,4})\\.mca|c\\.-?\\d{1,5}\\.-?\\d{1,5}\\.mcc)");
    private static final Pattern PICTURE = Pattern.compile("picture/([a-z]{1,32}\\.(?:json|png))");
    /** In bytes, all files of a picture together: one of 880 by 480 has a quarter of a million. */
    static final int LARGEST_PICTURE = 32 << 20, LARGEST_PLAN = 1 << 20;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,64}");
    /** In a world made of a castle: the name of that castle. Without it the world is of the player's own one, or of Wicket's. */
    private static final String CALLED = "castle_name.txt";
    /** In a castle's file and in a world made of it: the mods whose blocks stand there, one to a line. Written at each save. */
    private static final String BUILT = "built_with.txt";
    /** In a world made of a castle: the fingerprint of that castle's file, as it was then or at the last save. */
    private static final String WAS = "castle_was.txt";
    /** In a world made of a castle that was opened without some of its mods: which ones. */
    private static final String HOLES = "castle_opened_without.txt";
    private static final Set<String> AIR = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");
    private static final String[] KINDS = {"region", "entities"};
    private static final int REGION = 32;

    private Building() {
    }

    /** Whether a castle can be called so. The name becomes the name of a file. */
    public static boolean isName(final String name) {
        return NAME.matcher(name).matches();
    }

    /** Where the castle of this name lies, from the game's folder. The one without a name is the player's own. */
    public static String file(final String name) {
        if (name.isEmpty()) return OWN;
        if (!isName(name)) throw new IllegalArgumentException("no castle can be called " + name);
        return NAMED + name + ".zip";
    }

    /** The files that may stand there, the wanted one first. Wicket's own castle comes after all of them. */
    private static List<String> order(final String wanted) {
        if (wanted.isEmpty()) return List.of(wanted);
        if (isName(wanted)) return List.of(wanted, "");
        LOG.error("Wicket: no castle can be called {}", wanted);
        return List.of("");
    }

    /**
     * Puts a castle into a world that isn't open yet: the wanted one, or else the next best. Something must stand there.
     *
     * @param folder the one that holds {@code config/wicket}
     * @param wanted the name of a castle, or nothing for the player's own
     * @param mods   which mods are here
     */
    public static Plan put(final Path folder, final String wanted, final Predicate<String> mods, final Path world) throws IOException {
        for (final String name : order(wanted)) {
            final Path file = folder.resolve(file(name));
            if (!Files.isRegularFile(file)) {
                if (!name.isEmpty()) LOG.error("Wicket: there is no {}, so another castle stands in its place", file(name));
                continue;
            }
            try {
                final Plan p = unpack(Files.newInputStream(file), name, mods, world);
                LOG.info("Wicket: the castle is the one in {}", file(name));
                return p;
            } catch (final IOException | IllegalArgumentException e) {
                LOG.error("Wicket: {} can't be the castle, so another one stands in its place", file(name), e);
            }
        }
        LOG.info("Wicket: the castle is Wicket's own");
        return putWickets(world);
    }

    /**
     * The same for a world to build in, and here no other castle takes the place of one that can't stand: what is built there is
     * saved over the file it is from, and that would be somebody's work lost.
     */
    public static Plan putToBuild(final Path folder, final String wanted, final Predicate<String> mods, final Path world) throws IOException {
        final Path file = folder.resolve(file(wanted));
        if (Files.exists(file)) {
            final byte[] all = Files.readAllBytes(file);
            final Plan p = unpack(new ByteArrayInputStream(all), wanted, mods, world, true);
            Files.writeString(world.resolve(WAS), print(all));
            return p;
        }
        if (!wanted.isEmpty()) throw new IOException("there is no " + file(wanted));
        return putWickets(world);
    }

    /** Nothing happens if all of them are here. */
    private static void fits(final List<String> needs, final Predicate<String> mods) throws IOException {
        final List<String> missing = needs.stream().filter(mods.negate()).toList();
        if (!missing.isEmpty()) throw new IOException("it is built with blocks of mods that aren't here: " + String.join(", ", missing));
    }

    private static List<String> lines(final String text) {
        return text.lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    private static String print(final byte[] file) {
        return Hashing.sha256().hashBytes(file).toString();
    }

    /**
     * @param of    what the castle says of itself: its {@link #PLAN}, word for word. Empty for Wicket's own
     * @param files by their names; none if that castle has no picture
     */
    public record Picture(String of, Map<String, byte[]> files) {
    }

    /** What a file says it holds may be far less than what comes out of it. */
    private static byte[] read(final InputStream in, final String name, final int most) throws IOException {
        final byte[] is = in.readNBytes(most + 1);
        if (is.length > most) throw new IOException(name + " is larger than " + (most >> 10) + " KB");
        return is;
    }

    /** The painted picture of the castle that {@link #put} would take. Only the head of its land is looked at, so this is quick. */
    public static Picture picture(final Path folder, final String wanted, final Predicate<String> mods) {
        for (final String name : order(wanted)) {
            final Path file = folder.resolve(file(name));
            if (!Files.isRegularFile(file)) {
                if (!name.isEmpty()) LOG.warn("Wicket: there is no {}, so the picture is another castle's", file(name));
                continue;
            }
            try (ZipFile zip = new ZipFile(file.toFile())) {
                final Map<String, byte[]> picture = new TreeMap<>();
                final ZipEntry plan = zip.getEntry(PLAN);
                if (plan == null || zip.stream().noneMatch(e -> isLand(e.getName()))) continue;
                final String of;
                try (InputStream in = zip.getInputStream(plan)) {
                    of = new String(read(in, PLAN, LARGEST_PLAN), StandardCharsets.UTF_8);
                }
                fits(Plan.read(of).mods(), mods);
                try {
                    int left = LARGEST_PICTURE;
                    for (final ZipEntry e : zip.stream().filter(e -> PICTURE.matcher(e.getName()).matches()).toList()) {
                        try (InputStream in = zip.getInputStream(e)) {
                            final byte[] is = read(in, e.getName(), left);
                            left -= is.length;
                            picture.put(e.getName().substring(e.getName().indexOf('/') + 1), is);
                        }
                    }
                } catch (final IOException e) {
                    // the castle itself may be sound, and it is the one that will stand
                    LOG.warn("Wicket: the picture in {} can't be read, so Wicket's own is shown: {}", file(name), e.getMessage());
                    picture.clear();
                }
                return new Picture(of, picture);
            } catch (final IOException | IllegalArgumentException e) {
                // the castle's server meets the same, and its log says it in full
                LOG.warn("Wicket: {} can't be the castle: {}", file(name), e.getMessage());
            }
        }
        return new Picture("", Map.of());
    }

    /** Whether a world made of a castle's file has a picture with it. */
    public static boolean hasPicture(final Path world) {
        return Files.isRegularFile(world.resolve("picture/picture.json"));
    }

    /** That picture. Empty if it has none. */
    public static Map<String, byte[]> pictureIn(final Path world) throws IOException {
        final Map<String, byte[]> picture = new TreeMap<>();
        final Path folder = world.resolve("picture");
        if (!Files.isDirectory(folder)) return picture;
        try (var files = Files.newDirectoryStream(folder)) {
            int left = LARGEST_PICTURE;
            for (final Path f : files) {
                if (!PICTURE.matcher("picture/" + f.getFileName()).matches()) continue;
                try (InputStream in = Files.newInputStream(f)) {
                    final byte[] is = read(in, f.getFileName().toString(), left);
                    left -= is.length;
                    picture.put(f.getFileName().toString(), is);
                }
            }
        }
        return picture;
    }

    private static boolean isLand(final String name) {
        return name.startsWith(KINDS[0]) && LAND.matcher(name).matches();
    }

    private static Plan putWickets(final Path world) throws IOException {
        try (InputStream in = Building.class.getResourceAsStream(WICKETS)) {
            if (in == null) throw new IOException("Wicket's jar holds no " + WICKETS);
            return unpack(in, "", m -> true, world);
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

    static Plan unpack(final InputStream from, final String name, final Predicate<String> mods, final Path world) throws IOException {
        return unpack(from, name, mods, world, false);
    }

    /**
     * All of it is read before the first piece is written: a broken file leaves the world as it was.
     *
     * @param toBuild then not one block may be missing in it. To look at, a castle with a hole is better than another one
     */
    private static Plan unpack(final InputStream from, final String name, final Predicate<String> mods, final Path world, final boolean toBuild) throws IOException {
        final Map<String, byte[]> land = new TreeMap<>();
        Plan plan = null;
        byte[] words = null;
        List<String> built = List.of();
        try (ZipInputStream in = new ZipInputStream(from)) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                if (e.getName().equals(PLAN)) plan = Plan.read(new String(words = in.readAllBytes(), StandardCharsets.UTF_8));
                else if (e.getName().equals(BUILT)) built = lines(new String(in.readAllBytes(), StandardCharsets.UTF_8));
                else if (LAND.matcher(e.getName()).matches() || PICTURE.matcher(e.getName()).matches()) land.put(e.getName(), in.readAllBytes());
            }
        }
        if (plan == null) throw new IOException("it has no " + PLAN);
        if (land.keySet().stream().noneMatch(Building::isLand)) throw new IOException("it has no land");
        fits(plan.mods(), mods);
        if (toBuild) fits(built, mods);
        final List<String> gone = built.stream().filter(mods.negate()).toList();
        if (!gone.isEmpty()) LOG.warn("Wicket: {} not here, so their blocks are missing in this castle", String.join(", ", gone));
        for (final Map.Entry<String, byte[]> e : land.entrySet()) {
            final Path f = world.resolve(e.getKey());
            Files.createDirectories(f.getParent());
            Files.write(f, e.getValue());
        }
        Files.write(world.resolve(PLAN), words);
        if (built.isEmpty()) Files.deleteIfExists(world.resolve(BUILT));
        else Files.write(world.resolve(BUILT), built);
        if (name.isEmpty()) Files.deleteIfExists(world.resolve(CALLED));
        else Files.writeString(world.resolve(CALLED), name);
        return plan;
    }

    /** Out of a world that was made of it, or of the castle's folder. */
    public static Plan plan(final Path folder) throws IOException {
        return Plan.read(words(folder));
    }

    /** The same as it is written there. */
    public static String words(final Path folder) throws IOException {
        return Files.readString(folder.resolve(PLAN));
    }

    /**
     * Before a world made of a castle is opened: without one of its mods the game would put air where their blocks were.
     *
     * @throws IOException with what is missing
     */
    public static void opens(final Path world, final Predicate<String> mods) throws IOException {
        fits(needs(world), mods);
    }

    private static List<String> needs(final Path world) throws IOException {
        final Set<String> all = new TreeSet<>(plan(world).mods());
        if (Files.exists(world.resolve(BUILT))) all.addAll(lines(Files.readString(world.resolve(BUILT))));
        return List.copyOf(all);
    }

    /** As such a world opens, whoever opened it: if a mod of its is missing, the world remembers that, and isn't saved over its castle. */
    public static void opened(final Path world, final Predicate<String> mods) throws IOException {
        final List<String> gone = needs(world).stream().filter(mods.negate()).toList();
        if (gone.isEmpty()) return;
        LOG.warn("Wicket: this world is open without {}, so it may have lost their blocks and isn't saved as a castle any more", String.join(", ", gone));
        Files.write(world.resolve(HOLES), gone);
    }

    /** The castle of which a world was made: its name, or nothing for the player's own or Wicket's. */
    public static String name(final Path world) throws IOException {
        final Path called = world.resolve(CALLED);
        if (!Files.exists(called)) return "";
        final String name = Files.readString(called).strip();
        // a guess here would be a castle written over another one
        if (!isName(name)) throw new IOException(CALLED + " in the world's folder names no castle");
        return name;
    }

    /**
     * Saves the castle that stands in a world into the file this world was made of, and into no other: whatever the settings say by
     * now, and whichever castle stands in the other worlds. If that file has become another one meanwhile, it is kept beside it.
     * {@code world} has been saved; {@code work} is an empty folder.
     */
    public static Saved save(final Path folder, final Path world, final Predicate<String> mods, final Path work) throws IOException {
        final String file = file(name(world));
        // the game has put air where their blocks were
        opens(world, mods);
        final Path holes = world.resolve(HOLES), to = folder.resolve(file);
        if (Files.exists(holes)) throw new IOException("this world was opened without " + String.join(", ", lines(Files.readString(holes))) + ", and their blocks may be gone. To save it all the same, delete " + HOLES + " in its folder");
        final Path kept = keep(to, world);
        final int chunks;
        try {
            chunks = pack(world, to, work, mods);
        } catch (final IOException | RuntimeException e) {
            if (kept != null) Files.deleteIfExists(kept);
            throw e;
        }
        try {
            Files.writeString(world.resolve(WAS), print(Files.readAllBytes(to)));
        } catch (final IOException e) {
            // it is saved. The next save only keeps one file more than it had to
            LOG.warn("Wicket: the world can't note what it was saved as", e);
        }
        return new Saved(file, chunks, kept == null ? "" : file.replaceFirst("[^/]*$", "") + kept.getFileName());
    }

    /** A copy of what lies there, unless it is the very file that this world was made of or saved as. Null if there is none to keep. */
    private static Path keep(final Path file, final Path world) throws IOException {
        if (!Files.exists(file)) return null;
        final Path was = world.resolve(WAS);
        if (Files.exists(was) && Files.readString(was).strip().equals(print(Files.readAllBytes(file)))) return null;
        final String name = file.getFileName().toString().replaceFirst("\\.zip$", "-left-");
        int n = 1;
        while (Files.exists(file.resolveSibling(name + n + ".zip"), LinkOption.NOFOLLOW_LINKS)) n++;
        return Files.copy(file, file.resolveSibling(name + n + ".zip"));
    }

    /**
     * @param file   where, from the game's folder
     * @param chunks how many stand in it
     * @param kept   where the castle lies that was there before and wasn't this one; empty if there was none
     */
    public record Saved(String file, int chunks, String kept) {
    }

    /**
     * Makes the file out of a world that has been saved. Only chunks in which something stands: whoever flies about in it leaves
     * many empty ones behind. {@code work} is an empty folder to work in.
     *
     * @return how many chunks stand in it
     */
    static int pack(final Path world, final Path file, final Path work, final Predicate<String> mods) throws IOException {
        final Set<String> of = new TreeSet<>();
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
                    final int n = sift(f, to.resolve(f.getFileName()), kind, of);
                    if (kind.equals(KINDS[0])) chunks += n;
                }
            }
        }
        if (chunks == 0) throw new IOException("nothing stands in this world");
        of.remove("minecraft");
        of.removeIf(mods.negate());
        if (of.isEmpty()) Files.deleteIfExists(world.resolve(BUILT));
        else Files.write(world.resolve(BUILT), of);
        final ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(all)) {
            add(out, PLAN, world.resolve(PLAN));
            if (!of.isEmpty()) add(out, BUILT, world.resolve(BUILT));
            final Path picture = world.resolve("picture");
            if (Files.isDirectory(picture)) {
                try (var files = Files.newDirectoryStream(picture)) {
                    for (final Path f : files) if (PICTURE.matcher("picture/" + f.getFileName()).matches()) add(out, "picture/" + f.getFileName(), f);
                }
            }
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

    /** The chunks that hold something, into a new file. With none there is no file. {@code of} gets the makers of what they hold. */
    private static int sift(final Path from, final Path to, final String kind, final Set<String> of) throws IOException {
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
                makers(chunk, of);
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

    /** The mods of its blocks and things, by the first half of their names. */
    static void makers(final CompoundTag chunk, final Set<String> of) {
        final ListTag things = chunk.getList("Entities", Tag.TAG_COMPOUND), sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < things.size(); i++) of.add(maker(things.getCompound(i).getString("id")));
        for (int i = 0; i < sections.size(); i++) {
            final ListTag kinds = sections.getCompound(i).getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            for (int k = 0; k < kinds.size(); k++) of.add(maker(kinds.getCompound(k).getString("Name")));
        }
    }

    private static String maker(final String id) {
        return id.substring(0, Math.max(0, id.indexOf(':')));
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
