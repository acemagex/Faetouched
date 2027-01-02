package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.WakeSink;
import dev.acemagex.effluvia.cloud.Wakes;
import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.engine.Gas;
import dev.acemagex.effluvia.engine.GasEngine;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.engine.Rules;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.WorldCells;
import dev.acemagex.effluvia.world.WorldSurroundings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** The rows on what reactions do to real blocks. Each scene is one cloud of 8 layers with its partner to the east. */
final class ReactionRows {

    private static final String GAS = "effluvia_test:rising";
    private static final BlockPos SPOT = CloudRows.SPOT;
    private static final BlockPos PARTNER = SPOT.east();

    private ReactionRows() {
    }

    // --- Making a scene ---

    private static Reaction rule(final Reaction.Partner with, final int consume, final Reaction.Result result, final Reaction.Burst burst, final int bleach) {
        return new Reaction("effluvia_test:row", 1, GAS, with == null ? List.of() : List.of(with), with == null ? List.of(Condition.ALWAYS) : List.of(),
                1, 1, consume, 0, result, burst, false, null, bleach);
    }

    private static Reaction.Partner block(final String ref, final Map<String, String> state, final boolean growing) {
        return new Reaction.OfBlock(ref, state, growing);
    }

    private static WorldSurroundings around(final ServerLevel level) {
        return new WorldSurroundings(level, List.of(
                new Definitions.Bleach("effluvia_test:wool", 1, "#minecraft:wool", "minecraft:white_wool", Set.of("minecraft:black_wool")),
                new Definitions.Bleach("effluvia_test:chest", 2, "minecraft:chest", "minecraft:white_wool", Set.of())), s -> s.is(GasService.SKY_SHADE));
    }

    /** Puts the cloud and its partner in place, updates the cloud once and gives the layers left in its cell, or -1 if it holds no gas. */
    private static int react(final ServerLevel level, final Reaction reaction, final BlockState partner) {
        final Gas motion = new Gas(GAS, true, -1000, 2, 0, Gas.NO_CEILING, Map.of(), 0);
        final Definitions d = new Definitions(List.of(new GasFile(GAS, "effluvia:test_rising", "minecraft:water", motion, null, List.of())),
                List.of(reaction), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        final WorldCells cells = new WorldCells(level, List.of(TestClouds.RISING.get()), s -> false, gas -> Blocks.WATER.defaultBlockState());
        final GasLevel gas = new GasLevel(cells, around(level), Rules.of(d), "minecraft:overworld", level.getMinBuildHeight(), level.getMaxBuildHeight() - 1, false);
        cells.write(SPOT.getX(), SPOT.getY(), SPOT.getZ(), CellAccess.gas(0, 8), CellAccess.AIR);
        level.setBlock(PARTNER, partner, Block.UPDATE_ALL);
        // Held, so what is left of the cloud stays where it is.
        gas.hold(SPOT.getX(), SPOT.getY(), SPOT.getZ(), Long.MAX_VALUE);
        gas.wake(SPOT.getX(), SPOT.getY(), SPOT.getZ(), 1);
        new GasEngine(() -> 0).tick(List.of(gas), 1);
        final int cell = cells.read(SPOT.getX(), SPOT.getY(), SPOT.getZ());
        return cell < 0 ? -1 : CellAccess.layersOf(cell);
    }

    private static void expect(final ServerLevel level, final BlockPos pos, final BlockState state, final String when) {
        require(level.getBlockState(pos) == state, when + ": expected " + state + ", found " + level.getBlockState(pos));
    }

    // --- Rows ---

    static String blocks(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final Reaction freeze = rule(new Reaction.OfFluid("#minecraft:water", true), 2, new Reaction.PutBlock("minecraft:ice", true), null, 0);
        final List<String> heard = new ArrayList<>();
        final Consumer<VanillaGameEvent> ear = e -> {
            if (BlockPos.containing(e.getEventPosition()).equals(SPOT)) {
                heard.add(e.getVanillaEvent().getRegisteredName());
            }
        };
        CloudRows.clear(level);
        NeoForge.EVENT_BUS.addListener(VanillaGameEvent.class, ear);
        final int left;
        try {
            left = react(level, freeze, Blocks.WATER.defaultBlockState());
        } finally {
            NeoForge.EVENT_BUS.unregister(ear);
        }
        expect(level, PARTNER, Blocks.ICE.defaultBlockState(), "water beside the cloud");
        require(left == 6, "freezing used up " + (8 - left) + " layers, not 2");
        require(heard.equals(List.of("minecraft:block_activate")), "a changed block should give one block_activate, and gave " + heard);

        CloudRows.clear(level);
        final BlockState wet = Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        require(react(level, freeze, wet) == 8, "a waterlogged block counted as a source of water");
        expect(level, PARTNER, wet, "waterlogged stairs");

        CloudRows.clear(level);
        final BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST).setValue(BlockStateProperties.LIT, true);
        final Reaction snuff = rule(block("#minecraft:campfires", Map.of("lit", "true"), false), 1, new Reaction.SetState(Map.of("lit", "false")), null, 0);
        react(level, snuff, fire);
        expect(level, PARTNER, fire.setValue(BlockStateProperties.LIT, false), "a lit campfire");
        CloudRows.clear(level);
        require(react(level, snuff, fire.setValue(BlockStateProperties.LIT, false)) == 8, "a campfire that is out counted as lit");

        CloudRows.clear(level);
        react(level, rule(null, Reaction.ALL, new Reaction.PutFluid("minecraft:water", false), null, 0), Blocks.STONE.defaultBlockState());
        expect(level, SPOT, Blocks.WATER.defaultBlockState(), "a whole cell turned into water");
        CloudRows.clear(level);
        react(level, rule(null, Reaction.ALL, new Reaction.PutBlock("minecraft:snow_block", false), null, 0), Blocks.STONE.defaultBlockState());
        expect(level, SPOT, Blocks.SNOW_BLOCK.defaultBlockState(), "a whole cell turned into a block");
        CloudRows.clear(level);
        return "water freezes, a waterlogged block does not, a campfire keeps its facing when it goes out, a cell becomes water or snow, and freezing is heard once";
    }

