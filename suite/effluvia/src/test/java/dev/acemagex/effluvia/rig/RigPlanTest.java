package dev.acemagex.effluvia.rig;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.PackFiles;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.GasEngine;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.engine.Rules;
import dev.acemagex.effluvia.engine.Surroundings;
import dev.acemagex.effluvia.rig.Chamber.Piece;
import dev.acemagex.effluvia.rig.RigPlan.Box;
import dev.acemagex.effluvia.rig.RigPlan.Focus;
import dev.acemagex.effluvia.rig.RigPlan.Section;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The rig for the pack's own gases, each chamber run by the real engine: shut, then with its red block broken. */
class RigPlanTest {

    private static final RigPlan.Names NAMES = new RigPlan.Names() {
        @Override
        public String gas(final GasFile gas) {
            return RigPlan.title(gas.id());
        }

        @Override
        public String block(final String id) {
            return RigPlan.title(id);
        }

        @Override
        public String fluid(final String id) {
            return RigPlan.title(id);
        }
    };
    /** The tags the pack's rules ask for, as far as the rig's partners are in them. */
    private static final Map<String, String> TAGS = Map.of("minecraft:ice", "#minecraft:ice", "minecraft:fire", "#minecraft:fire",
            "minecraft:campfire", "#minecraft:campfires", "minecraft:wheat", "#minecraft:crops", "minecraft:water", "#minecraft:water",
            "minecraft:lava", "#minecraft:lava");

    private static Definitions pack;
    private static String prefix;

    @BeforeAll
    static void read() throws IOException {
        final PackFiles files = PackFiles.read();
        pack = files.loaded().definitions();
        prefix = files.prefix();
    }

    private static RigPlan plan(final Focus focus, final Section... sections) {
        return new RigPlan(pack, NAMES, sections.length == 0 ? EnumSet.allOf(Section.class) : EnumSet.copyOf(List.of(sections)), focus);
    }

    @Test
    void everyGasPairAndRuleHasAChamber() {
        final RigPlan plan = plan(Focus.ALL);
        final Map<Section, Integer> counts = plan.rows.stream().collect(Collectors.toMap(RigPlan.Row::section, r -> r.chambers().size()));
        assertEquals(Map.of(Section.SOLO, 17, Section.DENSITY, 136, Section.SIDE, 16, Section.PERMEABLE, 14, Section.REACTIONS, 35, Section.BLASTS, 5), counts);
        assertEquals(2, plan.missing.size(), plan.missing.toString());
        assertTrue(plan.missing.stream().allMatch(m -> m.contains("ultrawarm")), plan.missing.toString());
        plan.chambers().forEach(c -> assertTrue(c.sign.lines().size() >= 3 && c.sign.lines().stream().allMatch(l -> l.length() > 8), c.sign.toString()));
    }

    @Test
    void aFocusKeepsOneGasOrOneRule() {
        final RigPlan rule = plan(new Focus("", prefix + "souring"));
        assertEquals(1, rule.chambers().size());
        assertTrue(rule.chambers().getFirst().sign.what().contains("(Souring)"), rule.chambers().getFirst().sign.what());
        final RigPlan gas = plan(new Focus(prefix + "rime", ""));
        assertEquals(1 + 16, gas.rows.stream().filter(r -> r.section() == Section.SOLO || r.section() == Section.DENSITY).mapToInt(r -> r.chambers().size()).sum());
        final int rime = pack.gasIndex(prefix + "rime");
        for (final Chamber c : gas.chambers()) {
            assertTrue(c.gases.stream().anyMatch(f -> f.gas() == rime) || c.sign.expect().contains("Rime") || c.sign.what().contains("Rime"), c.sign.what());
        }
    }

