package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Diary.Entry;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The page on disk: one HTML file that needs nothing else, not even the internet. */
public final class Page {

    private static final int DEEPEST = 60;
    private static final int EVIDENCE = 200;
    private static final String STYLE = """
            body{background:#16181c;color:#e4e2dc;font:16px/1.55 system-ui,"Segoe UI",sans-serif;max-width:62rem;margin:2rem auto;padding:0 1.2rem}
            h1{font-size:1.6rem;margin:0 0 .3rem}h2{font-size:1.15rem;margin:2.2rem 0 .6rem}h3{font-size:1rem;margin:1.4rem 0 .4rem}
            p.soft,td.soft,summary,li.soft{color:#a19f98}
            table{border-collapse:collapse;width:100%}th{text-align:left;font-weight:600;color:#a19f98}
            th,td{padding:.35rem .8rem .35rem 0;border-bottom:1px solid #2b2e35;vertical-align:top}td.n,th.n{text-align:right;font-variant-numeric:tabular-nums}
            .hitch{border-left:3px solid #4b5160;padding:.15rem 0 .15rem .8rem;margin:.7rem 0}.hitch.long{border-color:#d08b4c}.hitch.world{border-color:#5c7fa8}
            details{font-size:.85rem}pre{overflow-x:auto;background:#101215;padding:.7rem;font-size:.78rem;line-height:1.4}""";

    private final Words words;

    public Page(final Words words) {
        this.words = words;
    }

    private static final class Sum {
        int times;
        long total;
        long longest;
    }

    /**
     * @param screen how many pictures a second the player's screen shows, or 0 when not known
     * @param costs  the newest first
     */
    public String write(final Diary diary, final Stutter stutter, final int screen, final List<Costs.Table> costs, final long now) {
        final List<Entry> entries = diary.entries();
        final int picture = diary.hitches(Beat.Kind.PICTURE);
        final int world = diary.hitches(Beat.Kind.WORLD);
        final double minutes = Math.max(0.1, (now - diary.started()) / 60_000.0);
        final StringBuilder p = new StringBuilder("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>Snag: what made the game stutter</title><style>\n").append(STYLE).append("\n</style></head><body>\n<h1>What made the game stutter</h1>\n");
        p.append("<p>From ").append(words.clock(diary.started())).append(" to ").append(words.clock(now)).append(", ").append(whole(minutes)).append(" minutes: ");
        if (picture + world + stutter.whole().late() == 0) p.append("<b>no hitch at all.</b>");
        else p.append("<b>").append(stutter.whole().late()).append(" pictures came late</b>, the picture stood still ").append(times(picture)).append(", and the world behind it ").append(times(world)).append(".");
        p.append("</p>\n");
        for (final Diary.Note note : diary.notes()) p.append("<p><b>At ").append(words.clock(note.at())).append(" ").append(safe(note.text())).append("</b></p>\n");
        new StutterPage(words, stutter, screen).write(p);
        if (!entries.isEmpty()) {
            p.append("<h2>When the game stood still</h2>\n<p class=\"soft\">The picture stood still means that one picture took longer than 0.05 seconds and three times longer than usual. The world stood still means that creatures and machines stopped for longer than 0.1 seconds, which can happen while the picture goes on.</p>\n");
            causes(p, entries);
            p.append("<h3>One after the other</h3>\n");
            final long tooMany = entries.stream().map(Entry::longest).sorted(Comparator.reverseOrder()).skip(EVIDENCE).findFirst().orElse(-1L);
            for (final Entry entry : entries) hitch(p, entry, entry.longest() > tooMany);
            if (entries.size() > EVIDENCE) p.append("<p class=\"soft\">The evidence stands only with the ").append(EVIDENCE).append(" longest.</p>\n");
        }
        if (!costs.isEmpty()) costs(p, costs);
        limits(p, diary, stutter);
        return p.append("</body></html>\n").toString();
    }