    static String ticks(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        CloudRows.clear(level);
        level.setBlock(PARTNER.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), Block.UPDATE_ALL);
        final BlockState wheat = Blocks.WHEAT.defaultBlockState();
        final Reaction feed = rule(block("#minecraft:crops", Map.of(), true), 1, new Reaction.Tick(64), null, 0);
        require(react(level, feed, wheat) == 7, "wheat beside the cloud used up no gas");
        final BlockState grown = level.getBlockState(PARTNER);
        require(grown.is(Blocks.WHEAT) && grown.getValue(CropBlock.AGE) > 0, "64 random ticks left wheat at " + grown);
        level.setBlock(SPOT, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        require(react(level, feed, wheat.setValue(CropBlock.AGE, CropBlock.MAX_AGE)) == 8, "full-grown wheat was fed");
        CloudRows.clear(level);
        require(react(level, rule(new Reaction.OfFluid("minecraft:lava", false), 1, new Reaction.Tick(1), null, 0), Blocks.LAVA.defaultBlockState()) == 8,
                "a block that holds lava was given a random tick");
        CloudRows.clear(level);
        return "wheat grew to age " + grown.getValue(CropBlock.AGE) + "; full-grown wheat and lava are left alone";
    }

    static String bleach(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        CloudRows.clear(level);
        final BlockState red = Blocks.RED_WOOL.defaultBlockState();
        final BlockState black = Blocks.BLACK_WOOL.defaultBlockState();
        final BlockState chest = Blocks.CHEST.defaultBlockState();
        level.setBlock(SPOT.north(2), red, Block.UPDATE_ALL);
        level.setBlock(SPOT.north(3), red, Block.UPDATE_ALL);
        level.setBlock(SPOT.offset(2, 1, 0), red, Block.UPDATE_ALL);
        level.setBlock(SPOT.south(), black, Block.UPDATE_ALL);
        level.setBlock(SPOT.west(), chest, Block.UPDATE_ALL);
        final BlockPos cloud = SPOT.north(2).above();
        level.setBlock(cloud, TestClouds.SINKING.get().defaultBlockState(), Block.UPDATE_ALL);
        final List<BlockPos> woken = new ArrayList<>();
        final WakeSink engine = Wakes.sink((l, p) -> woken.add(p));
        try {
            react(level, rule(null, 1, null, null, 2), Blocks.STONE.defaultBlockState());
        } finally {
            Wakes.sink(engine);
        }
        require(!woken.contains(cloud), "bleaching a block woke the cloud beside it");
        expect(level, SPOT.north(2), Blocks.WHITE_WOOL.defaultBlockState(), "wool two blocks away");
        expect(level, SPOT.north(3), red, "wool past the radius");
        expect(level, SPOT.offset(2, 1, 0), red, "wool in the corner of the cube, outside the sphere");
        expect(level, SPOT.south(), black, "wool on the list of exceptions");
        expect(level, SPOT.west(), chest, "a chest");
        CloudRows.clear(level);
        return "wool in the sphere turns white and wakes no cloud; an exception and a chest stay";
    }

    static String bursts(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final BlockState glass = Blocks.GLASS.defaultBlockState();
        CloudRows.clear(level);
        react(level, rule(null, Reaction.ALL, null, new Reaction.Explosion(1, 3, false, false), 0), glass);
        expect(level, PARTNER, glass, "a flash that breaks nothing");
        CloudRows.clear(level);
        react(level, rule(null, Reaction.ALL, null, new Reaction.Explosion(1, 3, false, true), 0), glass);
        expect(level, PARTNER, Blocks.AIR.defaultBlockState(), "an explosion that breaks blocks");
        CloudRows.clear(level);
        return "one explosion breaks glass, the other does not";
    }