    @Test
    void chambersStandApartInTheBox() {
        for (final Section s : Section.values()) {
            final RigPlan plan = plan(Focus.ALL, s);
            final Box box = plan.place(-5, 60, 1000);
            final int gap = s == Section.BLASTS ? plan.blastGap : RigPlan.GAP;
            final List<Chamber> all = plan.chambers();
            for (final Chamber a : all) {
                assertTrue(a.x >= box.x1() && a.x + a.width + 1 <= box.x2() && a.y == 60 && a.z >= box.z1() && a.z + a.depth + 1 <= box.z2(), s + ": out of the box");
                assertTrue(a.y + a.height + 1 + RigPlan.HEADROOM <= box.y2(), s + ": no room for its sign");
                assertTrue(a.x - box.x1() + a.width + 2 <= RigPlan.ROW_LENGTH, s + ": a row too long");
                for (final Chamber b : all) {
                    assertTrue(a == b || a.x + a.width + 1 + gap < b.x || b.x + b.width + 1 + gap < a.x || a.z + a.depth + 1 + gap < b.z || b.z + b.depth + 1 + gap < a.z,
                            s + ": " + a.sign.what() + " and " + b.sign.what() + " stand too near");
                }
            }
            assertTrue(box.cells() <= Rig.MOST_CELLS, s + " cannot be built whole: " + box.size());
        }
        // The worst blast, strength 8, reaches about 14 blocks.
        assertEquals(14, plan(Focus.ALL).blastGap);
        final RigPlan two = plan(Focus.ALL, Section.REACTIONS, Section.BLASTS);
        two.place(0, 0, 0);
        final int calm = two.rows.getFirst().chambers().stream().mapToInt(c -> c.z + c.depth + 1).max().orElseThrow();
        assertEquals(calm + 1 + two.blastGap, two.rows.getLast().chambers().getFirst().z);
    }

    @Test
    void everyGasIsShutIn() {
        for (final Chamber c : plan(Focus.ALL).chambers()) {
            final Set<List<Integer>> seen = new HashSet<>();
            c.gases.forEach(f -> assertTrue(seen.add(List.of(f.x(), f.y(), f.z())) && c.pieceAt(f.x(), f.y(), f.z()) == null, c.sign.what() + ": gas inside a block"));
            assertEquals(c.divider.piece(), c.pieceAt(c.divider.x(), c.divider.y(), c.divider.z()), c.sign.what());
            assertEquals(Chamber.WINDOW, c.pieceAt(c.divider.x(), c.divider.y(), -1), c.sign.what() + ": no hand reaches the red block");
        }
    }

    /** Whatever wakes the gas, it stays as it was laid. A rule of a place is shut out only for gas under its divider, so those hold nowhere here. */
    @Test
    void nothingHappensUntilTheRedBlockGoes() {
        for (final Chamber c : plan(Focus.ALL).chambers()) {
            final Room room = new Room(c, null);
            final Map<List<Integer>, Object> before = new HashMap<>(room.cells);
            room.run(200);
            if (!room.selfStarting) {
                assertEquals(before, room.cells, c.sign.what());
            }
        }
    }

    /** By day under the open sky: gas that fades there does so only where the chamber is there to show it. */
    @Test
    void theOpenSkySpoilsNoOtherChamber() {
        final Reaction fading = pack.reactions().stream().filter(r -> r.with().isEmpty() && r.when().contains(Condition.SKY)).findFirst().orElseThrow();
        for (final Chamber c : plan(new Focus(fading.gas(), "")).chambers()) {
            final Room room = new Room(c, fading);
            room.open();
            room.run(200);
            assertEquals(c.ofPlace, room.said.contains(Room.FIRED), c.sign.what());
        }
    }

    @Test
    void breakingItSetsOffTheRule() {
        final List<String> missed = new ArrayList<>();
        for (final Reaction r : pack.reactions()) {
            for (final Chamber c : plan(new Focus("", r.id())).chambers()) {
                Room room = new Room(c, r);
                final int gas = pack.gasIndex(r.gas());
                final int had = room.layers(gas);
                // A gas that may change by itself first, as its sign warns, gets another draw.
                final int tries = room.selfStarting ? 5 : 1;
                for (int t = 0; t < tries && !room.shows(r, gas, had); t++) {
                    room = new Room(c, r);
                    room.draws = t;
                    room.open();
                    for (int i = 0; i < 40 && !room.shows(r, gas, had); i++) {
                        room.run(100);
                    }
                }
                assertTrue(!room.selfStarting || r.with().isEmpty() || c.sign.beware().stream().anyMatch(b -> b.contains("changes by itself first")), c.sign.toString());
                if (!room.shows(r, gas, had)) {
                    missed.add(r.id() + " did not happen in: " + c.sign.what() + "; " + room.said);
                }
            }
        }
        assertEquals(List.of(), missed);
    }

