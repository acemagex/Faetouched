import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who keeps an object alive? Reads a heap dump (HPROF, 8-byte ids) and answers from standard input, one question a line:
 *
 *   find <class>             its instances, numbered, and which of them can be reached
 *   path <id>                the shortest path from a root to it
 *   why <class>              the shortest path to each of its instances
 *   holders <class> <n>     finds a path to one of its instances, cuts it where a mod's own field begins, and asks again, until none is
 *                            reached or n fields are cut. What it prints is the list of all holders, not only the nearest
 *   cut <class>#<field>      from now on this field holds nothing (a * at the end of either name stands for anything)
 *   block <id> ...           from now on these objects hold nothing and are not there
 *   back                     forget every cut and block
 *   soft on|off              whether a soft reference holds (off at the start; weak ones never do)
 *   in <id>                  everything that refers to it directly
 *   show <id>                its fields
 *   text <id>                what one String says, for the name of a thread or a script (the dump holds chat too: ask for no more)
 *   lost <n>                 what the last cuts and blocks set free against the whole: bytes, and the n largest classes
 *   tree <MB> <depth> <id> ...   what goes with these objects, as a tree: each line is what is held through that one alone, so what
 *                            emptying it would set free. Then the same by class: bytes that belong to the nearest class with a name of its own
 *   quit
 *
 *   java -Xmx8g HeapHolders.java <dump.hprof> < questions.txt
 *
 * It takes more memory than a game, and nobody sees it in the PC's line: read a dump inside the turn of the whole computer that
 * made it, with its minutes counted in, or in a turn of its own.
 *
 * The dump holds the player's name and chat: it stays on the computer. This program prints names of classes and fields, and
 * numbers; a text only where "text" asks for one.
 */
public class HeapHolders {
    static final int CHUNK = 30;
    static MappedByteBuffer[] map;
    static long size;

    static byte b(long p) { return map[(int) (p >>> CHUNK)].get((int) (p & ((1 << CHUNK) - 1))); }
    static int u1(long p) { return b(p) & 255; }
    static int u2(long p) { return map[(int) (p >>> CHUNK)].getShort((int) (p & ((1 << CHUNK) - 1))) & 0xffff; }
    static int i4(long p) { return map[(int) (p >>> CHUNK)].getInt((int) (p & ((1 << CHUNK) - 1))); }
    static long i8(long p) { return map[(int) (p >>> CHUNK)].getLong((int) (p & ((1 << CHUNK) - 1))); }

    static final int[] WIDTH = {0, 0, 8, 0, 1, 2, 4, 8, 1, 2, 4, 8};

    static long[] offsets = new long[1 << 24]; // where each object's record begins, by number
    static long[] ids = new long[1 << 24];
    static int count;
    static long low;
    static long[] bits;
    static int[] ranks;
    static final Map<Long, Long> strings = new HashMap<>();
    static final Map<Long, Long> classNames = new HashMap<>();
    static final Map<Long, Long> classAt = new HashMap<>();
    static final List<long[]> roots = new ArrayList<>(); // kind, id

    /** An object's number, or -1 for null and for what the dump does not hold. */
    static int number(long id) {
        long i = (id - low) >> 3;
        if (id == 0 || i < 0 || (i >> 6) >= bits.length) return -1;
        long w = bits[(int) (i >> 6)], m = 1L << (i & 63);
        return (w & m) == 0 ? -1 : ranks[(int) (i >> 6)] + Long.bitCount(w & (m - 1));
    }

    static void add(long id, long at) {
        if (count == ids.length) {
            ids = Arrays.copyOf(ids, count + (count >> 1));
            offsets = Arrays.copyOf(offsets, ids.length);
        }
        ids[count] = id;
        offsets[count++] = at;
    }

    static long constants(long p) { // over a class's constants, to its static fields
        int n = u2(p);
        p += 2;
        for (; n > 0; n--) p += 3 + WIDTH[u1(p + 2)];
        return p;
    }

