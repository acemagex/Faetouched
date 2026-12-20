package dev.acemagex.tendon.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3d;

/**
 * One creature's file, {@code assets/<namespace>/tendon/<name>.json}: the entity it is for, its bones and its limits. Lengths
 * of the model are in pixels, lengths in the world in blocks at the creature's normal size. {@link #read} names every fault
 * it finds and gives nothing when there is one. Internal.
 *
 * @param crouch how far the body may sink below where the higher planted foot puts it: reached softly, never passed
 * @param plant  the height above the model's floor under which an animated foot counts as down
 * @param hold   how far a planted foot may be kept from where the animation wants it
 */
public record CreatureFile(String entity, String top, List<String> lower, double crouch, double plant, double hold, List<Limb> limbs, Set<String> offDuring) {

    /**
     * A limb: its two bones, its end bone or null, and the side its joint points to. A leg has a sole, from toe to heel, and
     * its width. An arm has the points of its hand that must stay out of the ground, and the most its elbow may fold, in degrees;
     * a hand that can also carry weight has its palm, two opposite corners of the flat face it stands on, and else an empty list.
     */
    public record Limb(String name, boolean arm, String upper, String lower, String end, boolean forward, double toe, double heel, double width, List<Vector3d> tips, double fold, List<Vector3d> palm) {}

    static final double CROUCH = 1.25;
    static final double FOLD = 125;
    static final int MOST_TIPS = 16;
    static final double PLANT = 0.26;
    static final double HOLD = 0.35;

    private static final Set<String> KEYS = Set.of("entity", "top", "lower", "crouch", "plant", "hold", "limbs", "off_during", "$schema");
    private static final Set<String> LEG_KEYS = Set.of("kind", "upper", "bend", "end", "points", "sole", "width");
    private static final Set<String> ARM_KEYS = Set.of("kind", "upper", "bend", "end", "points", "tips", "fold", "palm");

    public static CreatureFile read(final JsonElement json, final List<String> problems) {
        final int before = problems.size();
        if (json == null || !json.isJsonObject()) {
            problems.add("is not a JSON object");
            return null;
        }
        final JsonObject o = json.getAsJsonObject();
        unknown(o, KEYS, "", problems);
        final String entity = text(o, "entity", "", true, problems);
        if (entity != null && !entity.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) problems.add("\"entity\" is \"" + entity + "\", not an entity's ID (namespace:name)");
        final String top = text(o, "top", "", true, problems);
        final List<String> lower = texts(o, "lower", problems);
        if (lower.isEmpty() && o.has("lower")) problems.add("\"lower\" names no bone");
        if (!o.has("lower")) problems.add("\"lower\" is missing: the bones that sink with the body");
        final double crouch = number(o, "crouch", CROUCH, 0, 4, problems);
        final double plant = number(o, "plant", PLANT, 0.01, 4, problems);
        final double hold = number(o, "hold", HOLD, 0, 4, problems);
        final List<Limb> limbs = new ArrayList<>();
        final JsonElement list = o.get("limbs");
        if (list == null || !list.isJsonObject() || list.getAsJsonObject().isEmpty()) problems.add("\"limbs\" is missing or empty: an object of limbs by name");
        else for (final Map.Entry<String, JsonElement> e : list.getAsJsonObject().entrySet()) limb(e.getKey(), e.getValue(), limbs, problems);
        final Set<String> off = new HashSet<>(texts(o, "off_during", problems));
        return problems.size() > before ? null : new CreatureFile(entity, top, lower, crouch, plant, hold, List.copyOf(limbs), Set.copyOf(off));
    }

