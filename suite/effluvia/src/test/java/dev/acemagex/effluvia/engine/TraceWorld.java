package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.PackFiles;
import dev.acemagex.effluvia.data.Reaction;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The world a trace was recorded in: a box of blocks known by name, with air beside it that nothing can enter. How its
 * blocks, light and weather answer is told in the traces' README.
 */
final class TraceWorld implements CellAccess, Surroundings {

    static final String AIR_NAME = "minecraft:air";
    private static final String STONE = "minecraft:stone";
    private static final int CROP_FULL = 3;

    final Map<Long, String> blocks = new HashMap<>();
    final Map<Long, Integer> crops = new LinkedHashMap<>();
    final List<String> events = new ArrayList<>();
    final List<String> explosions = new ArrayList<>();
    final List<String> particles = new ArrayList<>();
    final GasLevel level;
    /** The game time of what happens now. */
    long now;
    private final PackFiles pack;
    private final List<GasFile> gases;
    private final JsonObject def;
    private final JsonObject palette;
    private final int[] size = new int[3];

    TraceWorld(final PackFiles pack, final Rules rules, final JsonObject def, final JsonObject palette) {
        this.pack = pack;
        this.gases = pack.loaded().definitions().gases();
        this.def = def;
        this.palette = palette;
        for (int i = 0; i < 3; i++) {
            size[i] = def.getAsJsonArray("size").get(i).getAsInt();
        }
        for (final String line : strings(def, "blocks")) {
            final String[] p = line.split(" ");
            for (int x = Integer.parseInt(p[0]); x <= Integer.parseInt(p[3]); x++) {
                for (int y = Integer.parseInt(p[1]); y <= Integer.parseInt(p[4]); y++) {
                    for (int z = Integer.parseInt(p[2]); z <= Integer.parseInt(p[5]); z++) {
                        set(x, y, z, p[6]);
                    }
                }
            }
        }
        for (final String line : strings(def, "gas")) {
            final String[] p = line.split(" ");
            set(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3]);
        }
        for (final String line : strings(def, "crops")) {
            final String[] p = line.split(" ");
            crops.put(Pos.of(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])), Integer.parseInt(p[3]));
        }
        level = new GasLevel(this, this, rules, def.get("dimension").getAsString(), 0, size[1] - 1, is("ultraWarm"));
    }

    static List<String> strings(final JsonObject o, final String key) {
        final JsonArray a = o == null ? null : o.getAsJsonArray(key);
        return a == null ? List.of() : a.asList().stream().map(JsonElement::getAsString).toList();
    }

    private boolean is(final String key) {
        return def.has(key) && def.get(key).getAsBoolean();
    }

    // --- Blocks by name ---

    boolean set(final int x, final int y, final int z, final String name) {
        if (y < 0 || y >= size[1]) {
            return false;
        }
        final long pos = Pos.of(x, y, z);
        final String was = AIR_NAME.equals(name) ? blocks.remove(pos) : blocks.put(pos, name);
        return !name.equals(was == null ? AIR_NAME : was);
    }

    private String at(final int x, final int y, final int z) {
        return blocks.getOrDefault(Pos.of(x, y, z), AIR_NAME);
    }

    private boolean isInside(final int x, final int y, final int z) {
        return x >= 0 && x < size[0] && y >= 0 && y < size[1] && z >= 0 && z < size[2];
    }

    private static String blockOf(final String name) {
        final int bracket = name.indexOf('[');
        return bracket < 0 ? name : name.substring(0, bracket);
    }

    private static Map<String, String> stateOf(final String name) {
        final Map<String, String> state = new TreeMap<>();
        final int bracket = name.indexOf('[');
        if (bracket >= 0) {
            for (final String one : name.substring(bracket + 1, name.length() - 1).split(",")) {
                state.put(one.substring(0, one.indexOf('=')), one.substring(one.indexOf('=') + 1));
            }
        }
        return state;
    }

    private static String named(final String block, final Map<String, String> state) {
        return state.isEmpty() ? block : block + state.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(",", "[", "]"));
    }

    private JsonObject asked(final String name) {
        final JsonObject answers = palette.getAsJsonObject(name);
        return answers == null ? new JsonObject() : answers;
    }

    private boolean isTagged(final String name, final String tag) {
        return strings(asked(name), "tags").contains(tag);
    }

    /** An id, or a tag with its #. */
    private static boolean fits(final String ref, final String id, final List<String> tags) {
        return ref.startsWith("#") ? tags.contains(ref.substring(1)) : ref.equals(id);
    }

    // --- The gas ---

    @Override
    public int read(final int x, final int y, final int z) {
        if (!isInside(x, y, z)) {
            return BLOCKED;
        }
        final String name = at(x, y, z);
        if (name.equals(AIR_NAME)) {
            return AIR;
        }
        final int colon = name.indexOf(':');
        final int gas = pack.loaded().definitions().gasIndex(pack.prefix() + name.substring(0, colon));
        if (gas >= 0) {
            return CellAccess.gas(gas, Integer.parseInt(name.substring(colon + 1)));
        }
        return isTagged(name, pack.prefix() + "gas_permeable") ? PERMEABLE : BLOCKED;
    }

    @Override
    public boolean write(final int x, final int y, final int z, final int cell, final int had) {
        assertEquals(read(x, y, z), had, "what the engine says it last read at " + x + " " + y + " " + z);
        return set(x, y, z, cell == AIR ? AIR_NAME
                : gases.get(CellAccess.gasOf(cell)).id().substring(pack.prefix().length()) + ":" + CellAccess.layersOf(cell));
    }

    @Override
    public boolean settle(final int x, final int y, final int z, final int gas) {
        return set(x, y, z, gases.get(gas).settlesInto());
    }

    // --- What reactions ask ---

    @Override
    public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
        if (!isInside(x, y, z)) {
            return false;
        }
        final String name = at(x, y, z);
        return switch (partner) {
            case final Reaction.OfGas g -> throw new AssertionError("asked whether a block is " + g);
            case final Reaction.OfBlock b -> fits(b.ref(), blockOf(name), strings(asked(name), "tags"))
                    && stateOf(name).entrySet().containsAll(b.state().entrySet()) && (!b.growing() || isGrowing(name, Pos.of(x, y, z)));
            case final Reaction.OfFluid f -> {
                final JsonObject fluid = asked(name).getAsJsonObject("fluid");
                yield fluid != null && fits(f.ref(), fluid.get("id").getAsString(), strings(fluid, "tags"))
                        && (!f.source() || fluid.get("source").getAsBoolean() && fluid.get("ownBlock").getAsBoolean());
            }
        };
    }

    private boolean isGrowing(final String name, final long pos) {
        final String age = stateOf(name).get("age");
        return age != null ? Integer.parseInt(age) < 7 : crops.getOrDefault(pos, CROP_FULL) < CROP_FULL;
    }

    @Override
    public boolean holds(final int x, final int y, final int z, final Condition condition) {
        final double temperature = def.has("temperature") ? def.get("temperature").getAsDouble() : 0.8;
        final boolean thunder = is("thunder") && !is("ultraWarm");
        return switch (condition) {
            case ALWAYS -> true;
            case ULTRAWARM -> is("ultraWarm");
            case DAY -> is("day") && !is("ultraWarm") && !is("thunder");
            case STORM -> thunder && is("raining") && seesSky(x, y, z) && top(x, z) <= y
                    && (!def.has("precipitation") || def.get("precipitation").getAsString().equals("rain"));
            case WARM -> temperature >= 1;
            case SNOWY -> temperature < 0.15;
            case SKY -> seesSky(x, y, z) && !isShaded(x, y, z);
        };
    }

    private boolean seesSky(final int x, final int y, final int z) {
        for (int up = y; up < size[1]; up++) {
            final JsonObject block = asked(at(x, up, z));
            if (block.has("dimsLight") && block.get("dimsLight").getAsInt() > 0) {
                return false;
            }
        }
        return !is("ultraWarm");
    }

    /** The first height above everything that stops motion. */
    private int top(final int x, final int z) {
        int y = size[1];
        while (y > 0 && !(asked(at(x, y - 1, z)).has("blocksMotion") && asked(at(x, y - 1, z)).get("blocksMotion").getAsBoolean())) {
            y--;
        }
        return y;
    }

    private boolean isShaded(final int x, final int y, final int z) {
        for (int up = y + 1; up < size[1]; up++) {
            if (isTagged(at(x, up, z), pack.prefix() + "sky_shade")) {
                return true;
            }
        }
        return false;
    }

    // --- What reactions do ---

    @Override
    public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
        final String name = at(x, y, z);
        return switch (result) {
            case final Reaction.SetState s -> stateOf(name).keySet().containsAll(s.state().keySet());
            case final Reaction.Tick t -> !strings(asked(name).getAsJsonObject("fluid"), "tags").contains("minecraft:lava");
            default -> true;
        };
    }

    @Override
    public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
        final String name = at(x, y, z);
        switch (result) {
            case final Reaction.MakeGas g -> throw new AssertionError("asked to put " + g);
            case final Reaction.PutBlock b -> {
                return set(x, y, z, b.block());
            }
            case final Reaction.PutFluid f -> {
                final boolean dries = f.atPartner() && is("ultraWarm") && f.fluid().equals("minecraft:water");
                return set(x, y, z, dries ? AIR_NAME : f.fluid());
            }
            case final Reaction.SetState s -> {
                final Map<String, String> state = stateOf(name);
                state.putAll(s.state());
                return set(x, y, z, named(blockOf(name), state));
            }
            case final Reaction.Tick t -> {
                for (int i = 0; i < t.times(); i++) {
                    grow(x, y, z);
                }
                return true;
            }
        }
    }

    private void grow(final int x, final int y, final int z) {
        final String name = at(x, y, z);
        final Map<String, String> state = stateOf(name);
        if (state.containsKey("age")) {
            state.put("age", Integer.toString(Math.min(7, Integer.parseInt(state.get("age")) + 1)));
            set(x, y, z, named(blockOf(name), state));
        } else {
            crops.computeIfPresent(Pos.of(x, y, z), (p, stage) -> Math.min(CROP_FULL, stage + 1));
        }
    }

    @Override
    public void explode(final int x, final int y, final int z, final double power, final boolean fire, final boolean breaksBlocks) {
        final String strength = power == Math.rint(power) ? Long.toString((long) power) : Double.toString(power);
        explosions.add(x + " " + y + " " + z + " " + strength + " " + fire + " " + (breaksBlocks ? "tnt" : "none"));
        final int reach = (int) Math.ceil(power);
        final LongArrayList cells = new LongArrayList();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    final String name = at(x + dx, y + dy, z + dz);
                    if (dx * dx + dy * dy + dz * dz <= power * power && !name.equals(AIR_NAME) && !name.equals(STONE)) {
                        cells.add(Pos.of(x + dx, y + dy, z + dz));
                    }
                }
            }
        }
        cells.removeAll(level.exploded(cells, now));
        if (breaksBlocks) {
            cells.forEach(p -> set(Pos.x(p), Pos.y(p), Pos.z(p), AIR_NAME));
        }
    }

    @Override
    public void particles(final int x, final int y, final int z, final String particle, final int count) {
        particles.add(x + " " + y + " " + z + " " + particle + " " + count);
    }

    @Override
    public void vibrate(final int x, final int y, final int z, final String event) {
        events.add(x + " " + y + " " + z + " " + event);
    }

    @Override
    public void bleach(final int x, final int y, final int z, final int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= radius * radius && isInside(x + dx, y + dy, z + dz)) {
                        bleach(x + dx, y + dy, z + dz);
                    }
                }
            }
        }
    }

    private void bleach(final int x, final int y, final int z) {
        final String name = at(x, y, z);
        for (final Definitions.Bleach b : pack.loaded().definitions().bleaches()) {
            if (fits(b.from(), blockOf(name), strings(asked(name), "tags"))) {
                if (!b.except().contains(blockOf(name))) {
                    set(x, y, z, b.to());
                }
                return;
            }
        }
    }
}
