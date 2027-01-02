package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a reaction file can ask for that none of the pack's does, so no recorded trace shows it. */
class ReactionsTest {

    private static final Reaction.Partner STONE = new Reaction.OfBlock("a:stone", Map.of(), false);
    private static final Reaction.Partner FUME = new Reaction.OfGas("a:fume");
    private static final int STEAM = 0;
    private static final int SMOKE = 2;

    private final Place place = new Place();

    /** Steam reacts, fume is its partner, smoke is made. All are held, so only reactions change anything. */
    private GasLevel level(final Reaction... reactions) {
        final List<GasFile> gases = List.of("a:steam", "a:fume", "a:smoke").stream()
                .map(id -> new GasFile(id, id, id, new Gas(id, true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0), null, List.of())).toList();
        final GasLevel level = new GasLevel(place, place, Rules.of(new Definitions(gases, List.of(reactions), List.of(), List.of(), List.of(), List.of(), List.of(), List.of())),
                "a:world", 0, 100, false);
        for (int x = 4; x <= 9; x++) {
            level.hold(x, 5, 5, Long.MAX_VALUE);
        }
        return level;
    }

    private static Reaction rule(final Reaction.Partner with, final int consume, final Reaction.Result result) {
        return rule(with, List.of(), consume, 0, result, null, null);
    }

    private static Reaction rule(final Reaction.Partner with, final List<Condition> when, final int consume, final int consumeOther,
                                 final Reaction.Result result, final Reaction.Burst burst, final String vibration) {
        return new Reaction("a:rule", 1, "a:steam", List.of(with), when, 1, 1, consume, consumeOther, result, burst, false, vibration, 0);
    }

    /** A gas another mod moves is left out, and a reaction that would need it anywhere goes with it. */
    @Test
    void onlySomeGasesTakeOnlyTheirReactionsAlong() {
        final Map<String, Reaction> rules = new LinkedHashMap<>();
        rules.put("alone", new Reaction("alone", 1, "a:steam", List.of(STONE), List.of(), 1, 1, 1, 0, null, null, false, null, 0));
        rules.put("reacts", new Reaction("reacts", 2, "a:fume", List.of(STONE), List.of(), 1, 1, 1, 0, null, null, false, null, 0));
        rules.put("partner", new Reaction("partner", 3, "a:steam", List.of(STONE, FUME), List.of(), 1, 1, 1, 0, null, null, false, null, 0));
        rules.put("makes", new Reaction("makes", 4, "a:steam", List.of(STONE), List.of(), 1, 1, 1, 0,
                new Reaction.MakeGas("a:fume", 0, 0, false, false), null, false, null, 0));
        final Gas moves = new Gas("any", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0);
        final List<GasFile> gases = Stream.of("a:fume", "a:steam").map(id -> new GasFile(id, id + "_cloud", id, moves, null, List.of())).toList();
        final Definitions some = new Definitions(gases, List.copyOf(rules.values()), List.of(), List.of(), List.of(), List.of(), List.of(), List.of())
                .only(g -> g.id().equals("a:steam"));
        assertEquals(List.of("a:steam"), some.gases().stream().map(GasFile::id).toList());
        assertEquals(List.of("alone"), some.reactions().stream().map(Reaction::id).toList());
        assertEquals(1, Rules.of(some).gases.size());
    }

    private static void run(final GasLevel level, final int x) {
        level.wake(x, 5, 5, 1);
        new GasEngine(() -> 0.5).tick(List.of(level), 1);
    }

    @Test
    void aRefusedBlockGivesTheGasBack() {
        place.steam(8);
        place.stone(6);
        place.refuses = true;
        run(level(rule(STONE, 8, new Reaction.PutBlock("a:ash", true))), 5);
        assertEquals(CellAccess.gas(STEAM, 8), place.at(5));
        assertEquals(List.of(), place.said);

        run(level(rule(STONE, 3, new Reaction.PutBlock("a:ash", true))), 5);
        assertEquals(CellAccess.gas(STEAM, 8), place.at(5));
    }

    @Test
    void nothingIsUsedUpForWhatCannotBePut() {
        place.steam(8);
        place.stone(6);
        place.cannot = true;
        run(level(rule(STONE, 3, new Reaction.PutBlock("a:ash", true))), 5);
        assertEquals(0, place.writes);
    }

