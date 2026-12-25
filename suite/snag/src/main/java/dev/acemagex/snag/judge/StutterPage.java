package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Stutter.Row;
import dev.acemagex.snag.judge.Stutter.State;
import dev.acemagex.snag.judge.Stutter.Time;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pace;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The part of the page on late pictures: how many, what held them up, who it was, and when. */
final class StutterPage {

    private static final int ROWS = 15;
    private static final int MINUTES = 12;
    /** What the drawing thread can have done, in the words of the first table. Two kinds of waiting are one thing for a player. */
    static final List<Why[]> KINDS = List.of(new Why[] {Why.WORKING}, new Why[] {Why.LOCK, Why.WAITING}, new Why[] {Why.MEMORY}, new Why[] {Why.STANDSTILL}, new Why[] {Why.CARD},
            new Why[] {Why.OUTSIDE}, new Why[] {Why.DISK}, new Why[] {Why.STARVED}, new Why[] {Why.ON_PURPOSE}, new Why[] {Why.UNKNOWN});

    private final Words words;
    private final Stutter stutter;
    private final int screen;
    private final double minutes;

    StutterPage(final Words words, final Stutter stutter, final int screen) {
        this.words = words;
        this.stutter = stutter;
        this.screen = screen;
        minutes = stutter.whole().seconds() / 60;
    }

    void write(final StringBuilder p) {
        final Time whole = stutter.whole();
        if (whole.pictures() == 0) return;
        p.append("<h2>Late pictures</h2>\n<p>The game drew ").append(Math.round(whole.pictures() / whole.seconds())).append(" pictures a second. <b>").append(rate(whole.late(), minutes))
                .append(" in each minute came late:</b> they took more than twice as long as those before them, and longer than 0.008 seconds. The longer ones are what the eye sees as a stutter.</p>\n");
        screens(p, whole);
        if (whole.late() == 0) return;
        kinds(p);
        rows(p);
        states(p);
        worst(p);
    }

    private void screens(final StringBuilder p, final Time whole) {
        p.append("<p>How often in a minute a screen would have had no new picture to show, so that the old one stayed: ");
        for (int i = 0; i < Pace.SCREENS.length; i++) {
            final boolean mine = Math.abs(screen - Pace.SCREENS[i]) <= 1;
            p.append(i == 0 ? "" : i == Pace.SCREENS.length - 1 ? " and " : ", ").append(mine ? "<b>" : "").append(rate(whole.missed(i), minutes)).append(" times at ").append(Pace.SCREENS[i]).append(" pictures a second").append(mine ? " (your screen)</b>" : "");
        }
        p.append(". <small>With vsync on, or on a screen that follows the game's pace, this count means nothing.</small></p>\n");
    }

    private void kinds(final StringBuilder p) {
        final long all = Math.max(1, stutter.extra());
        final int mine = mine(screen);
        final double missing = stutter.lost(mine);
        p.append("<h3>What held them up</h3>\n<table><tr><th>What the drawing part of the game did in the extra time</th><th class=\"n\">Share of what a screen of ").append(Pace.SCREENS[mine]).append(" shows late</th><th class=\"n\">Share of the extra time</th><th class=\"n\">Late pictures that were mostly this</th></tr>\n");
        KINDS.stream().filter(k -> stutter.of(k) > 0).sorted(Comparator.comparingDouble((Why[] k) -> -stutter.lost(mine, k)).thenComparingLong(k -> -stutter.of(k)))
                .forEach(k -> line(p, Words.kind(k[0]), null, share(stutter.lost(mine, k) - (k[0] == Why.WORKING ? stutter.lostUnseen(mine) : 0), missing), percent(stutter.of(k) - (k[0] == Why.WORKING ? stutter.unseenWork() : 0), all), Integer.toString(stutter.mainly(k))));
        if (stutter.unseenWork() > 0) line(p, "It ran, and nobody saw with what", null, share(stutter.lostUnseen(mine), missing), percent(stutter.unseenWork(), all), "");
        if (stutter.several() > 0) line(p, "Several of these together", null, "", "", Integer.toString(stutter.several()));
        p.append("</table>\n<p>The first share is the one to go by: it counts only the time in which your screen had no new picture to show. A late picture that is over before the screen asks for the next one is never seen.</p>\n<p><b>What Snag doesn't know:</b> what happened in ").append(percent(stutter.of(Why.UNKNOWN), all)).append(" of the extra time. In another ").append(percent(stutter.unseenWork(), all))
                .append(" it knows only that this part of the game ran, and not with what.</p>\n<p class=\"soft\">Of the extra time, ");
        final long parts = Math.max(1, Arrays.stream(Beat.Part.values()).mapToLong(stutter::part).sum());
        p.append(String.join(", ", Arrays.stream(Beat.Part.values()).sorted(Comparator.comparingLong(x -> -stutter.part(x))).map(x -> percent(stutter.part(x), parts) + " fell into " + Words.part(x)).toList())).append(".</p>\n");
    }