    @Test
    void breakingItLetsGasPassAndSort() {
        for (final Chamber c : plan(Focus.ALL, Section.SOLO, Section.PERMEABLE).chambers()) {
            final Room room = new Room(c, null);
            final int gas = c.gases.getFirst().gas();
            final boolean up = pack.gases().get(gas).motion().rising();
            final int far = up ? c.height - 1 : 0;
            assertEquals(0, room.layersAt(gas, far), c.sign.what());
            room.open();
            room.run(4000);
            // Any gas: one may have cooled into another on the way.
            assertNotEquals(0, room.gasAt(far), c.sign.what() + ": no gas reached the far end");
        }
    }

    /** Two gases that both outlast it: the denser gets under the other, and nowhere stays over it. */
    @Test
    void breakingItSortsTwoGases() {
        final List<String> wrong = new ArrayList<>();
        final Map<Section, Integer> judged = new EnumMap<>(Section.class);
        for (final RigPlan.Row row : plan(Focus.ALL, Section.DENSITY, Section.SIDE).rows) {
            for (final Chamber c : row.chambers()) {
                final int a = c.gases.getFirst().gas();
                final int b = c.gases.getLast().gas();
                final int light = pack.gases().get(a).motion().density() < pack.gases().get(b).motion().density() ? a : b;
                final int heavy = light == a ? b : a;
                final Room room = new Room(c, null);
                assertFalse(room.liesUnder(heavy, light), c.sign.what() + ": sorted before it is opened");
                room.open();
                room.run(4000);
                if (room.liesUnder(light, heavy)) {
                    wrong.add(row.section() + " " + c.sign.what() + ": the denser stays over the lighter: " + room.gases());
                }
                if (room.selfStarting || room.settled || c.sign.expect().contains("may also react") || room.layers(light) == 0 || room.layers(heavy) == 0) {
                    continue;
                }
                judged.merge(row.section(), 1, Integer::sum);
                if (!room.liesUnder(heavy, light)) {
                    wrong.add(row.section() + " " + c.sign.what() + ": the denser never got under the lighter: " + room.gases());
                }
            }
        }
        assertEquals(List.of(), wrong);
        assertTrue(judged.get(Section.DENSITY) >= 40 && judged.get(Section.SIDE) >= 6, "too few outlast it: " + judged);
    }

