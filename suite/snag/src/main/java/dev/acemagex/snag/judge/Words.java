package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Diary.Entry;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Says a hitch in plain words. English only: the words are made of many pieces that do not translate one by one. */
public final class Words {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);
    /** From this share on nearly every processor of the computer is taken. */
    private static final double FULL = 0.85;

    private final Names names;
    private final ZoneId zone;

    public Words(final Names names, final ZoneId zone) {
        this.names = names;
        this.zone = zone;
    }

    /** "At 21:43:10 the game stood still for 0.3 seconds: Create was preparing models of moving parts." */
    public String line(final Entry entry) {
        return when(entry) + ": " + cause(entry) + ".";
    }

    String when(final Entry entry) {
        final String what = entry.kind() == Beat.Kind.PICTURE ? "the game stood still" : "the world stood still behind the picture";
        if (entry.times() == 1) return "At " + clock(entry.first()) + " " + what + " for " + seconds(entry.longest());
        final String span = seconds(entry.shortest()).equals(seconds(entry.longest())) ? seconds(entry.longest()) + " each" : number(entry.shortest()) + " to " + seconds(entry.longest()) + " each";
        return "Between " + clock(entry.first()) + " and " + clock(entry.last()) + " " + what + " " + entry.times() + " times, " + span;
    }

    String cause(final Entry entry) {
        final Verdict v = entry.verdict();
        final String base = switch (v.why()) {
            case MEMORY -> "Java stopped everything to clear its memory";
            case STANDSTILL -> "every part of the game stood still at once, and it was not Java clearing its memory; the cause is unknown";
            case LOCK -> who(v) + " was " + (v.doing() != null ? v.doing() : at(v) + "waiting for something " + (v.holder() == null ? "another part of the game" : "\"" + v.holder() + "\"") + " held");
            case WAITING -> who(v) + " was " + (v.doing() != null ? v.doing() : at(v) + "waiting for another part of the game to finish");
            case CARD -> "the game waited for the graphics card; which mod gave it the work is unknown";
            case DISK -> who(v) + " was " + (v.doing() != null ? v.doing() : at(v) + "reading or writing files");
            case WORKING -> who(v) + " was " + (v.doing() != null ? v.doing() : v.place() != null ? v.place() : "busy; with what is unknown");
            case STARVED -> "the game wanted to go on and got no free processor" + (entry.around().busy() >= FULL ? ": the whole computer was busy" : "");
            case ON_PURPOSE -> "a frame limit made the game wait on purpose";
            case UNKNOWN -> "the cause is unknown" + seen(v);
        };
        return base + around(entry.around(), v.why());
    }

    /** A short name of the cause for the table on the page: "Create", "Minecraft itself", "Java's memory", "unknown". */
    String who(final Verdict v) {
        return switch (v.why()) {
            case MEMORY -> "Java's memory";
            case STANDSTILL, UNKNOWN -> "Unknown";
            case CARD -> "The graphics card";
            case STARVED -> "No free processor";
            case ON_PURPOSE -> "A frame limit";
            case LOCK, WAITING, DISK, WORKING -> name(v.mod());
        };
    }

    public String name(final String mod) {
        if (mod == null) return "Minecraft itself";
        final String by = names.broughtBy(mod);
        return names.nameOf(mod) + (by == null ? "" : " (part of " + names.nameOf(by) + ")");
    }

    private static String at(final Verdict v) {
        return v.place() == null ? "" : v.place() + " and ";
    }

    private String seen(final Verdict v) {
        if (v.looks() == 0) return "; it was over before Snag could look";
        if (v.looks() < Judge.ENOUGH || v.seen().isEmpty()) return "; it was too short to look often enough";
        final StringBuilder text = new StringBuilder("; seen at work were ");
        for (int i = 0; i < v.seen().size(); i++) {
            if (i > 0) text.append(i == v.seen().size() - 1 ? " and " : ", ");
            text.append(name(v.seen().get(i).who())).append(" (").append(v.seen().get(i).percent()).append("%)");
        }
        return v.seen().size() == 1 ? "; most of it was not seen, the rest was " + name(v.seen().getFirst().who()) : text.toString();
    }

    private static String around(final Around around, final Why why) {
        if (around.arrived() != null) return ", just after you came into " + around.arrived();
        if (around.newLand() >= 20) return ", while new land was being made";
        if (around.land() >= 20) return ", while land was loading";
        if (around.menu()) return ", with a menu open";
        if (why != Why.STARVED && around.busy() >= FULL) return ", while the whole computer was busy";
        return "";
    }

    String clock(final long millis) {
        return CLOCK.format(Instant.ofEpochMilli(millis).atZone(zone));
    }

    static String number(final long nanos) {
        final double s = nanos / 1e9;
        return s < 0.095 ? String.format(Locale.ROOT, "%.2f", s) : s < 10 ? String.format(Locale.ROOT, "%.1f", s) : String.format(Locale.ROOT, "%.0f", s);
    }

    static String seconds(final long nanos) {
        final String n = number(nanos);
        return n + (n.equals("1.0") ? " second" : " seconds");
    }
}
