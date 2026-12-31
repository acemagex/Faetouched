package lobbydoor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the drawing thread does while a picture is late: its stack every 20 ms, and afterwards one tree of them in stalls.txt. */
final class Late {
    private static final long LATE = 60_000_000L;
    private static final double SHOWN = 0.12;
    private static final List<StackTraceElement[]> seen = Collections.synchronizedList(new ArrayList<>());
    private static volatile long pictureAt;
    private static volatile boolean looking;

    private Late() {}

    static void watch(Thread drawing) {
        Thread t = new Thread(() -> {
            while (true) {
                try { Thread.sleep(20); } catch (InterruptedException e) { return; }
                if (looking && System.nanoTime() - pictureAt > LATE) seen.add(drawing.getStackTrace());
            }
        }, "lobbydoor late pictures");
        t.setDaemon(true);
        t.start();
    }

    /** A picture is done. The stacks since the one before are written down if that took long. */
    static void picture(long now, boolean look, String title) {
        List<StackTraceElement[]> all;
        synchronized (seen) { all = new ArrayList<>(seen); seen.clear(); }
        if (looking && now - pictureAt > 100_000_000L && !all.isEmpty()) write(title + ": " + (now - pictureAt) / 1_000_000 + " ms, " + all.size() + " looks", all);
        looking = look;
        pictureAt = System.nanoTime();
    }

    private static final class Node {
        int n;
        final Map<String, Node> under = new LinkedHashMap<>();
    }

    private static void write(String title, List<StackTraceElement[]> all) {
        Node root = new Node();
        for (StackTraceElement[] s : all) {
            Node at = root;
            for (int i = s.length - 1; i >= 0; i--) {
                at = at.under.computeIfAbsent(s[i].getClassName() + "." + s[i].getMethodName(), k -> new Node());
                at.n++;
            }
        }
        List<String> o = new ArrayList<>(List.of("== " + title));
        tree(root, 0, all.size(), o);
        try { Files.write(Path.of("lobbydoor", "stalls.txt"), o, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException e) { throw new IllegalStateException(e); }
    }

    /** A row of calls that no other call branches off is one line: its first and its last. */
    private static void tree(Node at, int depth, int all, List<String> o) {
        for (var e : at.under.entrySet()) {
            Node n = e.getValue();
            if (n.n < SHOWN * all) continue;
            String first = e.getKey(), last = first;
            while (n.under.size() == 1 && n.under.values().iterator().next().n == n.n) {
                var only = n.under.entrySet().iterator().next();
                last = only.getKey();
                n = only.getValue();
            }
            o.add("  ".repeat(depth) + Math.round(100.0 * n.n / all) + "% " + first + (last.equals(first) ? "" : " ... " + last));
            tree(n, depth + 1, all, o);
        }
    }
}