    static String conditions(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        CloudRows.clear(level);
        final WorldSurroundings here = around(level);
        require(here.holds(SPOT.getX(), SPOT.getY(), SPOT.getZ(), Condition.SKY), "no open sky over an empty place");
        level.setBlock(SPOT.above(3), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        require(here.holds(SPOT.getX(), SPOT.getY(), SPOT.getZ(), Condition.SKY), "plain glass counts as shade");
        level.setBlock(SPOT.above(3), Blocks.RED_STAINED_GLASS.defaultBlockState(), Block.UPDATE_ALL);
        require(!here.holds(SPOT.getX(), SPOT.getY(), SPOT.getZ(), Condition.SKY), "stained glass does not count as shade");
        CloudRows.clear(level);
        require(!here.holds(SPOT.getX(), SPOT.getY(), SPOT.getZ(), Condition.ULTRAWARM), "the overworld is ultrawarm");

        final ServerLevel nether = server.getLevel(Level.NETHER);
        require(nether != null, "there is no Nether");
        final WorldSurroundings there = around(nether);
        require(there.holds(0, 100, 0, Condition.ULTRAWARM), "the Nether is not ultrawarm");
        final BlockPos pos = new BlockPos(0, 100, 0);
        nether.setBlock(pos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
        there.put(0, 100, 0, new Reaction.PutFluid("minecraft:water", true));
        expect(nether, pos, Blocks.AIR.defaultBlockState(), "water put in the Nether");
        return "sky, stained glass and the Nether are told apart, and water dries up there";
    }

    /**
     * A chunk that is still being made, or has such a chunk beside it, must read as blocked, at once. A ticket is laid on
     * far chunks until both have been caught, each while its blocks already count as ticking.
     */
    static final class Making implements Predicate<MinecraftServer> {
        private static final TicketType<ChunkPos> TICKET = TicketType.create("effluvia_test", (a, b) -> Long.compare(a.toLong(), b.toLong()));
        private static final int TRIES = 20;
        private int tried;
        private ChunkPos middle;
        private boolean unmade;
        private boolean besideUnmade;

        @Override
        public boolean test(final MinecraftServer server) {
            final ServerLevel level = server.overworld();
            boolean waiting = false;
            if (middle != null) {
                try {
                    waiting = look(level);
                } catch (final RuntimeException e) {
                    return end(server, s -> {
                        throw e;
                    });
                }
            }
            if (unmade && besideUnmade) {
                return end(server, s -> "a chunk still being made and one beside it are blocked, and nothing waits for them");
            }
            if (waiting) {
                return false;
            }
            if (tried++ == TRIES) {
                return end(server, s -> {
                    throw new IllegalStateException("not caught in " + TRIES + " tries: a chunk being made " + unmade + ", a chunk beside one " + besideUnmade);
                });
            }
            drop(level);
            middle = new ChunkPos(CloudRows.CHUNK + 40 * tried, CloudRows.CHUNK);
            level.getChunkSource().addRegionTicket(TICKET, middle, 2, middle);
            return false;
        }

        private boolean end(final MinecraftServer server, final TestCommand.Check result) {
            drop(server.overworld());
            TestCommand.say("making", result, server);
            return true;
        }

        private void drop(final ServerLevel level) {
            if (middle != null) {
                level.getChunkSource().removeRegionTicket(TICKET, middle, 2, middle);
            }
        }

        /** Checks the nine chunks the ticket makes tick. True while one of them is not ready. */
        private boolean look(final ServerLevel level) {
            boolean waiting = false;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    final ChunkPos c = new ChunkPos(middle.x + dx, middle.z + dz);
                    final boolean made = isMade(level, c.x, c.z);
                    boolean allMade = made;
                    for (int s = 0; s < 9; s++) {
                        allMade &= isMade(level, c.x + s % 3 - 1, c.z + s / 3 - 1);
                    }
                    waiting |= !allMade;
                    final BlockPos pos = c.getMiddleBlockPosition(100);
                    if (allMade || !level.shouldTickBlocksAt(pos)) {
                        continue;
                    }
                    final int cell = CloudRows.cellsOf(level).read(pos.getX(), pos.getY(), pos.getZ());
                    require(isMade(level, c.x, c.z) == made, "reading a cell waited until its chunk was made");
                    require(cell == CellAccess.BLOCKED, "a chunk " + (made ? "beside one" : "") + " still being made reads as " + cell);
                    require(!around(level).matches(pos.getX(), pos.getY(), pos.getZ(), block("minecraft:air", Map.of(), false)), "a reaction found a partner there");
                    unmade |= !made;
                    besideUnmade |= made;
                }
            }
            return waiting;
        }

        private static boolean isMade(final ServerLevel level, final int x, final int z) {
            return level.getChunkSource().getChunkNow(x, z) != null;
        }
    }
}
