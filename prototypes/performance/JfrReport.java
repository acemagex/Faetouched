import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shares of a flight recording by mod. java JfrReport.java <file.jfr> [cpu|alloc|gen|lines <text>] [rows] [--from <epoch ms> --to <epoch ms>]
 * A recording file also holds what Java still had from before its start, so give the part that was measured (phases.csv, startMs).
 * cpu: what ran, by thread group and mod. alloc: who allocated. gen: the world generation threads by stage, feature and mod.
 * lines <text>: the callers of every line that holds the text. The rule for whose a line is stands in owner.js; keep both alike.
 */
public class JfrReport {
    static final Pattern PLAIN = Pattern.compile("minecraft|neoforge|-|java\\..*|jdk\\..*|fml_.*|fml|net\\.neoforged\\..*|cpw\\.mods\\..*|com\\.mojang\\..*|datafixerupper|brigadier|authlib|logging|it\\.unimi\\..*"
            + "|org\\.lwjgl.*|org\\.joml|joml|io\\.netty.*|com\\.google\\..*|org\\.apache.*|org\\.slf4j|org\\.spongepowered.*|mixinextras.*|mixinsquared|com\\.ibm\\..*|oshi.*|perfprobe");
    static final Pattern INJECTED = Pattern.compile("^(?:handler|redirect|wrapOperation|wrapWithCondition|modify\\w*|localvar|args|constant|wrapMethod|inject\\w*|md\\w*|getMethod|shadow)\\$[a-z0-9]{3,8}\\$([a-z0-9_.-]+)\\$.*");
    static int rows = 25;

    static final class Table {
        final Map<String, Double> m = new HashMap<>();
        double total;

        void add(String k, double w) {
            m.merge(k, w, Double::sum);
        }

        void print(String title, double of, String unit) {
            System.out.printf("%n-- %s%n", title);
            m.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(rows)
                    .forEach(e -> System.out.printf("%6.1f%%  %s%n", 100 * e.getValue() / of, e.getKey()));
        }
    }

    static String module(RecordedFrame f) {
        String n = f.getMethod().getType().getValue("package") instanceof jdk.jfr.consumer.RecordedObject p && p.getValue("module") instanceof jdk.jfr.consumer.RecordedObject q ? q.getString("name") : null;
        return n == null ? "-" : n;
    }

    static final Map<String, String> owners = new HashMap<>();

    static String owner(RecordedFrame f) {
        String id = f.getMethod().getType().getName() + "." + f.getMethod().getName();
        String o = owners.get(id);
        if (o == null) {
            Matcher m = INJECTED.matcher(f.getMethod().getName());
            String mod = module(f);
            o = m.matches() ? m.group(1) : PLAIN.matcher(mod).matches() ? "" : mod;
            owners.put(id, o);
        }
        return o;
    }

    static String name(RecordedFrame f) {
        String c = f.getMethod().getType().getName();
        return c.substring(c.lastIndexOf('.') + 1) + "." + f.getMethod().getName();
    }

    static final Pattern LIBRARY = Pattern.compile("(?:java|javax|jdk|sun|com\\.google|it\\.unimi|org\\.apache|org\\.joml|io\\.netty)\\..*");

    /** The first line outside Java's own lists, texts and streams and the plain libraries: who asked for the memory. */
    static RecordedFrame caller(List<RecordedFrame> fr) {
        for (RecordedFrame f : fr) if (!LIBRARY.matcher(f.getMethod().getType().getName()).matches()) return f;
        return fr.get(0);
    }

    static long option(List<String> args, String name, long none) {
        int at = args.indexOf(name);
        if (at < 0) return none;
        args.remove(at);
        return Long.parseLong(args.remove(at));
    }

    static String group(RecordedThread t) {
        String n = t == null || t.getJavaName() == null ? "(other)" : t.getJavaName();
        return n.replaceAll("[-# ]*\\d+", "");
    }