    @Test
    void aBlockResultIsHeardAndShowsItsParticles() {
        place.steam(8);
        place.stone(6);
        run(level(rule(STONE, List.of(), 3, 0, new Reaction.PutBlock("a:ash", true), new Reaction.Particles("a:spark", 4), null)), 5);
        assertEquals(CellAccess.gas(STEAM, 5), place.at(5));
        assertEquals(List.of("put a:ash at 6", "4 a:spark at 5", "minecraft:block_activate at 5"), place.said);
    }

    @Test
    void aFluidInTheReactingCellIsHeardAsOne() {
        place.steam(8);
        place.stone(6);
        run(level(rule(STONE, Reaction.ALL, new Reaction.PutFluid("a:brine", false))), 5);
        assertEquals(List.of("put a:brine at 5", "minecraft:fluid_place at 5"), place.said);
    }

    @Test
    void aVibrationCanBeChosenOrLeftOut() {
        place.steam(8);
        place.stone(6);
        run(level(rule(STONE, List.of(), 1, 0, null, null, "minecraft:resonate_7")), 5);
        assertEquals(List.of("minecraft:resonate_7 at 5"), place.said);
        place.said.clear();
        run(level(rule(STONE, List.of(), 1, 0, null, null, Reaction.SILENT)), 5);
        assertEquals(List.of(), place.said);
        assertEquals(CellAccess.gas(STEAM, 6), place.at(5));
    }