    private void causes(final StringBuilder p, final List<Entry> entries) {
        final Map<String, Sum> sums = new LinkedHashMap<>();
        for (final Entry entry : entries) {
            final Sum sum = sums.computeIfAbsent(words.who(entry), k -> new Sum());
            sum.times += entry.times();
            sum.total += entry.total();
            sum.longest = Math.max(sum.longest, entry.longest());
        }
        p.append("<table><tr><th>Cause</th><th class=\"n\">Times</th><th class=\"n\">Together</th><th class=\"n\">Longest</th></tr>\n");
        sums.entrySet().stream().sorted(Comparator.comparingLong(e -> -e.getValue().total)).forEach(e -> p.append("<tr><td>").append(safe(e.getKey())).append("</td><td class=\"n\">").append(e.getValue().times)
                .append("</td><td class=\"n\">").append(Words.number(e.getValue().total)).append(" s</td><td class=\"n\">").append(Words.number(e.getValue().longest)).append(" s</td></tr>\n"));
        p.append("</table>\n");
        final long all = entries.stream().mapToLong(Entry::total).sum();
        final long stopped = entries.stream().mapToLong(Entry::stopped).sum();
        if (stopped > 0 && 10 * stopped >= all) p.append("<p>For ").append(100 * stopped / all).append("% of the time in these hitches Java had stopped all parts of the game at once, to clear its memory or because a profiler asked. That comes on top of the causes above. On a full computer such a stop lasts long: all wait until the last part has got a processor and come to a halt.</p>\n");
    }

    private void hitch(final StringBuilder p, final Entry entry, final boolean evidence) {
        p.append("<div class=\"hitch").append(entry.kind() == Beat.Kind.WORLD ? " world" : entry.longest() >= 250_000_000L ? " long" : "").append("\">").append(safe(words.line(entry)));
        final Verdict v = entry.verdict();
        final Look look = entry.example();
        if (look != null && evidence) {
            p.append("<details><summary>").append(evidence(v)).append("</summary><pre>");
            stack(p, "What the game was doing in the middle of it (" + look.state() + ")", look.stack());
            if (look.holder() != null) stack(p, "\nWhat \"" + look.holder().thread() + "\", which held it up, was doing (" + (look.holder().state() == null ? "gone" : look.holder().state()) + ")", look.holder().stack());
            p.append("</pre></details>");
        }
        if (v.why() != Why.MEMORY && 10 * entry.stopped() >= entry.total()) p.append("<p class=\"soft\">In it Java stopped all parts of the game ").append(times((int) entry.stops())).append(", together for ").append(Words.seconds(entry.stopped())).append(".</p>");
        p.append("</div>\n");
    }

    private static String evidence(final Verdict v) {
        return switch (v.why()) {
            case MEMORY, STANDSTILL -> "Evidence";
            case UNKNOWN -> "Snag looked " + times(v.looks()) + "; no cause showed often enough";
            default -> "Snag looked " + times(v.looks()) + "; " + v.shows() + "% of the time it looked at shows this";
        };
    }

    private static void stack(final StringBuilder p, final String title, final StackTraceElement[] stack) {
        p.append(safe(title)).append('\n');
        for (int i = 0; i < Math.min(DEEPEST, stack.length); i++) {
            final StackTraceElement line = stack[i];
            p.append("  ").append(safe((line.getModuleName() == null ? "" : line.getModuleName() + "/") + line.getClassName() + "." + line.getMethodName() + ":" + line.getLineNumber())).append('\n');
        }
        if (stack.length > DEEPEST) p.append("  and ").append(stack.length - DEEPEST).append(" more\n");
    }

    private void costs(final StringBuilder p, final List<Costs.Table> tables) {
        p.append("<h2>What each mod costs</h2>\n");
        table(p, tables.getFirst());
        for (final Costs.Table older : tables.subList(1, tables.size())) {
            p.append("<details><summary>").append(title(older)).append(": ").append(ms(older.frame())).append(" ms a frame, ").append(ms(older.tick())).append(" ms a tick</summary>\n");
            table(p, older);
            p.append("</details>\n");
        }
    }

    private String title(final Costs.Table t) {
        return "At " + words.clock(t.at()) + (t.place() == null ? "" : ", " + safe(t.place()));
    }

