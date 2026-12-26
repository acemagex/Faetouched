package dev.acemagex.instinct.core.group;

import dev.acemagex.instinct.core.Checker;
import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * A group file as read and checked (docs/data-formats.md, "A group"): who hunts together, what each attack weighs, the
 * times between blows, and the parts of those who do not strike. A file with a fault gives no group, as with a tree.
 */
public final class Group {
    /** The openings there are, each a thing the prey does that a member may see. */
    public static final List<String> OPENINGS = List.of("turned_away", "healing", "swinging", "shield_elsewhere");
    /** The parts a file may give a number of; whoever is left over circles. */
    public static final List<String> PARTS = List.of("cut_off", "drive", "behind", "feint");
    /** The calls there are. An attack has a sound of its own. */
    public static final List<String> CALLS = List.of("hunt", "answer", "cut_off", "feint", "lost");
    /** An attack's weight that fills any room, and needs it empty. */
    public static final double ALL = Double.POSITIVE_INFINITY;

    private static final List<String> TOP = List.of("format", "says", "leads", "together", "members", "room", "between", "pause", "begin_within", "openings", "places", "parts", "keep_part", "disorder", "calls");
    private static final Pattern ID = Pattern.compile("^[a-z0-9_.-]+:[a-z0-9_./-]+$");
    private static final Pattern NAME = Pattern.compile("^[a-z][a-z0-9_]*$");

    /** One attack: its weight, the ticks from its start to its blow, points on top of its openings, and its sound. */
    public record Attack(double weight, int blowAt, double points, String sound) {
    }

    /** Numbers from a least to a most, both included. */
    public record Span(int least, int most) {
        /** One of them, by a draw from 0 up to 1. */
        int at(final double draw) {
            return least + (int) Math.floor(draw * (most - least + 1));
        }
    }

    /** What a check gives: the group, null when there is a fault, and its faults. */
    public record Result(Group group, List<String> errors) {
    }

    String leads;
    double together;
    double heard = 16;
    final Map<String, Map<String, Attack>> members = new LinkedHashMap<>();
    double room;
    double roomAngry;
    double angryBelow;
    int between;
    Span pause;
    int beginWithin;
    final Map<String, Double> openings = new LinkedHashMap<>();
    double placesOff;
    double outerOff;
    final Map<String, Integer> most = new LinkedHashMap<>();
    double cutOffAhead;
    double cutOffFaster;
    double feintOff;
    int keepPart;
    int scatter;
    double scatterOff;
    Span answers;
    final Map<String, String> calls = new LinkedHashMap<>();

    private Group() {
    }

    /** The kind of creature that leads, or null: then the first to join does. */
    public String leads() {
        return leads;
    }

    /** Blocks from the leader within which one joins it. */
    public double together() {
        return together;
    }

    /** Blocks at which its calls can still be heard. */
    public double heard() {
        return heard;
    }

    /** The kinds of creature that may belong to it. */
    public Collection<String> kinds() {
        return List.copyOf(members.keySet());
    }

    /** An attack of a kind of creature, or null where the file names none. */
    public Attack attack(final String kind, final String name) {
        final Map<String, Attack> of = members.get(kind);
        return of == null ? null : of.get(name);
    }

    /** What the openings a member sees are worth together. */
    public double points(final Collection<String> seen) {
        double sum = 0;
        for (final String o : seen) sum += openings.getOrDefault(o, 0.0);
        return sum;
    }

    /** Checks a group file's text. {@code beside} reads a file it names (a body), or returns null when there is none. */
    public static Result check(final String text, final Function<String, String> beside) {
        return new Run(beside).go(text);
    }

    private static final class Run {
        final Function<String, String> beside;
        final List<String> errors = new ArrayList<>();
        final Group g = new Group();
        /** What stands for an object that is not there: that is one fault, and what it would hold is none. */
        final Json.Obj gone = new Json.Obj();

        Run(final Function<String, String> beside) {
            this.beside = beside;
        }

        void err(final String where, final String what) {
            errors.add(where + ": " + what);
        }

        /** The object at a key: empty, with a fault, when it is something else or not there. Its keys are held to the list. */
        Json.Obj obj(final Json.Obj in, final String key, final String where, final List<String> allowed) {
            if (in == gone) return gone;
            if (!(in.get(key) instanceof Json.Obj o)) {
                err(where, in.containsKey(key) ? "must be an object" : "is missing");
                return gone;
            }
            keys(o, where, allowed);
            return o;
        }

        void keys(final Json.Obj o, final String where, final List<String> allowed) {
            if (allowed == null) return;
            for (final String k : o.keySet()) if (!allowed.contains(k)) err(where, "there is no \"" + k + "\" here" + Checker.near(k, allowed));
        }

        /** The number at a key; not a number, with a fault, when it is none within the bounds, so that nothing is said of it again. */
        double number(final Json.Obj in, final String key, final String where, final double least, final double most) {
            if (in == gone) return Double.NaN;
            final String place = where.isEmpty() ? key : where + "." + key;
            if (in.get(key) instanceof Double d && d >= least && d <= most) return d;
            err(place, (in.containsKey(key) ? "must be a number" : "is missing: a number") + " from " + Json.number(least) + " to " + Json.number(most));
            return Double.NaN;
        }