    @Test
    void aFullPartnerIsNoPartnerUnlessTheRuleFlips() {
        place.steam(8);
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 8));
        run(level(rule(FUME, 3, new Reaction.MakeGas("a:smoke", 0, 0, true, false))), 5);
        assertEquals(0, place.writes);
        run(level(rule(FUME, 3, new Reaction.MakeGas("a:smoke", 0, 0, true, true))), 5);
        assertEquals(CellAccess.gas(SMOKE, 8), place.at(5));
        assertEquals(CellAccess.gas(1, 8), place.at(6));
    }

    @Test
    void aFullPartnerLeavesTheTurnToOneWithRoom() {
        place.east = 8;
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 8));
        place.cells.put(Pos.of(7, 5, 5), CellAccess.gas(STEAM, 8));
        place.cells.put(Pos.of(8, 5, 5), CellAccess.gas(1, 8));
        run(level(rule(FUME, 3, new Reaction.MakeGas("a:smoke", 0, 0, true, false))), 7);
        assertEquals(CellAccess.gas(STEAM, 5), place.at(7));
        assertEquals(CellAccess.gas(SMOKE, 3), place.at(5), "the smoke belongs beside the partner to the west");
    }

    @Test
    void aProductGoesFromThePartnerIntoTheCellTheRuleEmpties() {
        place.steam(8);
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 8));
        run(level(rule(FUME, Reaction.ALL, new Reaction.MakeGas("a:smoke", 0, 0, true, false))), 5);
        assertEquals(CellAccess.gas(SMOKE, 8), place.at(5));
    }

    @Test
    void theCellARuleEmptiesIsCountedOnceWhenItMakesTheSameGasAgain() {
        place.steam(5);
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 8));
        final Reaction twice = rule(FUME, Reaction.ALL, new Reaction.MakeGas("a:steam", 0, 2, true, false));
        run(level(twice), 5);
        assertEquals(0, place.writes, "ten layers have no room in one cell");
        place.steam(4);
        run(level(twice), 5);
        assertEquals(CellAccess.gas(STEAM, 8), place.at(5), "eight have");
    }

    @Test
    void aConditionIsReadWhereTheGasReacts() {
        place.steam(8);
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 4));
        final Reaction r = rule(FUME, List.of(Condition.DAY), 2, 3, null, null, null);
        place.sunny = 6;
        run(level(r), 6);
        run(level(r), 5);
        assertEquals(0, place.writes);
        place.sunny = 5;
        run(level(r), 6);
        assertEquals(CellAccess.gas(STEAM, 6), place.at(5));
        assertEquals(CellAccess.gas(1, 1), place.at(6));
        run(level(r), 5);
        assertEquals(CellAccess.gas(STEAM, 4), place.at(5));
        assertEquals(CellAccess.AIR, place.at(6));
    }

    /** Told that the reacting gas is gone, while the partner has yet to lose its share. */
    @Test
    void aBlockToldOfAReactionCannotTakeThePartner() {
        place.steam(2);
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 4));
        final GasLevel level = level(rule(FUME, List.of(), 2, 3, null, null, null));
        final List<Integer> taken = new ArrayList<>();
        place.told = () -> taken.add(level.take(6, 5, 5, 4, 1));
        run(level, 5);
        // The second write is the partner's own, and nothing is left to write after it.
        assertEquals(List.of(0, 1), taken);
        assertEquals(CellAccess.AIR, place.at(6));
    }

    /** Whichever of the two cells is updated: the product counts on the cell that the rule empties, and on those around the partner. */
    @Test
    void whatIsToldOfAReactionCannotFillTheRoomItsProductNeeds() {
        for (final int updated : new int[] {5, 6}) {
            for (final int filled : new int[] {5, 7}) {
                place.east = 7;
                place.steam(1);
                place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(SMOKE, 8));
                place.cells.put(Pos.of(7, 5, 5), filled == 7 ? CellAccess.AIR : CellAccess.gas(SMOKE, 8));
                final GasLevel level = level(rule(new Reaction.OfGas("a:smoke"), 1, new Reaction.MakeGas("a:smoke", 0, 0, true, false)));
                final List<Integer> left = new ArrayList<>();
                place.told = () -> {
                    if (left.isEmpty()) {
                        left.add(level.add(filled, 5, 5, 1, 8, 1));
                    }
                };
                run(level, updated);
                place.told = null;
                assertEquals(List.of(8), left, "cell " + filled + " took gas while " + updated + " was updated");
                assertEquals(filled == 7 ? 9 : 17, CellAccess.layersOf(place.at(5)) + CellAccess.layersOf(place.at(6)) + CellAccess.layersOf(place.at(7)));
            }
        }
    }

    /** A block that puts gas into the cell just emptied, before the rule's block is refused, would keep the gas from coming back. */
    @Test
    void theCellAReactionMayHaveToFillAgainIsClosed() {
        place.steam(4);
        place.stone(6);
        place.refuses = true;
        final GasLevel level = level(rule(STONE, Reaction.ALL, new Reaction.PutBlock("a:ice", true)));
        place.told = () -> level.add(5, 5, 5, 1, 8, 1);
        run(level, 5);
        assertEquals(CellAccess.gas(STEAM, 4), place.at(5));
    }

    /** Its last write leaves the reacting cell as it is, so what is told of it may take what was made there. */
    @Test
    void whatAReactionMakesInItsPlaceIsOpenAtOnce() {
        for (final boolean flips : new boolean[] {false, true}) {
            place.steam(4);
            place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(1, 8));
            final GasLevel level = level(rule(FUME, flips ? 3 : Reaction.ALL, new Reaction.MakeGas("a:smoke", 0, 0, flips, flips)));
            final List<Integer> taken = new ArrayList<>();
            place.told = () -> taken.add(level.take(5, 5, 5, 4, 1));
            run(level, 5);
            assertEquals(4, taken.getFirst(), flips ? "turned in its place" : "made in its place");
            assertEquals(CellAccess.AIR, place.at(5));
        }
    }

    @Test
    void aBlastMarksOnlyTheGasThatIsThere() {
        place.steam(2);
        final GasLevel level = level(rule(STONE, List.of(), Reaction.ALL, 0, null, new Reaction.Explosion(1, 8, true, true), null));
        assertEquals(LongArrayList.of(Pos.of(5, 5, 5)), level.exploded(LongArrayList.of(Pos.of(5, 5, 5), Pos.of(6, 5, 5)), 1));
        place.cells.remove(Pos.of(5, 5, 5));
        new GasEngine(() -> 0.5).tick(List.of(level), 1);
        place.steam(2);
        run(level, 5);
        assertEquals(List.of(), place.said, "gas that came later went off");
    }

    @Test
    void aBlastSetsOffTheFirstExplosionOfAGas() {
        place.steam(2);
        final GasLevel level = level(
                rule(STONE, List.of(), Reaction.ALL, 0, null, new Reaction.Explosion(1, 8, true, true), null),
                rule(STONE, List.of(), Reaction.ALL, 0, null, new Reaction.Explosion(3, 8, true, true), null));
        level.exploded(LongArrayList.of(Pos.of(5, 5, 5)), 1);
        new GasEngine(() -> 0.5).tick(List.of(level), 1);
        assertEquals(List.of("explosion of 2.0 at 5"), place.said);
    }

    @Test
    void aBlastSetsOffARuleWhoseProductBelongsAtAPartner() {
        place.steam(4);
        final GasLevel level = level(rule(FUME, List.of(), Reaction.ALL, 0, new Reaction.MakeGas("a:smoke", 0, 0, true, false),
                new Reaction.Explosion(1, 8, true, true), null));
        assertEquals(LongArrayList.of(Pos.of(5, 5, 5)), level.exploded(LongArrayList.of(Pos.of(5, 5, 5)), 1));
        new GasEngine(() -> 0.5).tick(List.of(level), 1);
        assertEquals(List.of("explosion of 4.0 at 5"), place.said);
        assertEquals(CellAccess.gas(SMOKE, 4), place.at(5), "with no partner it stays where the gas was");
    }

    @Test
    void aBlastNeedsNoRoomForWhatTheRuleMakes() {
        place.steam(4);
        place.east = 5;
        final GasLevel level = level(rule(FUME, List.of(), 3, 0, new Reaction.MakeGas("a:smoke", 0, 0, true, false),
                new Reaction.Explosion(1, 8, true, true), null));
        level.exploded(LongArrayList.of(Pos.of(5, 5, 5)), 1);
        new GasEngine(() -> 0.5).tick(List.of(level), 1);
        assertEquals(List.of("explosion of 3.0 at 5"), place.said);
        assertEquals(CellAccess.gas(STEAM, 1), place.at(5));
    }

    @Test
    void anExplosionIsNoStrongerThanItsRuleAllows() {
        place.steam(8);
        place.stone(6);
        run(level(rule(STONE, List.of(), Reaction.ALL, 0, null, new Reaction.Explosion(3, 7, true, true), null)), 5);
        assertEquals(List.of("explosion of 7.0 at 5"), place.said);
    }

    @Test
    void aBlastWakesTheGasBelowItsSides() {
        place.cells.put(Pos.of(6, 5, 5), CellAccess.gas(STEAM, 2));
        final GasLevel level = level();
        assertEquals(LongArrayList.of(), level.exploded(LongArrayList.of(Pos.of(5, 6, 5)), 1));
        assertEquals(1, level.queued());
    }

    /** Stone all round a row of cells along x, from 5 5 5 to {@link #east}. */
    private static final class Place extends NoSurroundings implements CellAccess {
        final Map<Long, Integer> cells = new HashMap<>();
        final List<String> said = new ArrayList<>();
        int writes;
        Runnable told;
        boolean refuses;
        boolean cannot;
        int sunny = -1;
        int east = 6;
        private int stone = -1;

        void steam(final int layers) {
            cells.put(Pos.of(5, 5, 5), CellAccess.gas(STEAM, layers));
        }

        void stone(final int x) {
            stone = x;
        }

        int at(final int x) {
            return cells.getOrDefault(Pos.of(x, 5, 5), AIR);
        }

        @Override
        public int read(final int x, final int y, final int z) {
            return x < 5 || x > east || y != 5 || z != 5 || x == stone ? BLOCKED : at(x);
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            assertEquals(read(x, y, z), had);
            writes++;
            cells.put(Pos.of(x, y, z), cell);
            if (told != null) {
                final Runnable once = told;
                told = null;
                once.run();
                told = once;
            }
            return true;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            return false;
        }

        @Override
        public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
            return x == stone && y == 5 && z == 5;
        }

        @Override
        public boolean holds(final int x, final int y, final int z, final Condition condition) {
            return x == sunny;
        }

        @Override
        public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
            return !cannot;
        }

        @Override
        public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
            if (refuses) {
                return false;
            }
            said.add("put " + (result instanceof final Reaction.PutBlock b ? b.block() : ((Reaction.PutFluid) result).fluid()) + " at " + x);
            return true;
        }

        @Override
        public void explode(final int x, final int y, final int z, final double power, final boolean fire, final boolean breaksBlocks) {
            said.add("explosion of " + power + " at " + x);
        }

        @Override
        public void particles(final int x, final int y, final int z, final String particle, final int count) {
            said.add(count + " " + particle + " at " + x);
        }

        @Override
        public void vibrate(final int x, final int y, final int z, final String event) {
            said.add(event + " at " + x);
        }
    }
}