    private static void limb(final String name, final JsonElement json, final List<Limb> limbs, final List<String> problems) {
        final String where = "limb \"" + name + "\": ";
        if (!json.isJsonObject()) {
            problems.add(where + "is not an object");
            return;
        }
        final int before = problems.size();
        final JsonObject o = json.getAsJsonObject();
        final String kind = text(o, "kind", where, true, problems);
        if (kind != null && !kind.equals("leg") && !kind.equals("arm")) {
            problems.add(where + "\"kind\" is \"" + kind + "\": a limb is a \"leg\" or an \"arm\"");
            return;
        }
        final boolean arm = "arm".equals(kind);
        unknown(o, arm ? ARM_KEYS : LEG_KEYS, where, problems);
        final String upper = text(o, "upper", where, true, problems);
        final String bend = text(o, "bend", where, true, problems);
        final String end = text(o, "end", where, arm, problems);
        final String points = text(o, "points", where, true, problems);
        if (points != null && !points.equals("forward") && !points.equals("back")) problems.add(where + "\"points\" is \"" + points + "\": the joint points \"forward\" or \"back\"");
        double toe = 0;
        double heel = 0;
        if (o.has("sole")) {
            final JsonElement s = o.get("sole");
            if (s.isJsonArray() && s.getAsJsonArray().size() == 2 && isNumber(s.getAsJsonArray().get(0)) && isNumber(s.getAsJsonArray().get(1))) {
                toe = s.getAsJsonArray().get(0).getAsDouble();
                heel = s.getAsJsonArray().get(1).getAsDouble();
                if (!(toe < heel)) problems.add(where + "\"sole\" is [" + toe + ", " + heel + "]: the toe comes first, and the front is toward minus");
            } else problems.add(where + "\"sole\" is not two numbers, the toe and the heel along the model's Z in pixels");
        }
        final List<String> sized = new ArrayList<>();
        final double width = number(o, "width", 0, 0, 256, sized);
        for (final String p : sized) problems.add(where + p);
        final List<Vector3d> tips = arm ? tips(o.get("tips"), where, problems) : List.of();
        final List<String> folded = new ArrayList<>();
        final double fold = number(o, "fold", FOLD, 10, 170, folded);
        for (final String p : folded) problems.add(where + p);
        final List<Vector3d> palm = arm && o.has("palm") ? palm(o.get("palm"), where, problems) : List.of();
        if (problems.size() == before) limbs.add(new Limb(name, arm, upper, bend, end, points.equals("forward"), toe, heel, width, tips, fold, palm));
    }

    private static List<Vector3d> palm(final JsonElement json, final String where, final List<String> problems) {
        final List<Vector3d> p = tips(json, where, new ArrayList<>());
        int alike = 0;
        if (p.size() == 2) for (int i = 0; i < 3; i++) if (p.get(0).get(i) == p.get(1).get(i)) alike++;
        if (alike == 1) return p;
        problems.add(where + "\"palm\" is not two opposite corners of a flat face: two points [x, y, z] in pixels as in Blockbench, alike in exactly one of the three");
        return List.of();
    }

    private static List<Vector3d> tips(final JsonElement json, final String where, final List<String> problems) {
        final List<Vector3d> out = new ArrayList<>();
        if (json != null && json.isJsonArray()) {
            for (final JsonElement e : json.getAsJsonArray()) {
                if (!e.isJsonArray() || e.getAsJsonArray().size() != 3) continue;
                final JsonArray p = e.getAsJsonArray();
                if (isNumber(p.get(0)) && isNumber(p.get(1)) && isNumber(p.get(2))) out.add(new Vector3d(p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble()));
            }
            if (!out.isEmpty() && out.size() <= MOST_TIPS && out.size() == json.getAsJsonArray().size()) return List.copyOf(out);
        }
        problems.add(where + "\"tips\" is missing or not a list of 1 to " + MOST_TIPS + " points: each [x, y, z] in pixels, the hand's lowest points as in Blockbench");
        return List.of();
    }

    private static void unknown(final JsonObject o, final Set<String> known, final String where, final List<String> problems) {
        for (final String k : o.keySet()) if (!known.contains(k)) problems.add(where + "unknown key \"" + k + "\" (known: " + String.join(", ", known.stream().sorted().toList()) + ")");
    }

    private static String text(final JsonObject o, final String key, final String where, final boolean needed, final List<String> problems) {
        final JsonElement e = o.get(key);
        if (e == null) {
            if (needed) problems.add(where + "\"" + key + "\" is missing");
            return null;
        }
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || e.getAsString().isBlank()) {
            problems.add(where + "\"" + key + "\" is not a text");
            return null;
        }
        return e.getAsString();
    }

    private static List<String> texts(final JsonObject o, final String key, final List<String> problems) {
        final JsonElement e = o.get(key);
        if (e == null) return List.of();
        final List<String> out = new ArrayList<>();
        if (e.isJsonArray()) {
            final JsonArray a = e.getAsJsonArray();
            for (final JsonElement x : a) if (x.isJsonPrimitive() && x.getAsJsonPrimitive().isString()) out.add(x.getAsString());
            if (out.size() == a.size()) return List.copyOf(out);
        }
        problems.add("\"" + key + "\" is not a list of texts");
        return List.of();
    }

    private static boolean isNumber(final JsonElement e) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() && Double.isFinite(e.getAsDouble());
    }

    private static double number(final JsonObject o, final String key, final double otherwise, final double least, final double most, final List<String> problems) {
        final JsonElement e = o.get(key);
        if (e == null) return otherwise;
        if (!isNumber(e) || e.getAsDouble() < least || e.getAsDouble() > most) {
            problems.add("\"" + key + "\" is not a number from " + least + " to " + most);
            return otherwise;
        }
        return e.getAsDouble();
    }
}