        int whole(final Json.Obj in, final String key, final String where, final int least, final int most) {
            final double d = number(in, key, where, least, most);
            if (!Double.isNaN(d) && d != Math.rint(d)) err(where.isEmpty() ? key : where + "." + key, "must be a whole number");
            return (int) d;
        }

        Span span(final Json.Obj in, final String key, final String where) {
            final String place = where.isEmpty() ? key : where + "." + key;
            if (in.get(key) instanceof List<?> l && l.size() == 2 && l.get(0) instanceof Double a && l.get(1) instanceof Double b
                    && a >= 0 && b >= a && b <= 12000 && a == Math.rint(a) && b == Math.rint(b)) return new Span(a.intValue(), b.intValue());
            err(place, "must be [least, most], two whole numbers of ticks, 12000 at most");
            return null;
        }

        String id(final Object v, final String where) {
            if (v instanceof String s && ID.matcher(s).matches()) return s;
            err(where, "must be an ID, namespace:name");
            return "";
        }

        Result go(final String text) {
            final Json.Read read;
            try {
                read = Json.read(text);
            } catch (final Json.Bad ex) {
                return new Result(null, List.of("the file: not JSON: " + ex.getMessage()));
            }
            for (final String[] t : read.twice()) err(t[0], "\"" + t[1] + "\" is written twice; the second would silently replace the first");
            if (!(read.value() instanceof Json.Obj raw)) return new Result(null, List.of("the file: must be an object: { \"format\": 1, ... }"));
            keys(raw, "the file", TOP);
            if (!Double.valueOf(1).equals(raw.get("format"))) err("format", "must be 1");
            if (!(raw.get("says") instanceof String s) || s.isEmpty()) err("says", "is missing: one line in plain words");
            g.together = number(raw, "together", "", 1, 128);
            members(raw);
            times(raw);
            parts(raw);
            calls(raw);
            return new Result(errors.isEmpty() ? g : null, List.copyOf(errors));
        }

        void members(final Json.Obj raw) {
            final Json.Obj all = obj(raw, "members", "members", null);
            if (raw.get("members") instanceof Json.Obj && all.isEmpty()) err("members", "needs one at least");
            for (final Map.Entry<String, Object> e : all.entrySet()) {
                final String where = "members." + e.getKey();
                id(e.getKey(), where);
                final Json.Obj m = obj(all, e.getKey(), where, List.of("body", "attacks"));
                final Json.Obj clips = clips(m, where);
                final Map<String, Attack> attacks = new LinkedHashMap<>();
                final Json.Obj list = obj(m, "attacks", where + ".attacks", null);
                for (final String n : list.keySet()) {
                    if (!NAME.matcher(n).matches()) err(where + ".attacks." + n, "a name is lower-case letters, digits and _");
                    attacks.put(n, attack(list, n, where + ".attacks." + n, clips));
                }
                g.members.put(e.getKey(), attacks);
            }
            if (raw.containsKey("leads")) {
                g.leads = id(raw.get("leads"), "leads");
                if (!g.leads.isEmpty() && !g.members.containsKey(g.leads)) err("leads", "\"" + g.leads + "\" is not among the members" + Checker.near(g.leads, g.members.keySet()));
            }
        }

        /** The clips of a member's body file; null, with a fault, when it cannot be read. */
        Json.Obj clips(final Json.Obj m, final String where) {
            if (m == gone) return null;
            if (!(m.get("body") instanceof String name)) {
                err(where + ".body", "is missing: the body file that has the clips of its attacks");
                return null;
            }
            final String t = beside.apply(name);
            try {
                if (t != null && Json.parse(t) instanceof Json.Obj b && b.get("clips") instanceof Json.Obj c) return c;
                err(where + ".body", t == null ? "there is no " + name + " beside it" : name + " has no clips");
            } catch (final Json.Bad ex) {
                err(where + ".body", "cannot read " + name + ": " + ex.getMessage());
            }
            return null;
        }

        Attack attack(final Json.Obj list, final String n, final String where, final Json.Obj clips) {
            final Json.Obj a = obj(list, n, where, List.of("weight", "clip", "at", "points", "sound"));
            final double weight = "all".equals(a.get("weight")) ? ALL : number(a, "weight", where, 0.1, 1000);
            final double points = a.containsKey("points") ? number(a, "points", where, -1000, 1000) : 0;
            final String sound = a.containsKey("sound") ? id(a.get("sound"), where + ".sound") : null;
            int blow = 0;
            if (a == gone) return new Attack(weight, blow, points, sound);
            if (!(a.get("clip") instanceof String clip) || !(a.get("at") instanceof String mark)) {
                err(where, "needs \"clip\" and \"at\": the clip it plays, and the mark in it where the blow falls");
            } else if (clips == null || !(clips.get(clip) instanceof Json.Obj c)) {
                if (clips != null) err(where + ".clip", "the body has no clip \"" + clip + "\"" + (clips.isEmpty() ? "" : Checker.near(clip, clips.keySet())));
            } else {
                final Json.Obj marks = c.get("marks") instanceof Json.Obj k ? k : new Json.Obj();
                if (marks.get(mark) instanceof Double d) {
                    if (d >= 0 && d == Math.rint(d) && c.get("ticks") instanceof Double ticks && d <= ticks && d <= 1200) blow = d.intValue();
                    else err(where + ".at", "the mark \"" + mark + "\" of \"" + clip + "\" must be a whole tick within the clip, 1200 at most");
                } else err(where + ".at", "the clip \"" + clip + "\" has no mark \"" + mark + "\"" + (marks.isEmpty() ? "" : Checker.near(mark, marks.keySet())));
            }
            return new Attack(weight, blow, points, sound);
        }