    static void read() {
        long p = 0;
        while (b(p) != 0) p++;
        if (i4(p + 1) != 8) throw new IllegalStateException("ids of " + i4(p + 1) + " bytes");
        p += 13;
        while (p < size) {
            int tag = u1(p);
            long len = i4(p + 5) & 0xffffffffL, at = p + 9;
            if (tag == 0x01) strings.put(i8(at), at);
            else if (tag == 0x02) classNames.put(i8(at + 4), i8(at + 16));
            else if (tag == 0x0C || tag == 0x1C) segment(at, at + len);
            p = at + len;
        }
        low = Long.MAX_VALUE;
        long high = 0;
        for (int i = 0; i < count; i++) {
            low = Math.min(low, ids[i]);
            high = Math.max(high, ids[i]);
        }
        bits = new long[(int) (((high - low) >> 9) + 1)];
        for (int i = 0; i < count; i++) {
            long k = (ids[i] - low) >> 3;
            bits[(int) (k >> 6)] |= 1L << (k & 63);
        }
        ranks = new int[bits.length];
        int n = 0;
        for (int i = 0; i < bits.length; i++) {
            ranks[i] = n;
            n += Long.bitCount(bits[i]);
        }
        long[] sorted = new long[n];
        for (int i = 0; i < count; i++) sorted[number(ids[i])] = offsets[i];
        offsets = sorted;
        ids = null;
        count = n;
    }

    static void segment(long p, long end) {
        while (p < end) {
            long at = p;
            int tag = u1(p++);
            switch (tag) {
                case 0xFF, 0x05, 0x07 -> { roots.add(new long[]{tag, i8(p)}); p += 8; }
                case 0x01 -> { roots.add(new long[]{tag, i8(p)}); p += 16; }
                case 0x02, 0x03, 0x08 -> { roots.add(new long[]{tag, i8(p)}); p += 16; }
                case 0x04, 0x06 -> { roots.add(new long[]{tag, i8(p)}); p += 12; }
                case 0x20 -> {
                    long id = i8(p);
                    add(id, at);
                    classAt.put(id, at);
                    p = constants(p + 64);
                    int n = u2(p);
                    p += 2;
                    for (; n > 0; n--) p += 9 + WIDTH[u1(p + 8)];
                    p += 2 + 9L * u2(p);
                }
                case 0x21 -> { add(i8(p), at); p += 24 + (i4(p + 20) & 0xffffffffL); }
                case 0x22 -> { add(i8(p), at); p += 24 + 8L * i4(p + 12); }
                case 0x23 -> { add(i8(p), at); p += 17 + (long) i4(p + 12) * WIDTH[u1(p + 16)]; }
                default -> throw new IllegalStateException("record " + tag + " at " + at);
            }
        }
    }

    static String text(long id) {
        Long at = strings.get(id);
        if (at == null) return "?";
        int n = i4(at - 4) - 8;
        byte[] t = new byte[n];
        for (int i = 0; i < n; i++) t[i] = b(at + 8 + i);
        return new String(t, StandardCharsets.UTF_8);
    }

    static String className(long id) {
        Long n = classNames.get(id);
        return n == null ? "class?" : text(n).replace('/', '.');
    }

    /** Which bytes of an instance are references that hold, and what each is called. */
    record Layout(int[] at, String[] name) { }

    static final Set<String> cuts = new HashSet<>();
    static final Set<Integer> blocked = new HashSet<>();
    static boolean soft;
    static Map<Long, Layout> layouts = new HashMap<>();

    static boolean like(String name, String pattern) {
        return pattern.endsWith("*") ? name.startsWith(pattern.substring(0, pattern.length() - 1)) : name.equals(pattern);
    }

    static boolean isCut(String owner, String field) {
        for (String c : cuts) {
            int i = c.indexOf('#');
            if (like(owner, c.substring(0, i)) && like(field, c.substring(i + 1))) return true;
        }
        return false;
    }

    static long superOf(long at) { return i8(at + 13); }

