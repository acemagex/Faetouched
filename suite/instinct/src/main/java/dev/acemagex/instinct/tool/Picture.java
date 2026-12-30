package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.core.Expr;
import dev.acemagex.instinct.core.Tree;
import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The tree in plain words, for the author: the trial's {@code picture}, word for word. */
public final class Picture {
    private Picture() {
    }

    private static String plain(final Tree.Door d) {
        final String to = d.pick == null ? d.to : (d.pick.equals("best") ? "whichever scores best of " : "by chance one of ") + String.join(", ", d.targets());
        return to + (d.when != null ? ", when " + Expr.show(d.when) : "");
    }

    public static String of(final Tree tree) {
        final List<String> out = new ArrayList<>();
        out.add(tree.creature + ": " + tree.says);
        out.add("");
        if (tree.area != null) {
            final Map<String, Double> a = tree.area;
            out.add("Never leaves its area: " + Json.number(a.getOrDefault("radius", 0.0)) + " blocks to every side of its home, "
                    + (a.containsKey("under") ? "down to " + Json.number(a.get("under")) + " under the surface" : "but for the top " + Json.number(a.getOrDefault("free", 0.0)) + " of the surface")
                    + ". Who is outside it is nobody to it." + (tree.fresh ? " Comes back at full health and begins anew." : ""));
            out.add("");
        }
        if (!tree.anytime.isEmpty()) {
            out.add("At any time:");
            for (final Tree.Door d : tree.anytime) {
                final List<String> deaf = tree.order.stream().filter(n -> tree.states.get(n).ignores.contains(d.to)).toList();
                out.add("  -> " + plain(d) + (deaf.isEmpty() ? "" : " (not from " + String.join(", ", deaf) + ")"));
            }
            out.add("");
        }
        for (final String n : tree.order) {
            final Tree.State s = tree.states.get(n);
            final String pad = "  ".repeat(n.split("\\.").length - 1);
            final List<String> marks = new ArrayList<>();
            if (s.commits) marks.add("cannot be broken off");
            if (s.most != 0) marks.add("at most " + Json.number(s.most / 20.0) + " s");
            if (s.rest != 0) marks.add("then not again for " + Json.number(s.rest / 20.0) + " s");
            if (s.needs != null) marks.add("only if " + Expr.show(s.needs));
            final String last = n.substring(n.lastIndexOf('.') + 1).toUpperCase(java.util.Locale.ROOT);
            out.add(pad + last + ": " + s.says + (marks.isEmpty() ? "" : " (" + String.join("; ", marks) + ")"));
            if (s.start != null) for (final Tree.Door d : s.start) out.add(pad + "    begins in " + plain(d));
            for (final Tree.Door d : s.go) out.add(pad + "    -> " + plain(d));
            if (s.then != null) for (final Tree.Door d : s.then) out.add(pad + "    done -> " + plain(d));
            if (s.otherwise != null) out.add(pad + "    if it goes wrong -> " + s.otherwise);
        }
        out.add("");
        out.add("Numbers to turn:");
        for (final Map.Entry<String, Json.Obj> e : tree.notes.entrySet()) {
            out.add("  " + e.getKey() + " = " + Expr.say(e.getValue().get("value")) + ": " + e.getValue().get("says"));
        }
        return String.join("\n", out);
    }
}