    private void rows(final StringBuilder p) {
        final long all = Math.max(1, stutter.extra());
        final List<Row> rows = stutter.rows();
        p.append("<h3>Who it was</h3>\n<table><tr><th>Who, and what it was doing</th><th class=\"n\">Share of the extra time</th><th class=\"n\">In how many late pictures</th></tr>\n");
        for (final Row row : rows.subList(0, Math.min(ROWS, rows.size()))) line(p, words.who(row.key()), row.line(), percent(row.time(), all), Integer.toString(row.pictures()));
        if (rows.size() > ROWS) line(p, rows.size() - ROWS + " others", null, percent(rows.subList(ROWS, rows.size()).stream().mapToLong(Row::time).sum(), all), "");
        p.append("</table>\n<p class=\"soft\">The small words are the place in the code, for whoever wants to look it up. A mod can be at work in a late picture without being the reason: only the share counts.</p>\n");
    }

    private void states(final StringBuilder p) {
        p.append("<h3>When it happened</h3>\n<table><tr><th></th><th class=\"n\">Minutes</th><th class=\"n\">Late pictures a minute</th><th class=\"n\">No new picture at ").append(Pace.SCREENS[mine(screen)]).append(" a second, times a minute</th></tr>\n");
        for (final Map.Entry<State, Time> e : stutter.states().entrySet()) {
            final Time time = e.getValue();
            if (time.seconds() >= 1) line(p, Words.state(e.getKey()), null, number(time.seconds() / 60), rate(time.late(), time.seconds() / 60), rate(time.missed(mine(screen)), time.seconds() / 60));
        }
        p.append("</table>\n");
    }

    private void worst(final StringBuilder p) {
        final List<Time> worst = stutter.worst(MINUTES);
        p.append("<details><summary>The worst minutes</summary>\n<table><tr><th>Minute</th><th class=\"n\">Pictures a second</th><th class=\"n\">Late</th><th class=\"n\">Longest</th></tr>\n");
        for (final Time time : worst) line(p, words.clock(time.clock() / 60_000L * 60_000L).substring(0, 5), null, time.seconds() < 1 ? "" : Long.toString(Math.round(time.pictures() / time.seconds())), Integer.toString(time.late()), Words.number(time.longest()) + " s");
        p.append("</table></details>\n");
    }

    /** Which of the screens is the player's. An unknown one counts as the slowest. */
    static int mine(final int screen) {
        for (int i = 0; i < Pace.SCREENS.length; i++) if (Math.abs(screen - Pace.SCREENS[i]) <= 1) return i;
        return 0;
    }

    private static void line(final StringBuilder p, final String what, final String small, final String... numbers) {
        p.append("<tr><td>").append(Page.safe(what)).append(small == null ? "" : " <small>" + Page.safe(small) + "</small>").append("</td>");
        for (final String number : numbers) p.append("<td class=\"n\">").append(number).append("</td>");
        p.append("</tr>\n");
    }

    static String rate(final int times, final double minutes) {
        return minutes <= 0 ? "0" : number(times / minutes);
    }

    private static String number(final double n) {
        return String.format(Locale.ROOT, n < 10 ? "%.1f" : "%.0f", n);
    }

    private static String share(final double part, final double all) {
        return all <= 0 ? "" : percent(Math.round(1e6 * part), Math.max(1, Math.round(1e6 * all)));
    }

    static String percent(final long part, final long all) {
        final double share = 100.0 * part / all;
        return share > 0 && share < 1 ? "under 1%" : Math.round(share) + "%";
    }
}