    static Layout layout(long cls) {
        Layout l = layouts.get(cls);
        if (l != null) return l;
        boolean isSoft = false;
        for (long c = cls; c != 0 && classAt.containsKey(c); c = superOf(classAt.get(c))) isSoft |= className(c).equals("java.lang.ref.SoftReference");
        int[] at = new int[16];
        String[] names = new String[16];
        int n = 0, offset = 0;
        for (long c = cls; c != 0 && classAt.containsKey(c); c = superOf(classAt.get(c))) {
            String owner = className(c);
            long p = constants(classAt.get(c) + 1 + 64);
            int s = u2(p);
            p += 2;
            for (; s > 0; s--) p += 9 + WIDTH[u1(p + 8)];
            int f = u2(p);
            p += 2;
            for (; f > 0; f--, p += 9) {
                int type = u1(p + 8);
                if (type == 2) {
                    String name = text(i8(p));
                    boolean loose = owner.equals("java.lang.ref.Reference") && (name.equals("discovered") || name.equals("referent") && !(isSoft && soft));
                    if (!loose && !isCut(owner, name)) {
                        if (n == at.length) {
                            at = Arrays.copyOf(at, n * 2);
                            names = Arrays.copyOf(names, n * 2);
                        }
                        at[n] = offset;
                        names[n++] = owner + "#" + name;
                    }
                }
                offset += WIDTH[type];
            }
        }
        l = new Layout(Arrays.copyOf(at, n), Arrays.copyOf(names, n));
        layouts.put(cls, l);
        return l;
    }

    interface Edge { void to(long id, String name, int index); }

    static void edges(int from, Edge e) {
        long at = offsets[from], p = at + 1;
        switch (u1(at)) {
            case 0x20 -> {
                String owner = className(i8(p));
                e.to(i8(p + 12), "<super>", -1);
                e.to(i8(p + 20), "<loader>", -1);
                e.to(i8(p + 28), "<signers>", -1);
                e.to(i8(p + 36), "<domain>", -1);
                long q = constants(p + 64);
                int n = u2(q);
                q += 2;
                for (; n > 0; n--) {
                    int type = u1(q + 8);
                    if (type == 2 && i8(q + 9) != 0) {
                        String name = text(i8(q));
                        if (!isCut(owner, name)) e.to(i8(q + 9), "static " + name, -1);
                    }
                    q += 9 + WIDTH[type];
                }
            }
            case 0x21 -> {
                long cls = i8(p + 12);
                e.to(cls, "<class>", -1);
                Layout l = layout(cls);
                for (int i = 0; i < l.at.length; i++) e.to(i8(p + 24 + l.at[i]), l.name[i], -1);
            }
            case 0x22 -> {
                int n = i4(p + 12);
                for (int i = 0; i < n; i++) e.to(i8(p + 24 + 8L * i), null, i);
            }
            default -> { }
        }
    }

    static String describe(int n) {
        long at = offsets[n];
        return switch (u1(at)) {
            case 0x20 -> "class " + className(i8(at + 1));
            case 0x21 -> className(i8(at + 13));
            case 0x22 -> className(i8(at + 17)) + " of " + i4(at + 13);
            default -> "numbers, " + i4(at + 13) + " of them";
        } + " @" + Long.toHexString(i8(at + 1));
    }

    static String typeOf(int n) {
        long at = offsets[n];
        return switch (u1(at)) {
            case 0x20 -> "java.lang.Class";
            case 0x21 -> className(i8(at + 13));
            case 0x22 -> className(i8(at + 17));
            default -> new String[]{"", "", "", "", "boolean[]", "char[]", "float[]", "double[]", "byte[]", "short[]", "int[]", "long[]"}[u1(at + 17)];
        };
    }

    static long bytes(int n) { // near enough: a head of 8 bytes (-XX:+UseCompactObjectHeaders, as the pack is set) and references of 4
        long at = offsets[n];
        return switch (u1(at)) {
            case 0x20 -> 96;
            case 0x21 -> {
                Layout l = layout(i8(at + 13));
                yield 7 + 8 + i4(at + 21) - 4L * l.at.length & ~7L;
            }
            case 0x22 -> 7 + 12 + 4L * i4(at + 13) & ~7L;
            default -> 7 + 12 + (long) i4(at + 13) * WIDTH[u1(at + 17)] & ~7L;
        };
    }

