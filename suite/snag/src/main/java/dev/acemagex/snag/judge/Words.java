package dev.acemagex.snag.judge;

import dev.acemagex.snag.judge.Diary.Entry;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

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
            case STANDSTILL -> v.mod() == null ? "every part of the game stood still at once, and it was not Java clearing its memory; the cause is unknown"
                    : name(v.mod()) + " had all parts of the game stopped to look at one of them, and they waited until the last had come to a halt";
            case LOCK -> name(v.mod()) + " was " + (v.doing() != null ? v.doing() : at(v) + "waiting for something " + (v.holder() == null ? "another part of the game" : "\"" + v.holder() + "\"") + " held") + holder(v);
            case WAITING -> name(v.mod()) + " was " + (v.doing() != null ? v.doing() : at(v) + "waiting for another part of the game to finish");
            case CARD -> "the game waited for the graphics card; which mod gave it the work is unknown";
            case OUTSIDE -> name(v.mod()) + " was held up in a call to Windows or a library";
            case DISK -> name(v.mod()) + " was " + (v.doing() != null ? v.doing() : at(v) + "reading or writing files");
            case WORKING -> name(v.mod()) + " was " + (v.doing() != null ? v.doing() : v.place() != null ? v.place() : "busy; with what is unknown");
            case STARVED -> held(entry.around()) ? "the game wanted to go on and got no free processor: the whole computer was busy"
                    : "the game wanted to go on and Windows held it up, " + (entry.around().busy() < 0 ? "" : "though processors were still free the second before; ") + "why is unknown";
            case ON_PURPOSE -> "a frame limit made the game wait on purpose";
            case UNKNOWN -> "the cause is unknown" + seen(v);
        };
        return base + around(entry.around(), v.why());
    }

    private static boolean held(final Around around) {
        return around.busy() >= FULL;
    }

    private String holder(final Verdict v) {
        return v.holderMod() == null || v.holderMod().equals(v.mod()) ? "" : ", and " + name(v.holderMod()) + " was at work there";
    }

    /** A short name of the cause for the table on the page: "Create", "Minecraft itself", "Java's memory", "Unknown". */
    String who(final Entry entry) {
        final Verdict v = entry.verdict();
        return switch (v.why()) {
            case MEMORY -> "Java's memory";
            case UNKNOWN -> "Unknown";
            case STANDSTILL -> v.mod() == null ? "Unknown" : name(v.mod());
            case CARD -> "The graphics card";
            case STARVED -> held(entry.around()) ? "No free processor" : "Held up by Windows";
            case ON_PURPOSE -> "A frame limit";
            case LOCK -> name(v.holderMod() == null ? v.mod() : v.holderMod()); // whoever held the lock made the other one wait
            case WAITING, OUTSIDE, DISK, WORKING -> name(v.mod());
        };
    }

    /** What the drawing thread did in the extra time of late pictures, for the first table. */
    static String kind(final Why why) {
        return switch (why) {
            case WORKING -> "The game's own work";
            case DISK -> "Reading or writing files";
            case LOCK, WAITING -> "Waiting for another part of the game";
            case MEMORY -> "Java stopped everything to clear its memory";
            case STANDSTILL -> "Java stopped everything for another reason";
            case CARD -> "The graphics card or its driver";
            case OUTSIDE -> "Held up in a call to Windows or to a library outside Java";
            case STARVED -> "It had work to do and did not run: no free processor, or held up inside Java or Windows";
            case ON_PURPOSE -> "A frame limit";
            case UNKNOWN -> "Unknown";
        };
    }

    /** The same for one line of the second table: "JourneyMap: saving pieces of the map to disk". */
    String who(final Stutter.Key key) {
        final String doing = key.what() == null ? "" : ": " + key.what();
        return switch (key.why()) {
            case WORKING -> key.whose() ? name(key.mod()) + doing : "It ran, and nobody saw with what: Snag had not looked yet";
            case DISK -> name(key.mod()) + (key.what() == null ? ": reading or writing files" : doing);
            case LOCK -> name(key.mod()) + ", held up at a lock" + doing;
            case OUTSIDE -> name(key.mod()) + ", held up in a call to Windows or to a library outside Java" + doing;
            case WAITING -> name(key.mod()) + (key.what() == null ? ": waiting for another part of the game" : doing);
            case CARD -> "The graphics card or its driver, called by " + name(key.mod()) + doing;
            case STANDSTILL -> key.whose() ? name(key.mod()) + ": having all parts of the game stopped to look at one of them" : kind(key.why());
            case MEMORY, STARVED, ON_PURPOSE, UNKNOWN -> kind(key.why());
        };
    }

    /**
     * What makes the stutter the player sees, for one line in the chat: the kind that costs their screen most, then who stood out in it. When no
     * late picture was long enough to be seen, the kind that took most of the extra time.
     */
    public String most(final Stutter stutter, final int screen) {
        final int mine = StutterPage.mine(screen);
        final double missing = stutter.lost(mine);
        final boolean seen = missing > 0;
        final ToDoubleFunction<Why[]> weight = k -> seen ? stutter.lost(mine, k) / missing : (double) stutter.of(k) / Math.max(1, stutter.extra());
        final Why[] kind = StutterPage.KINDS.stream().max(Comparator.comparingDouble(weight)).orElseThrow();
        if (weight.applyAsDouble(kind) == 0) return "nothing";
        final String text = kind(kind[0]) + " (" + Math.round(100 * weight.applyAsDouble(kind)) + "%)";
        return stutter.rows().stream().filter(r -> r.key().whose() && List.of(kind).contains(r.key().why())).findFirst().map(r -> text + ", above all " + who(r.key())).orElse(text);
    }

    static String part(final Beat.Part part) {
        return switch (part) {
            case BETWEEN -> "handing pictures over and small tasks between two pictures";
            case MOVING -> "moving things along on your side, which the game does 20 times a second";
            case DRAWING -> "drawing";
        };
    }

    static String state(final Stutter.State state) {
        return switch (state) {
            case ARRIVED -> "In the first ten seconds after you came into a world";
            case MENU -> "With a menu open";
            case NEW_LAND -> "While new land was being made";
            case LAND -> "While land was loading";
            case OTHERWISE -> "Otherwise";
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
        if (around.newLand() >= Stutter.MUCH) return ", while new land was being made";
        if (around.land() >= Stutter.MUCH) return ", while land was loading";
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