        void times(final Json.Obj raw) {
            final Json.Obj room = obj(raw, "room", "room", List.of("calm", "angry", "angry_below"));
            g.room = number(room, "calm", "room", 0.1, 1000);
            g.roomAngry = room.containsKey("angry") ? number(room, "angry", "room", 0.1, 1000) : g.room;
            g.angryBelow = room.containsKey("angry_below") ? number(room, "angry_below", "room", 0, 1) : 0;
            if (room.containsKey("angry") != room.containsKey("angry_below")) err("room", "\"angry\" and \"angry_below\" go together: the room, and the leader's share of health below which it holds");
            if (g.roomAngry < g.room) err("room.angry", "is less than \"calm\": an angry group has more room, not less");
            for (final Map.Entry<String, Map<String, Attack>> m : g.members.entrySet()) {
                for (final Map.Entry<String, Attack> a : m.getValue().entrySet()) {
                    final double w = a.getValue().weight();
                    if (w != ALL && w > g.room) err("members." + m.getKey() + ".attacks." + a.getKey() + ".weight", "never fits: the room is " + Json.number(g.room) + ". Write \"all\" for one that fills any room");
                }
            }
            g.between = whole(raw, "between", "", 0, 1200);
            g.pause = span(raw, "pause", "");
            if (g.pause != null && g.pause.least() < g.between) err("pause", "is shorter than \"between\": nobody could tell where one round of blows ends");
            g.beginWithin = whole(raw, "begin_within", "", 1, 1200);
            final Json.Obj open = obj(raw, "openings", "openings", OPENINGS);
            for (final String o : open.keySet()) if (OPENINGS.contains(o)) g.openings.put(o, number(open, o, "openings", 0, 1000));
        }

        void parts(final Json.Obj raw) {
            final Json.Obj places = obj(raw, "places", "places", List.of("off", "outer"));
            g.placesOff = number(places, "off", "places", 1, 64);
            g.outerOff = number(places, "outer", "places", 1, 64);
            if (g.outerOff <= g.placesOff) err("places.outer", "must be further off than \"off\"");
            final Json.Obj parts = obj(raw, "parts", "parts", PARTS);
            for (final String p : parts.keySet()) {
                if (!PARTS.contains(p)) continue;
                final String where = "parts." + p;
                final Json.Obj o = obj(parts, p, where, switch (p) {
                    case "cut_off" -> List.of("most", "ahead", "faster");
                    case "feint" -> List.of("most", "off");
                    default -> List.of("most");
                });
                g.most.put(p, whole(o, "most", where, 0, p.equals("cut_off") ? 1 : 64));
                if (p.equals("cut_off")) {
                    g.cutOffAhead = number(o, "ahead", where, 1, 64);
                    g.cutOffFaster = number(o, "faster", where, 0.01, 10);
                    if (Math.abs(g.cutOffAhead - g.placesOff) < 1 || Math.abs(g.cutOffAhead - g.outerOff) < 1) err(where + ".ahead", "must be a block at least nearer or further off than the places round the prey, or two would stand in one spot");
                } else if (p.equals("feint")) {
                    g.feintOff = number(o, "off", where, 0, 64);
                    if (g.feintOff >= g.placesOff) err(where + ".off", "must be nearer than the places round the prey, " + Json.number(g.placesOff));
                }
            }
            g.keepPart = whole(raw, "keep_part", "", 1, 1200);
            final Json.Obj dis = obj(raw, "disorder", "disorder", List.of("scatter", "off"));
            g.scatter = whole(dis, "scatter", "disorder", 0, 12000);
            g.scatterOff = number(dis, "off", "disorder", 1, 64);
        }

        void calls(final Json.Obj raw) {
            final List<String> allowed = new ArrayList<>(CALLS);
            allowed.add("answer_after");
            allowed.add("heard");
            final Json.Obj c = obj(raw, "calls", "calls", allowed);
            for (final String n : CALLS) if (c.containsKey(n)) g.calls.put(n, id(c.get(n), "calls." + n));
            if (c.containsKey("heard")) g.heard = number(c, "heard", "calls", 1, 256);
            g.answers = c.containsKey("answer") || c.containsKey("answer_after") ? span(c, "answer_after", "calls") : new Span(0, 0);
        }
    }
}