    static int[] parent; // -1: not reached, -2 - i: by root i
    static int[] queue;
    static int tail;
    static boolean fresh;

    static void walk() {
        if (fresh) return;
        if (parent == null) {
            parent = new int[count];
            queue = new int[count];
        }
        layouts = new HashMap<>();
        Arrays.fill(parent, -1);
        tail = 0;
        for (int i = 0; i < roots.size(); i++) {
            int n = number(roots.get(i)[1]);
            if (n >= 0 && parent[n] == -1 && !blocked.contains(n)) {
                parent[n] = -2 - i;
                queue[tail++] = n;
            }
        }
        for (int head = 0; head < tail; head++) {
            int from = queue[head];
            edges(from, (id, name, index) -> {
                int n = number(id);
                if (n >= 0 && parent[n] == -1 && (blocked.isEmpty() || !blocked.contains(n))) {
                    parent[n] = from;
                    queue[tail++] = n;
                }
            });
        }
        fresh = true;
    }

    static final Map<Long, String> ROOTS = Map.of(0xFFL, "unknown", 1L, "JNI global", 2L, "JNI local", 3L, "a running method", 4L, "native stack", 5L, "a class of Java itself", 6L, "thread block", 7L, "a lock in use", 8L, "a thread");

    static void path(int n) {
        walk();
        if (parent[n] == -1) {
            System.out.println("  " + describe(n) + ": NOT REACHED, nobody holds it");
            return;
        }
        List<Integer> way = new ArrayList<>();
        int x = n;
        for (; x >= 0; x = parent[x]) way.add(x);
        System.out.println("  root: " + ROOTS.get(roots.get(-2 - x)[0]));
        for (int i = way.size() - 1; i >= 0; i--) {
            int at = way.get(i);
            StringBuilder by = new StringBuilder();
            if (i > 0) edges(at, (id, name, index) -> { if (by.isEmpty() && number(id) == way.get(i(way, at) - 1)) by.append(name == null ? "[" + index + "]" : name.startsWith(typeOf(at) + "#") ? name.substring(name.indexOf('#') + 1) : name); });
            System.out.println("  " + describe(at) + (by.isEmpty() ? "" : "  ." + by));
        }
    }

    static int i(List<Integer> way, int at) { return way.indexOf(at); }

    /** Names that say nothing about who holds: collections, the game itself, the loader's machinery. */
    static final List<String> COMMON = List.of("java.", "jdk.", "sun.", "it.unimi.", "com.google.", "net.minecraft.", "com.mojang.", "net.neoforged.", "cpw.");

    static boolean common(String owner) { return COMMON.stream().anyMatch(owner::startsWith); }

    static void holders(String cls, int most) {
        List<Integer> targets = instances(cls);
        for (int round = 0; round < most; round++) {
            walk();
            int target = -1;
            for (int n : targets) if (parent[n] != -1) { target = n; break; }
            if (target < 0) {
                System.out.println("  nobody else: none is reached any more");
                return;
            }
            List<Integer> way = new ArrayList<>();
            for (int x = target; x >= 0; x = parent[x]) way.add(0, x);
            String[] by = new String[way.size() - 1];
            int from = 0;
            for (int k = 0; k < by.length; k++) {
                int step = k;
                edges(way.get(k), (id, name, index) -> { if (by[step] == null && number(id) == way.get(step + 1)) by[step] = name == null ? "[" + index + "]" : name.startsWith("static ") ? className(i8(offsets[way.get(step)] + 1)) + "#" + name.substring(7) : name; });
                if (u1(offsets[way.get(k)]) == 0x20) from = k;
            }
            String cut = null, fallback = null;
            for (int k = from; k < by.length; k++) {
                int hash = by[k].indexOf('#');
                if (hash < 0) continue;
                if (!by[k].startsWith("java.")) fallback = by[k];
                if (common(by[k].substring(0, hash))) continue;
                cut = by[k];
                break;
            }
            if (cut == null) cut = fallback;
            StringBuilder o = new StringBuilder("  " + targets.indexOf(target) + "  CUT " + cut + "\n      ");
            for (int k = from; k < by.length; k++) o.append(describe(way.get(k)).replaceAll(" @.*", "")).append(" .").append(by[k].substring(by[k].indexOf('#') + 1)).append(" > ");
            System.out.println(o + "it");
            if (cut == null) return;
            cuts.add(cut);
            fresh = false;
        }
    }