    public static void main(String[] given) throws Exception {
        List<String> rest = new ArrayList<>(List.of(given));
        long from = option(rest, "--from", Long.MIN_VALUE), to = option(rest, "--to", Long.MAX_VALUE);
        String[] a = rest.toArray(String[]::new);
        String mode = a.length > 1 ? a[1] : "cpu", text = mode.equals("lines") ? a[2] : null;
        int r = mode.equals("lines") ? 3 : 2;
        if (a.length > r) rows = Integer.parseInt(a[r]);
        Map<String, Table[]> by = new HashMap<>();
        Map<String, Double> groupTotal = new HashMap<>();
        double all = 0;
        long cut = 0, first = Long.MAX_VALUE, last = 0;
        double before = 0;
        Set<Long> met = new LinkedHashSet<>();
        try (RecordingFile f = new RecordingFile(Path.of(a[0]))) {
            while (f.hasMoreEvents()) {
                RecordedEvent e = f.readEvent();
                String type = e.getEventType().getName();
                long at = e.getStartTime().toEpochMilli();
                if (at < from || at > to) continue;
                first = Math.min(first, e.getStartTime().toEpochMilli());
                last = Math.max(last, e.getStartTime().toEpochMilli());
                boolean cpu = type.equals("jdk.ExecutionSample") || type.equals("jdk.NativeMethodSample"), alloc = type.equals("jdk.ObjectAllocationSample");
                if (mode.equals("alloc") ? !alloc : !cpu) continue;
                // A sample weighs all its thread has asked for since its last one: a thread's first also counts the time before.
                if (alloc && e.getThread() != null && met.add(e.getThread().getId())) {
                    before += e.getLong("weight");
                    continue;
                }
                RecordedStackTrace st = e.getStackTrace();
                if (st == null) continue;
                List<RecordedFrame> fr = new ArrayList<>();
                for (RecordedFrame x : st.getFrames()) if (x.isJavaFrame()) fr.add(x);
                if (fr.isEmpty()) continue;
                RecordedThread th = alloc ? e.getThread() : e.getThread("sampledThread");
                String top = name(fr.get(0));
                // threads that only wait are sampled inside native code too
                if (!alloc && idle(top)) continue;
                double w = alloc ? e.getLong("weight") : 1;
                if (st.isTruncated()) cut++;
                all += w;
                String g = group(th);
                if (mode.equals("gen")) {
                    String stage = stage(fr);
                    if (stage == null) continue;
                    g = "world generation";
                    Table[] t = by.computeIfAbsent(g, k -> tables());
                    t[3].add(stage, w);
                    String feat = feature(fr);
                    if (feat != null) t[4].add(feat, w);
                }
                if (mode.equals("lines")) {
                    for (int i = 0; i < fr.size(); i++) {
                        if (!name(fr.get(i)).contains(text)) continue;
                        StringBuilder b = new StringBuilder(name(fr.get(i)));
                        for (int j = i + 1; j < Math.min(fr.size(), i + 9); j++) b.append(" < ").append(name(fr.get(j)));
                        by.computeIfAbsent(g, k -> tables())[2].add(b.toString(), w);
                        groupTotal.merge(g, w, Double::sum);
                        break;
                    }
                    continue;
                }
                groupTotal.merge(g, w, Double::sum);
                Table[] t = by.computeIfAbsent(g, k -> tables());
                Set<String> in = new LinkedHashSet<>();
                for (RecordedFrame x : fr) if (!owner(x).isEmpty()) in.add(owner(x));
                String own = in.isEmpty() ? "(the game itself)" : in.iterator().next();
                t[0].add(own, w);
                for (String o : in) t[1].add(o, w);
                String where = alloc ? kind(e.getClass("objectClass").getName()) + " in " + name(caller(fr)) : top;
                t[2].add(own + ": " + where, w);
                if (alloc) {
                    Table[] every = by.computeIfAbsent(EVERY, k -> tables());
                    every[0].add(own, w);
                    for (String o : in) every[1].add(o, w);
                    every[2].add(own + ": " + name(caller(fr)) + " (" + g + ")", w);
                    every[3].add(kind(e.getClass("objectClass").getName()), w);
                }
            }
        }
        double secs = (last - first) / 1000.0;
        System.out.printf("%s: %.0f s, %s%s, %d stacks cut off%n", Path.of(a[0]).getFileName(), secs, mode.equals("alloc") ? String.format("%.0f MB/s allocated (sampled weight; first samples of %d threads, %.0f MB, left out)", all / secs / 1e6, met.size(), before / 1e6) : String.format("%.0f samples", all), "", cut);
        final double total = all;
        if (mode.equals("alloc") && all > 0) groupTotal.put(EVERY, all);
        groupTotal.entrySet().stream().sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).limit(mode.equals("lines") ? 4 : 8).forEach(e -> {
            System.out.printf("%n## %s: %.1f%% of all%s%n", e.getKey(), 100 * e.getValue() / total, mode.equals("alloc") ? String.format(", %.0f MB/s", e.getValue() / secs / 1e6) : "");
            Table[] t = by.get(e.getKey());
            String[] titles = {"by mod (the topmost mod in the stack)", "anywhere in the stack", "places", mode.equals("alloc") ? "kinds of objects" : "stages", "features and structures"};
            for (int i = 0; i < t.length; i++) if (!t[i].m.isEmpty()) t[i].print(titles[i], e.getValue(), "");
        });
    }

    static final String EVERY = "every thread together";

    /** [B is byte[], [Lnet.minecraft.X; is X[]. */
    static String kind(String n) {
        String[] plain = {"[B", "byte", "[I", "int", "[J", "long", "[C", "char", "[D", "double", "[F", "float", "[S", "short", "[Z", "boolean"};
        StringBuilder more = new StringBuilder();
        while (n.startsWith("[")) {
            for (int i = 0; i < plain.length; i += 2) if (n.equals(plain[i])) return plain[i + 1] + "[]" + more;
            n = n.substring(1);
            more.append("[]");
            if (n.startsWith("L")) n = n.substring(1, n.length() - 1);
        }
        return n.substring(n.lastIndexOf('.') + 1) + more;
    }

    static Table[] tables() {
        Table[] t = new Table[5];
        for (int i = 0; i < t.length; i++) t[i] = new Table();
        return t;
    }

    static boolean idle(String n) {
        return n.equals("Unsafe.park") || n.startsWith("Object.wait") || n.startsWith("Thread.sleep") || n.startsWith("WindowsSelectorImpl") || n.startsWith("WEPoll.") || n.startsWith("Net.poll")
                || n.startsWith("ProcessHandleImpl.wait") || n.startsWith("NioSocketImpl") || n.startsWith("FileInputStream.readBytes") || n.startsWith("Net.accept") || n.startsWith("WindowsWatchService")
                || n.startsWith("SocketDispatcher") || n.startsWith("Iocp.") || n.startsWith("Reference.wait") || n.startsWith("ReferenceQueue") || n.startsWith("ProcessImpl.wait");
    }

    // The stage by the game's own names, the innermost that fits.
    static final String[][] STAGES = {
            {"applyBiomeDecoration", "features and structure pieces"}, {"applyCarvers", "carvers"}, {"buildSurface", "surface"}, {"doFill", "noise (terrain shape)"}, {"fillFromNoise", "noise (terrain shape)"},
            {"createBiomes", "biomes"}, {"fillBiomesFromNoise", "biomes"}, {"createStructures", "structure starts"}, {"createReferences", "structure references"}, {"initializeLight", "light"}, {"lightChunk", "light"},
            {"spawnOriginalMobs", "first creatures"}, {"generateSpawn", "first creatures"}, {"ChunkSerializer.write", "saving"}, {"ChunkSerializer.read", "loading"}};

    static String stage(List<RecordedFrame> fr) {
        for (RecordedFrame f : fr) for (String[] s : STAGES) if (name(f).contains(s[0])) return s[1];
        for (RecordedFrame f : fr) if (name(f).startsWith("ChunkStatusTasks.") || name(f).startsWith("ChunkStep.")) return "other: " + name(f);
        return null;
    }

    /** The feature class that ConfiguredFeature.place called, or the structure piece that StructureStart.placeInChunk called. */
    static String feature(List<RecordedFrame> fr) {
        for (int i = fr.size() - 1; i > 0; i--) {
            String n = name(fr.get(i));
            if (n.equals("StructureStart.placeInChunk")) return "structure: " + piece(fr, i);
            if (n.equals("ConfiguredFeature.place")) {
                for (int j = i - 1; j >= 0; j--) {
                    String c = fr.get(j).getMethod().getType().getName();
                    if (c.equals("net.minecraft.world.level.levelgen.feature.Feature")) continue;
                    return "feature: " + c.substring(c.lastIndexOf('.') + 1) + " (" + (owner(fr.get(j)).isEmpty() ? "minecraft" : owner(fr.get(j))) + ")";
                }
            }
        }
        for (RecordedFrame f : fr) if (name(f).startsWith("PlacedFeature.") || name(f).contains("PlacementModifier") || name(f).endsWith("Placement.getPositions")) return "placement rules of features";
        return null;
    }

    static String piece(List<RecordedFrame> fr, int i) {
        for (int j = i - 1; j >= 0; j--) {
            String c = fr.get(j).getMethod().getType().getName();
            if (!c.contains("StructureStart") && !c.endsWith(".PiecesContainer") && !c.startsWith("java.")) return c.substring(c.lastIndexOf('.') + 1);
        }
        return "?";
    }
}