    /** A partner gas whose file says nothing of its layers lies still in the rig, as every gas there does. */
    @Test
    void aPartnerThatSettlesIsNotLaidFull() {
        final GasFile settling = pack.gases().stream().filter(g -> g.motion().settles()).findFirst().orElseThrow();
        final Reaction rule = new Reaction("t:rule", 1, prefix + "hydrogen", List.of(new Reaction.OfGas(settling.id())), List.of(Condition.ALWAYS), 1, 1, 1, 0,
                null, null, false, null, 0, new Reaction.Rig(null, null, 0, 1, "it goes"));
        final Definitions one = new Definitions(pack.gases(), List.of(rule), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        final Chamber c = new RigPlan(one, NAMES, EnumSet.of(Section.REACTIONS), Focus.ALL).chambers().getFirst();
        assertEquals(List.of(CellAccess.MAX_LAYERS - 1), c.gases.stream().filter(f -> f.gas() == pack.gasIndex(settling.id())).map(Chamber.Filled::layers).toList());
    }

    /** A chamber as a world of its own. */
    private static final class Room implements CellAccess, Surroundings {
        private static final String FIRED = "a:the_rule_asked_about";
        /** A cell code for gas, or a piece; air is not there. */
        final Map<List<Integer>, Object> cells = new HashMap<>();
        final Set<String> said = new HashSet<>();
        final GasLevel level;
        final boolean selfStarting;
        /** Whether gas has turned into its fluid, under which none can go. */
        boolean settled;
        private final Chamber c;
        private final Reaction asked;
        private final GasEngine engine;
        private int draws;
        private long now;

        /** @param asked the rule that is to tell when it fires, in the place and at the time it asks for; null for none of either */
        Room(final Chamber c, final Reaction asked) {
            this.c = c;
            this.asked = asked;
            for (int x = -1; x <= c.width; x++) {
                for (int y = -1; y <= c.height; y++) {
                    for (int z = -1; z <= c.depth; z++) {
                        final Piece p = c.pieceAt(x, y, z);
                        if (p != null) {
                            cells.put(List.of(x, y, z), p);
                        }
                    }
                }
            }
            c.gases.forEach(f -> cells.put(List.of(f.x(), f.y(), f.z()), CellAccess.gas(f.gas(), f.layers())));
            level = new GasLevel(this, this, Rules.of(new Definitions(pack.gases(), pack.reactions().stream().map(r -> r == asked ? telling(r) : r).toList(),
                    pack.intakes(), pack.sensors(), pack.masks(), pack.detectors(), pack.bleaches(), pack.emissions())), "a:world", -64, 320, false);
            // Every part of the range comes up, the lowest too, which a chance of 2% waits for.
            engine = new GasEngine(() -> (draws++ * 37 % 101) / 101.0);
            selfStarting = pack.reactions().stream().anyMatch(r -> RigPlan.byItself(r)
                    && c.gases.stream().anyMatch(f -> f.gas() == pack.gasIndex(r.gas())));
        }

        /** The same rule with a vibration of its own: what it makes, another rule may make as well. */
        private static Reaction telling(final Reaction r) {
            return new Reaction(r.id(), r.order(), r.gas(), r.with(), r.when(), r.minLayers(), r.chance(), r.consume(), r.consumeOther(), r.result(), r.burst(),
                    r.skipUltrawarm(), FIRED, r.bleachRadius(), r.rig());
        }

        void open() {
            cells.remove(List.of(c.divider.x(), c.divider.y(), c.divider.z()));
            level.blockChanged(c.divider.x(), c.divider.y(), c.divider.z(), now);
        }

        /** With each gas cell woken now and then, as random ticks do. */
        void run(final int ticks) {
            for (int i = 0; i < ticks; i++) {
                now++;
                if (now % 50 == 1) {
                    List.copyOf(cells.keySet()).forEach(p -> level.wakeIfGas(p.get(0), p.get(1), p.get(2), now));
                }
                engine.tick(List.of(level), now);
            }
        }

        int layers(final int gas) {
            return cells.values().stream().mapToInt(o -> o instanceof final Integer cell && CellAccess.gasOf(cell) == gas ? CellAccess.layersOf(cell) : 0).sum();
        }

        int layersAt(final int gas, final int y) {
            return cells.entrySet().stream().filter(e -> e.getKey().get(1) == y).mapToInt(e -> e.getValue() instanceof final Integer cell && CellAccess.gasOf(cell) == gas
                    ? CellAccess.layersOf(cell) : 0).sum();
        }

        /** Whether one gas lies anywhere under another in the same column. */
        boolean liesUnder(final int gas, final int other) {
            return cells.entrySet().stream().anyMatch(e -> is(e.getValue(), gas) && cells.entrySet().stream().anyMatch(o -> is(o.getValue(), other)
                    && o.getKey().get(0).equals(e.getKey().get(0)) && o.getKey().get(2).equals(e.getKey().get(2)) && o.getKey().get(1) > e.getKey().get(1)));
        }

        private static boolean is(final Object cell, final int gas) {
            return cell instanceof final Integer code && CellAccess.gasOf(code) == gas;
        }

        /** Every cell of gas by its place, for a message. */
        String gases() {
            return cells.entrySet().stream().filter(e -> e.getValue() instanceof Integer).map(e -> e.getKey() + " " + pack.gases().get(CellAccess.gasOf((Integer) e.getValue())).id()
                    + " " + CellAccess.layersOf((Integer) e.getValue())).sorted().collect(Collectors.joining("; "));
        }

        int gasAt(final int y) {
            return cells.entrySet().stream().filter(e -> e.getKey().get(1) == y).mapToInt(e -> e.getValue() instanceof final Integer cell ? CellAccess.layersOf(cell) : 0).sum();
        }

        /** Whether the rule fired, and what it does is on the room: what it puts, its burst, the gas it makes, or its gas used up. */
        boolean shows(final Reaction r, final int gas, final int had) {
            return said.contains(FIRED) && switch (r.result()) {
                case null -> r.burst() instanceof Reaction.Explosion ? said.contains("explosion") : layers(gas) < had;
                case final Reaction.MakeGas m -> said.contains("gas " + m.gas()) && (!(r.burst() instanceof Reaction.Explosion) || said.contains("explosion"));
                default -> said.contains(r.result().toString());
            };
        }

        @Override
        public int read(final int x, final int y, final int z) {
            return switch (cells.get(List.of(x, y, z))) {
                case null -> x < -1 || x > c.width || y < -1 || y > c.height || z < -1 || z > c.depth ? BLOCKED : AIR;
                case final Integer cell -> cell;
                case final Piece p when p.id().matches(".*(leaves|fence|bars|chain|glass_pane)") -> PERMEABLE;
                default -> BLOCKED;
            };
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            if (cell == AIR) {
                cells.remove(List.of(x, y, z));
            } else {
                cells.put(List.of(x, y, z), cell);
                said.add("gas " + pack.gases().get(CellAccess.gasOf(cell)).id());
            }
            return true;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            cells.put(List.of(x, y, z), new Piece(pack.gases().get(gas).settlesInto(), Map.of(), true));
            settled = true;
            return true;
        }

        @Override
        public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
            return cells.get(List.of(x, y, z)) instanceof final Piece p && switch (partner) {
                case final Reaction.OfGas g -> false;
                case final Reaction.OfBlock b -> !p.fluid() && is(p, b.ref()) && p.state().entrySet().containsAll(b.state().entrySet());
                case final Reaction.OfFluid f -> p.fluid() && is(p, f.ref());
            };
        }

        private static boolean is(final Piece p, final String ref) {
            return ref.equals(p.id()) || ref.equals(TAGS.get(p.id()));
        }

        @Override
        public boolean holds(final int x, final int y, final int z, final Condition condition) {
            return condition == Condition.ALWAYS || asked != null && asked.when().contains(condition) && condition != Condition.ULTRAWARM
                    && (condition != Condition.SKY || c.roof != Chamber.SHADE);
        }

        @Override
        public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
            return true;
        }

        @Override
        public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
            said.add(result.toString());
            final List<Integer> at = List.of(x, y, z);
            switch (result) {
                case final Reaction.PutBlock b when b.block().equals("minecraft:air") -> cells.remove(at);
                case final Reaction.PutBlock b -> cells.put(at, Piece.block(b.block()));
                case final Reaction.PutFluid f -> cells.put(at, new Piece(f.fluid(), Map.of(), true));
                case final Reaction.SetState s -> cells.put(at, new Piece(((Piece) cells.get(at)).id(), s.state(), false));
                default -> {
                }
            }
            return true;
        }

        @Override
        public void explode(final int x, final int y, final int z, final double power, final boolean fire, final boolean breaksBlocks) {
            said.add("explosion");
        }

        @Override
        public void particles(final int x, final int y, final int z, final String particle, final int count) {
        }

        @Override
        public void vibrate(final int x, final int y, final int z, final String event) {
            said.add(event);
        }

        @Override
        public void bleach(final int x, final int y, final int z, final int radius) {
        }
    }
}