    private void table(final StringBuilder p, final Costs.Table t) {
        p.append("<h3>").append(title(t)).append("</h3>\n<p class=\"soft\">Taken over ").append(whole(t.seconds())).append(" seconds, ").append(t.looks())
                .append(" looks. Without waits for a frame limit and the graphics card, a frame took ").append(ms(t.frame())).append(" ms, a tick of the world ").append(ms(t.tick())).append(" ms.").append(stops(t)).append("</p>\n<table><tr><th>Mod</th><th class=\"n\">ms in each frame</th><th class=\"n\">ms in each tick</th><th>Seen most often in</th></tr>\n");
        for (final Costs.Row row : t.rows()) {
            p.append("<tr><td>").append(safe(words.name(row.mod()))).append("</td><td class=\"n\">").append(cost(row.frame(), t.frameStep())).append("</td><td class=\"n\">").append(cost(row.tick(), t.tickStep())).append("</td><td class=\"soft\">").append(row.place() == null ? "" : safe(row.place()) + " (" + row.share() + "%)").append("</td></tr>\n");
        }
        p.append("</table>\n<p>What this table can't say:</p><ul>\n")
                .append("<li class=\"soft\">It holds only for what happened in those seconds. Elsewhere, or with another machine running, it looks different.</li>\n")
                .append("<li class=\"soft\">The figures are estimates from many short looks. Below ").append(ms(t.frameStep())).append(" ms a frame and ").append(ms(t.tickStep())).append(" ms a tick they mean \"very little\", not a number.</li>\n")
                .append("<li class=\"soft\">Work counts for the mod whose code is nearest to it. What a mod makes Minecraft do later, such as drawing many more creatures, counts for Minecraft.</li>\n")
                .append("<li class=\"soft\">Java shows what a thread does only at certain points of its code. Very short work between two of them counts for its neighbour.</li>\n")
                .append("<li class=\"soft\">A mod that makes another part faster shows its own cost and not what it saves.</li>\n")
                .append("<li class=\"soft\">The graphics card's work isn't in it.</li>\n")
                .append("<li class=\"soft\">The last column is for whoever wants to look the place up in the code. It is where Java could show the mod at work, and the dear part can lie right beside it.</li></ul>\n");
        if (t.helpers().isEmpty()) return;
        p.append("<h3>Work beside the game</h3>\n<p class=\"soft\">Threads that run next to the picture and the world. They cost frames only when the processors run out: this computer has ").append(t.processors()).append(".</p>\n<table><tr><th>Threads named</th><th class=\"n\">Processors used</th></tr>\n");
        for (final Costs.Helper helper : t.helpers()) p.append("<tr><td>").append(safe(helper.name())).append("</td><td class=\"n\">").append(String.format(Locale.ROOT, "%.2f", helper.processors())).append("</td></tr>\n");
        p.append("</table>\n");
    }

    private String stops(final Costs.Table t) {
        if (t.stopped() < 0) return "";
        return " Java stopped all parts of the game " + whole(t.stops()) + " times a second, together for " + whole(100 * t.stopped()) + "% of the time" + (t.asker() == null ? "" : "; " + safe(words.name(t.asker())) + " asks for most of these stops, to see what the game is doing") + ". That time is in all figures below, shared out evenly.";
    }

    private static void limits(final StringBuilder p, final Diary diary, final Stutter stutter) {
        p.append("<h2>How far to trust this</h2>\n<ul>\n<li>For a time in which the game stood still, Snag names a mod only when most looks show the same one. When they don't, it says \"unknown\". In late pictures a name stands only for the time in which a look saw it.</li>\n")
                .append("<li>The mod that is named was at work or waiting at that moment. Sometimes it waits for something another mod keeps busy.</li>\n")
                .append("<li>The start of a hitch is never seen: Snag begins to look when a picture has taken a quarter longer than usual, and at least 0.004 seconds, or a tick of the world 0.06.</li>\n")
                .append("<li>Snag knows when a picture was handed to the graphics card, not when the screen showed it. What the card does after that isn't in here.</li>\n");
        if (stutter.leftOut() > 0) p.append("<li class=\"soft\">Not counted: ").append(stutter.leftOut()).append(" late pictures behind a loading screen or while another window was in front.</li>\n");
        if (diary.whileLoading() > 0) p.append("<li class=\"soft\">Not listed: ").append(diary.whileLoading()).append(" long waits behind a loading screen.</li>\n");
        if (diary.onPurpose() > 0) p.append("<li class=\"soft\">Not listed: ").append(diary.onPurpose()).append(" frames that a frame limit made long on purpose.</li>\n");
        if (diary.dropped() > 0) p.append("<li class=\"soft\">Not listed: the last ").append(diary.dropped()).append(" hitches, since the list was full.</li>\n");
        p.append("</ul>\n");
    }

    private static String cost(final double ms, final double step) {
        return ms == 0 ? "0" : ms < step ? "very little" : ms(ms);
    }

    private static String ms(final double ms) {
        return String.format(Locale.ROOT, ms < 1 ? "%.2f" : "%.1f", ms);
    }

    private static String whole(final double n) {
        return String.format(Locale.ROOT, n < 10 ? "%.1f" : "%.0f", n);
    }

    private static String times(final int n) {
        return n == 0 ? "never" : n == 1 ? "once" : n + " times";
    }

    static String safe(final String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