    static List<Integer> instances(String cls) {
        List<Integer> out = new ArrayList<>();
        Map<Long, Boolean> hit = new HashMap<>();
        for (int n = 0; n < count; n++) if (u1(offsets[n]) == 0x21 && hit.computeIfAbsent(i8(offsets[n] + 13), c -> className(c).equals(cls))) out.add(n);
        return out;
    }

    static int byId(String hex) {
        int n = number(Long.parseUnsignedLong(hex.replace("@", ""), 16));
        if (n < 0) throw new IllegalArgumentException("no object " + hex);
        return n;
    }

    static java.util.BitSet whole;

    static void lost(int most) {
        walk();
        long all = 0;
        Map<String, long[]> by = new HashMap<>();
        for (int n = 0; n < count; n++) if (whole.get(n) && parent[n] == -1) {
            long s = bytes(n);
            all += s;
            long[] v = by.computeIfAbsent(typeOf(n), k -> new long[2]);
            v[0]++;
            v[1] += s;
        }
        System.out.println("  set free: " + (all >> 20) + " MB");
        by.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1])).limit(most)
            .forEach(v -> System.out.printf("  %7.1f MB %9d  %s%n", v.getValue()[1] / 1048576.0, v.getValue()[0], v.getKey()));
    }

    static String shown(String type) { // arrays by what they hold; one mod's licence asks for silence about its insides
        String t = type.startsWith("[L") ? type.substring(2).replace(";", "[]") : type;
        return !t.startsWith("java.") && t.toLowerCase().contains("stream") ? "(left out)" : t;
    }

    static boolean named(String type) {
        return !type.startsWith("[") && !type.endsWith("[]") && List.of("java.", "jdk.", "sun.", "it.unimi.", "com.google.", "org.apache.").stream().noneMatch(type::startsWith);
    }

    /**
     * What is set free when these objects are blocked can be entered through them only. So the dominators within that set are those of the
     * whole memory, and take one walk over a small part of it (Cooper, Harvey and Kennedy's way, over a depth-first order).
     */
    static void tree(double mb, int depth, List<Integer> from) {
        blocked.addAll(from);
        fresh = false;
        walk();
        int[] index = new int[count];
        int k = 0;
        for (int n = 0; n < count; n++) if (whole.get(n) && parent[n] == -1) index[n] = ++k;
        int size = k + 1; // 0 stands above the objects given
        int[] node = new int[size];
        for (int n = 0; n < count; n++) if (index[n] > 0) node[index[n]] = n;
        int[] start = new int[size + 1];
        int[] deg = new int[1];
        start[1] = from.size();
        for (int i = 1; i < size; i++) {
            deg[0] = 0;
            edges(node[i], (id, name, x) -> { int n = number(id); if (n >= 0 && index[n] > 0) deg[0]++; });
            start[i + 1] = start[i] + deg[0];
        }
        int[] to = new int[start[size]];
        for (int i = 0; i < from.size(); i++) to[i] = index[from.get(i)];
        for (int i = 1; i < size; i++) {
            deg[0] = start[i];
            edges(node[i], (id, name, x) -> { int n = number(id); if (n >= 0 && index[n] > 0) to[deg[0]++] = index[n]; });
        }
        int[] post = new int[size], order = new int[size], stack = new int[size], next = new int[size];
        Arrays.fill(post, -1);
        boolean[] seen = new boolean[size];
        int top = 0, done = 0;
        stack[0] = 0;
        seen[0] = true;
        next[0] = start[0];
        while (top >= 0) {
            int v = stack[top];
            if (next[v] < start[v + 1]) {
                int w = to[next[v]++];
                if (!seen[w]) {
                    seen[w] = true;
                    next[w] = start[w];
                    stack[++top] = w;
                }
            } else {
                post[v] = done;
                order[done++] = v;
                top--;
            }
        }
        int[] before = new int[size + 1];
        for (int i = 0; i < start[size]; i++) before[to[i] + 1]++;
        for (int i = 0; i < size; i++) before[i + 1] += before[i];
        int[] fill = Arrays.copyOf(before, size), pred = new int[start[size]];
        for (int i = 0; i < size; i++) for (int e = start[i]; e < start[i + 1]; e++) pred[fill[to[e]]++] = i;
        int[] idom = new int[size];
        Arrays.fill(idom, -1);
        idom[0] = 0;
        int rounds = 0;
        for (boolean changed = true; changed; rounds++) {
            changed = false;
            for (int o = done - 2; o >= 0; o--) {
                int v = order[o], d = -1;
                for (int e = before[v]; e < before[v + 1]; e++) {
                    int p = pred[e];
                    if (post[p] < 0 || idom[p] < 0) continue;
                    if (d < 0) { d = p; continue; }
                    int x = p, y = d;
                    while (x != y) {
                        while (post[x] < post[y]) x = idom[x];
                        while (post[y] < post[x]) y = idom[y];
                    }
                    d = x;
                }
                if (idom[v] != d) { idom[v] = d; changed = true; }
            }
        }
        long[] held = new long[size];
        for (int i = 1; i < size; i++) held[i] = bytes(node[i]);
        for (int o = 0; o < done - 1; o++) held[idom[order[o]]] += held[order[o]];
        int[] first = new int[size], sibling = new int[size];
        for (int o = 0; o < done - 1; o++) { int v = order[o]; sibling[v] = first[idom[v]]; first[idom[v]] = v; }
        System.out.printf("  set free with them: %.1f MB in %d objects (%d rounds, %d not met)%n", held[0] / 1048576.0, size - 1, rounds, size - done);
        branch(0, "", depth, (long) (mb * 1048576), node, held, first, sibling);
        Map<String, long[]> by = new HashMap<>();
        String[] owner = new String[size];
        owner[0] = "?";
        for (int o = done - 2; o >= 0; o--) {
            int v = order[o];
            String t = typeOf(node[v]);
            owner[v] = named(t) ? shown(t).intern() : owner[idom[v]];
            long[] c = by.computeIfAbsent(owner[v], x -> new long[2]);
            c[0]++;
            c[1] += bytes(node[v]);
        }
        System.out.println("  by the nearest class with a name of its own:");
        by.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1])).limit(40)
            .forEach(v -> System.out.printf("  %7.1f MB %9d  %s%n", v.getValue()[1] / 1048576.0, v.getValue()[0], v.getKey()));
    }

    static String by(int above, int below, int[] node) {
        if (above == 0) return "";
        String[] o = {null};
        edges(node[above], (id, name, x) -> { if (o[0] == null && number(id) == node[below]) o[0] = name == null ? "[" + x + "]" : name.substring(name.indexOf('#') + 1); });
        return o[0] == null ? "~ " : "." + o[0] + " ";
    }

    static void branch(int v, String gap, int depth, long least, int[] node, long[] held, int[] first, int[] sibling) {
        List<Integer> big = new ArrayList<>();
        Map<String, long[]> small = new HashMap<>();
        for (int c = first[v]; c != 0; c = sibling[c]) {
            if (held[c] >= least) { big.add(c); continue; }
            long[] s = small.computeIfAbsent(shown(typeOf(node[c])), x -> new long[2]);
            s[0]++;
            s[1] += held[c];
        }
        big.sort((x, y) -> Long.compare(held[y], held[x]));
        for (int c : big) {
            StringBuilder o = new StringBuilder(by(v, c, node)).append(shown(typeOf(node[c])));
            int at = c;
            for (int steps = 0; steps < 12; steps++) { // one that holds nearly all of it stands on the same line
                int best = 0;
                for (int d = first[at]; d != 0; d = sibling[d]) if (best == 0 || held[d] > held[best]) best = d;
                if (best == 0 || held[best] < held[at] * 0.93) break;
                o.append(" > ").append(by(at, best, node)).append(shown(typeOf(node[best])));
                at = best;
            }
            System.out.printf("  %s%.1f MB  %s%n", gap, held[c] / 1048576.0, o);
            if (depth > 1) branch(at, gap + "    ", depth - 1, least, node, held, first, sibling);
        }
        small.entrySet().stream().filter(e -> e.getValue()[1] >= least).sorted((x, y) -> Long.compare(y.getValue()[1], x.getValue()[1])).limit(5)
            .forEach(e -> System.out.printf("  %s%.1f MB  %d small ones of %s%n", gap, e.getValue()[1] / 1048576.0, e.getValue()[0], e.getKey()));
    }

    static void answer(String line) {
        String[] w = line.split("\\s+");
        switch (w[0]) {
            case "find" -> { walk(); for (int n : instances(w[1])) System.out.println("  " + describe(n) + (parent[n] == -1 ? "  not reached" : "")); }
            case "path" -> path(byId(w[1]));
            case "why" -> { for (int n : instances(w[1])) { path(n); System.out.println(); } }
            case "holders" -> holders(w[1], Integer.parseInt(w[2]));
            case "cut" -> { if (w[1].indexOf('#') < 0) throw new IllegalArgumentException("cut <class>#<field>"); cuts.add(w[1]); layouts.clear(); fresh = false; }
            case "block" -> { for (int i = 1; i < w.length; i++) blocked.add(byId(w[i])); fresh = false; }
            case "back" -> { cuts.clear(); blocked.clear(); layouts.clear(); fresh = false; }
            case "soft" -> { soft = w[1].equals("on"); layouts.clear(); fresh = false; }
            case "in" -> {
                int target = byId(w[1]);
                walk();
                for (int n = 0; n < count; n++) {
                    int from = n;
                    edges(n, (id, name, index) -> { if (number(id) == target) System.out.println("  " + describe(from) + "  ." + (name == null ? "[" + index + "]" : name) + (parent[from] == -1 ? "  not reached" : "")); });
                }
            }
            case "show" -> edges(byId(w[1]), (id, name, index) -> { int n = number(id); if (n >= 0) System.out.println("  ." + (name == null ? "[" + index + "]" : name) + " = " + describe(n)); });
            case "text" -> {
                int s = byId(w[1]);
                edges(s, (id, name, index) -> {
                    if (!"java.lang.String#value".equals(name)) return;
                    long at = offsets[number(id)];
                    byte[] raw = new byte[i4(at + 13)];
                    for (int i = 0; i < raw.length; i++) raw[i] = b(at + 18 + i);
                    System.out.println("  " + new String(raw, StandardCharsets.ISO_8859_1));
                });
            }
            case "lost" -> lost(Integer.parseInt(w[1]));
            case "tree" -> {
                List<Integer> from = new ArrayList<>();
                for (int i = 3; i < w.length; i++) from.add(byId(w[i]));
                tree(Double.parseDouble(w[1]), Integer.parseInt(w[2]), from);
            }
            default -> System.out.println("  unknown question");
        }
    }

    public static void main(String[] a) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(a[0], "r"); FileChannel c = f.getChannel()) {
            size = c.size();
            map = new MappedByteBuffer[(int) ((size - 1) >>> CHUNK) + 1];
            for (int i = 0; i < map.length; i++) { // each part reaches a little into the next, so that no number is torn
                long from = (long) i << CHUNK;
                map[i] = c.map(FileChannel.MapMode.READ_ONLY, from, Math.min(size - from, (1L << CHUNK) + 16));
            }
            read();
            System.out.println(count + " objects, " + classAt.size() + " classes, " + roots.size() + " roots");
            walk();
            whole = new java.util.BitSet(count);
            for (int n = 0; n < count; n++) if (parent[n] != -1) whole.set(n);
            System.out.println("reached: " + tail);
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            for (String line; (line = in.readLine()) != null && !line.equals("quit");) {
                if (line.isBlank() || line.startsWith("#")) continue;
                System.out.println("> " + line);
                try { answer(line.trim()); } catch (RuntimeException e) { System.out.println("  " + e); }
                System.out.println("  .");
            }
        }
    }
}
