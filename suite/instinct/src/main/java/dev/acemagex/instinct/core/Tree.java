package dev.acemagex.instinct.core;

import dev.acemagex.instinct.core.json.Json;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A tree as the checker leaves it: conditions read, doors made lists, names resolved. Only a tree with no fault is run.
 * Its parts are read by the engine, the command line and the picture; nothing here changes after the check.
 */
public final class Tree {
    public String file;
    public String creature;
    public String says;
    public String start;
    /** radius, under or free, in blocks; null when it guards no place. */
    public Map<String, Double> area;
    public boolean fresh;
    public final Map<String, Double> numbers = new LinkedHashMap<>();
    /** The numbers as written, with their "says". */
    public final Map<String, Json.Obj> notes = new LinkedHashMap<>();
    public final Map<String, Expr.Kind> names = new LinkedHashMap<>();
    /** The facts as written. */
    public final Map<String, Json.Obj> facts = new LinkedHashMap<>();
    /** A memory's value before anything sets it. */
    public final Map<String, Object> memoryStart = new LinkedHashMap<>();
    public final Map<String, State> states = new LinkedHashMap<>();
    public final List<Door> anytime = new ArrayList<>();
    public Body body = new Body();
    public final List<String> order = new ArrayList<>();
    public Vocabulary vocabulary;
    /** States and doors, by name, that somebody switched off for a while to try it without them; no file says so. */
    public Set<String> off = Set.of();

    /** The same tree with these switched off, and no others. */
    public Tree without(final Set<String> off) {
        final Tree t = new Tree();
        t.file = file;
        t.creature = creature;
        t.says = says;
        t.start = start;
        t.area = area;
        t.fresh = fresh;
        t.numbers.putAll(numbers);
        t.notes.putAll(notes);
        t.names.putAll(names);
        t.facts.putAll(facts);
        t.memoryStart.putAll(memoryStart);
        t.states.putAll(states);
        t.anytime.addAll(anytime);
        t.body = body;
        t.order.addAll(order);
        t.vocabulary = vocabulary;
        t.off = Set.copyOf(off);
        return t;
    }

    /** Everything that can be switched off: each state, and each door and each choice by its place. */
    public Set<String> switches() {
        final Set<String> out = new HashSet<>(states.keySet());
        final List<Door> doors = new ArrayList<>(anytime);
        for (final State s : states.values()) for (final List<Door> l : Arrays.asList(s.go, s.then, s.start)) if (l != null) doors.addAll(l);
        for (final Door d : doors) {
            out.add(d.at);
            for (final Choice c : d.of) out.add(c.at);
        }
        return out;
    }

    /** A state, by its full name. */
    public static final class State {
        public String name;
        public String says;
        public final List<String> inside = new ArrayList<>();
        public boolean stays;
        public boolean commits;
        public int most;
        public int rest;
        public final List<String> ignores = new ArrayList<>();
        /** What holds, as written: a value, or { is, from, until }. */
        public Json.Obj holds = new Json.Obj();
        public final List<TaskSpec> tasks = new ArrayList<>();
        /** Memory written on entering: a condition or number, a name, or null for nobody. */
        public final Map<String, Expr.Node> set = new LinkedHashMap<>();
        public Expr.Node needs;
        public final List<Door> go = new ArrayList<>();
        public List<Door> then;
        public List<Door> start;
        public String otherwise;
        /** Its own "otherwise", or the nearest around it within the one that commits. */
        public String otherwiseAt;
    }

    /** A door: to a state when a condition holds, or a pick among several. */
    public static final class Door {
        public String to;
        public Expr.Node when;
        /** "best", "odds", or null for a plain door. */
        public String pick;
        public final List<Choice> of = new ArrayList<>();
        public String at;

        public List<String> targets() {
            if (pick == null) return to == null ? List.of() : List.of(to);
            final List<String> out = new ArrayList<>();
            for (final Choice c : of) if (c.to != null) out.add(c.to);
            return out;
        }
    }

    /** One of a pick: its state, its condition, and its score or odds. */
    public static final class Choice {
        public String to;
        public Expr.Node when;
        public Expr.Node by;
        public String at;
    }

    /** A task as written in "do", with what the vocabulary says of its type. */
    public static final class TaskSpec {
        public String type;
        public Json.Obj settings;
        public boolean ends;
        public boolean canFail;
        public boolean asksWay;
        /** Its length in ticks when it is known (a clip's, a mark's, the type's), else null. */
        public Integer ticks;
        public String clip;
        public String from;
        public String at;
    }

    /** The body file: paces, boxes, and clips with their lengths and marks. */
    public static final class Body {
        public final Map<String, Double> paces = new LinkedHashMap<>();
        public final Map<String, Object> boxes = new LinkedHashMap<>();
        public final Map<String, Clip> clips = new LinkedHashMap<>();
        /** What is steep to it: a rise of [0] blocks within [1] of the way, over when fewer than [2] are left, known [3] ahead; null for nothing. */
        public double[] steep;
        /** Where its picture is closed, seen from the front: from [0] to [1] blocks aside of its middle, on either side; null for its whole box. */
        public double[] front;
        /** It goes by Instinct's own way-finding, with these of its numbers given; null for by the game's. */
        public Map<String, Double> way;
        /** The moves it has on such a way, "leap" and "climb", each with those of its numbers that are given. */
        public Map<String, Map<String, Double>> moves = Map.of();
        /** It flies on that way, with these of its numbers given; null for one that walks. */
        public Map<String, Double> fly;
        /** It swims on that way, with these of its numbers given; null for one that does not. */
        public Map<String, Double> swim;
    }

    /** @param carries blocks a tick it takes the body straight ahead */
    public record Clip(int ticks, Map<String, Integer> marks, double carries) {
    }

    /** The state a name lies inside, or null. */
    public static String parent(final String name) {
        if (name == null) return null;
        final int i = name.lastIndexOf('.');
        return i < 0 ? null : name.substring(0, i);
    }

    /** Itself, then each state around it, outward; empty for null. */
    public static List<String> line(final String name) {
        final List<String> l = new ArrayList<>();
        for (String n = name; n != null; n = parent(n)) l.add(n);
        return l;
    }
}
