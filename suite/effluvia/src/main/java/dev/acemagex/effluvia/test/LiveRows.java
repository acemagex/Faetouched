package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.api.GasCell;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.GasMedium;
import dev.acemagex.effluvia.world.GasTable;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Medium;
import dev.acemagex.heddle.api.MediumReading;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The rows in which the real engine runs the test gases, over several ticks. */
final class LiveRows {

    /** Well above the other rows' scene, in the same chunk. */
    static final BlockPos AT = CloudRows.SPOT.above(40);
    private static final long NOT_WAITING = -1;

    private LiveRows() {
    }

    // --- A scene of steps ---

    interface Step {
        void run(ServerLevel level);
    }

    private record Later(int ticks, Step step) {
    }

    /** Steps with a wait before each. The first that throws ends the row as a failure, the setup included. */
    static final class Scene implements Predicate<MinecraftServer> {
        private final String name;
        private final String says;
        private final Deque<Later> steps = new ArrayDeque<>();
        private final List<Consumer<? extends Event>> ears = new ArrayList<>();
        private int waited;
        private boolean started;

        Scene(final String name, final String says) {
            this.name = name;
            this.says = says;
        }

        Scene then(final int ticks, final Step step) {
            steps.add(new Later(ticks, step));
            return this;
        }

        <E extends Event> void listen(final Class<E> type, final Consumer<E> to) {
            ears.add(to);
            NeoForge.EVENT_BUS.addListener(type, to);
        }

        @Override
        public boolean test(final MinecraftServer server) {
            final ServerLevel level = server.overworld();
            if (!started) {
                CloudRows.hold(level);
                if (!CloudRows.ready(level) && waited++ < 600) {
                    return false;
                }
                started = true;
                waited = 0;
                clear(level);
            }
            if (waited++ < steps.element().ticks) {
                return false;
            }
            waited = 0;
            try {
                steps.remove().step.run(level);
            } catch (final RuntimeException e) {
                return end(level, s -> {
                    throw e;
                });
            }
            return steps.isEmpty() && end(level, s -> says);
        }

        private boolean end(final ServerLevel level, final TestCommand.Check result) {
            ears.forEach(NeoForge.EVENT_BUS::unregister);
            clear(level);
            TestCommand.say(name, result, level.getServer());
            return true;
        }
    }

    private static void clear(final ServerLevel level) {
        fill(level, AT.offset(-6, -3, -3), AT.offset(7, 7, 3), Blocks.AIR);
    }

    private static void fill(final ServerLevel level, final BlockPos from, final BlockPos to, final Block block) {
        for (final BlockPos p : BlockPos.betweenClosed(from, to)) {
            level.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** A closed glass box around the cells from {@link #AT} to {@code last}. */
    static void box(final ServerLevel level, final BlockPos last) {
        fill(level, AT.offset(-1, -1, -1), last.offset(1, 1, 1), Blocks.GLASS);
        fill(level, AT, last, Blocks.AIR);
    }

    static int layers(final ServerLevel level, final BlockPos pos, final Block cloud) {
        final BlockState state = level.getBlockState(pos);
        return state.is(cloud) ? state.getValue(CloudBlock.LAYERS) : 0;
    }

    private static GasLevel gas(final ServerLevel level) {
        return GasService.INSTANCE.of(level);
    }

    // --- Heddle's medium ---

    /** Another mod's way in: through Heddle alone, into a closed cell. */
    static Predicate<MinecraftServer> medium() {
        return new Scene("medium", "Heddle hands gas in and reads it back, whole layers only")
                .then(0, level -> {
                    final Medium medium = HeddleApi.medium();
                    require(medium.engine().filter(GasMedium.ID::equals).isPresent(), "the engine that answers is " + medium.engine());
                    box(level, AT);
                    require(emit(level, Fluids.WATER, 5000, FluidAction.SIMULATE).equals(Emission.stored(1000)), "a closed cell did not offer room for 1000 mB");
                    require(layers(level, AT, TestClouds.RISING.get()) == 0, "asking placed gas");
                    require(medium.read(level, AT).equals(MediumReading.EMPTY), "an empty cell read as " + medium.read(level, AT));
                    require(emit(level, Fluids.WATER, 124, FluidAction.EXECUTE).equals(Emission.NONE), "less than a layer was taken");
                    require(emit(level, Fluids.FLOWING_WATER, 1000, FluidAction.EXECUTE).equals(Emission.NONE), "a fluid that is no gas was taken");
                    require(emit(level, Fluids.WATER, 300, FluidAction.EXECUTE).equals(Emission.stored(250)), "300 mB did not go in as 250");
                    require(layers(level, AT, TestClouds.RISING.get()) == 2, "250 mB made " + level.getBlockState(AT));
                    final MediumReading now = medium.read(level, AT);
                    require(now.total() == 250 && now.contents().getFirst().is(Fluids.WATER) && !now.stored(), "the cell read as " + now);
                    require(medium.simulating(level, AT), "a chunk that ticks is not simulated");
                    require(!medium.simulating(level, AT.offset(100000, 0, 0)), "a chunk that is not loaded is simulated");
                });
    }

    /** The api a script calls, in a closed cell. */
    static Scene api() {
        return new Scene("api", "gas goes in, is read and is taken by the api, by its id")
                .then(0, level -> {
                    box(level, AT);
                    require(EffluviaApi.gasAt(level, AT) == null && EffluviaApi.layersAt(level, AT) == 0, "an empty cell holds " + EffluviaApi.gasAt(level, AT));
                    require(EffluviaApi.gasAt(level, AT.below()) == null && EffluviaApi.layersAt(level, AT.below()) == 0, "a glass block holds gas");
                    require(EffluviaApi.add(level, AT, "effluvia_test:rising", 20) == 8, "a closed cell did not take 8 of 20 layers");
                    require("effluvia_test:rising".equals(EffluviaApi.gasAt(level, AT)), "the cell holds " + EffluviaApi.gasAt(level, AT));
                    require(EffluviaApi.take(level, AT, 3) == 3 && EffluviaApi.layersAt(level, AT) == 5, "3 of 8 layers taken left " + EffluviaApi.layersAt(level, AT));
                    require(EffluviaApi.add(level, AT, "effluvia_test:rising", -1) == 0 && EffluviaApi.layersAt(level, AT) == 5, "less than nothing was put in");
                    require(EffluviaApi.take(level, AT, 9) == 5 && level.getBlockState(AT).isAir(), "the cell was not emptied");
                    try {
                        EffluviaApi.add(level, AT, "effluvia_test:none", 1);
                    } catch (final IllegalArgumentException expected) {
                        return;
                    }
                    require(false, "a gas that is not there was accepted");
                });
    }

    /** What another mod's fan calls, in a closed shaft of four cells in which gas would rise. */
    static Scene fan() {
        final String gas = "effluvia_test:rising";
        final BlockPos top = AT.above(3);
        final BlockPos side = AT.west();
        return new Scene("fan", "a cell says what it is, gas is moved into exactly one, and stays while it is held")
                .then(0, level -> {
                    box(level, top);
                    require(EffluviaApi.cellAt(level, AT).equals(GasCell.OPEN), "air reads as " + EffluviaApi.cellAt(level, AT));
                    require(EffluviaApi.cellAt(level, side).equals(GasCell.BLOCKED), "glass reads as " + EffluviaApi.cellAt(level, side));
                    level.setBlock(side, Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
                    require(EffluviaApi.cellAt(level, side).equals(GasCell.THROUGH), "leaves read as " + EffluviaApi.cellAt(level, side));
                    level.setBlock(side, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
                    require(EffluviaApi.cellAt(level, AT.offset(100000, 0, 0)).equals(GasCell.BLOCKED), "a chunk that is not loaded is open");
                    EffluviaApi.add(level, AT, gas, 5);
                    require(EffluviaApi.move(level, AT, side, 5) == 0, "gas was moved into glass");
                    require(EffluviaApi.move(level, AT, AT.above(2), 3) == 3, "3 of 5 layers were not moved");
                    require(EffluviaApi.cellAt(level, AT).equals(GasCell.of(gas, 2)), "of 5 layers, 3 of them moved, there is left " + EffluviaApi.cellAt(level, AT));
                    require(EffluviaApi.cellAt(level, AT.above(2)).equals(GasCell.of(gas, 3)), "3 layers came as " + EffluviaApi.cellAt(level, AT.above(2)));
                    EffluviaApi.hold(level, AT, level.getGameTime() + 40);
                })
                .then(30, level -> {
                    require(EffluviaApi.layersAt(level, AT) == 2, "held gas went, and left " + EffluviaApi.layersAt(level, AT));
                    require(EffluviaApi.layersAt(level, top) == 3, "the moved gas did not rise on: " + EffluviaApi.cellAt(level, top));
                })
                .then(50, level -> {
                    require(EffluviaApi.layersAt(level, top) == 5, "gas whose hold ran out did not go on: " + EffluviaApi.cellAt(level, AT));
                    require(EffluviaApi.move(level, top, AT, 8) == 5, "5 layers were not moved back");
                    EffluviaApi.hold(level, AT, level.getGameTime() + 100000);
                })
                .then(30, level -> {
                    require(EffluviaApi.layersAt(level, AT) == 5, "gas held for long went");
                    EffluviaApi.release(level, AT);
                })
                .then(40, level -> require(EffluviaApi.layersAt(level, top) == 5, "gas that was let go did not rise: " + EffluviaApi.cellAt(level, AT)));
    }

    private static Emission emit(final ServerLevel level, final Fluid fluid, final int mb, final FluidAction action) {
        return HeddleApi.medium().emit(level, AT, new FluidStack(fluid, mb), action);
    }

    private static long due(final ServerLevel level, final BlockPos pos) {
        return gas(level).dueAt(pos.getX(), pos.getY(), pos.getZ(), NOT_WAITING);
    }

    private static void command(final ServerLevel level, final BlockPos pos, final String block) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),
                "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
    }

    // --- Rows ---

    /** The cloud is let out into a closed room: one left rising would still change the chunk while the next row plays. */
    static Scene runs() {
        final Block cloud = TestClouds.RISING.get();
        final BlockPos top = AT.above(3);
        final BlockPos roof = top.above();
        final BlockPos upper = roof.above();
        return new Scene("runs", "gas placed by /setblock rises to the roof whole, and rises on when /setblock opens it")
                .then(1, level -> {
                    box(level, upper);
                    level.setBlock(roof, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
                    command(level, AT, "effluvia:test_rising[layers=5]");
                })
                .then(60, level -> {
                    require(layers(level, top, cloud) == 5, "after 60 ticks the roof cell holds " + layers(level, top, cloud) + " layers, not 5");
                    require(level.getBlockState(AT).isAir(), "gas is left where it was placed");
                    require(due(level, top) == NOT_WAITING, "gas at rest still waits for an update");
                    command(level, roof, "minecraft:air");
                })
                .then(40, level -> {
                    require(level.getBlockState(top).isAir(), "with the roof open, " + level.getBlockState(top) + " is still there");
                    require(layers(level, upper, cloud) == 5, "above the open roof there are " + layers(level, upper, cloud) + " layers, not 5");
                });
    }

    /** One layer in a closed tunnel, asleep. A block broken or placed that does not touch it must wake it all the same. */
    static Scene hands() {
        final BlockPos hole = AT.offset(3, 1, 0);
        return new Scene("hands", "a block placed near resting gas wakes it, and a roof broken three cells away lets it out")
                .then(1, level -> {
                    box(level, AT.east(4));
                    level.setBlock(AT, TestClouds.RISING.get().defaultBlockState(), Block.UPDATE_ALL);
                })
                .then(40, level -> {
                    require(layers(level, AT, TestClouds.RISING.get()) == 1, "the gas did not stay in its corner");
                    require(due(level, AT) == NOT_WAITING, "gas at rest still waits for an update");
                    final FakePlayer player = FakePlayerFactory.getMinecraft(level);
                    final ItemStack stone = new ItemStack(Items.STONE);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stone);
                    stone.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(AT.above()), Direction.UP, AT.above(), false)));
                    require(level.getBlockState(AT.above(2)).is(Blocks.STONE), "the stone was not placed");
                    require(due(level, AT) != NOT_WAITING, "a block placed two cells above woke nothing");
                })
                .then(40, level -> {
                    require(due(level, AT) == NOT_WAITING, "the gas did not come to rest again");
                    require(FakePlayerFactory.getMinecraft(level).gameMode.destroyBlock(hole), "the roof was not broken");
                    require(due(level, AT) != NOT_WAITING, "a block broken three cells away woke nothing");
                })
                .then(80, level -> require(level.getBlockState(AT).isAir(), "the gas never left through the hole"));
    }

    static Scene inside() {
        final AtomicInteger hits = new AtomicInteger();
        final Pig[] pig = new Pig[1];
        final Scene scene = new Scene("inside", "a pig in a cloud is poisoned, and hurt once in 30 ticks");
        return scene
                .then(1, level -> {
                    box(level, AT.above());
                    pig[0] = EntityType.PIG.spawn(level, AT, MobSpawnType.COMMAND);
                    require(pig[0] != null, "no pig");
                    // Enough to outlast the poison as well.
                    pig[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                    pig[0].setHealth(100);
                    scene.listen(LivingIncomingDamageEvent.class, e -> {
                        if (e.getEntity() == pig[0] && e.getSource().is(DamageTypes.HOT_FLOOR)) {
                            hits.incrementAndGet();
                        }
                    });
                    level.setBlock(AT, TestClouds.SINKING.get().defaultBlockState().setValue(CloudBlock.LAYERS, 4), Block.UPDATE_ALL);
                })
                .then(100, level -> {
                    final boolean poisoned = pig[0].hasEffect(MobEffects.POISON);
                    final float health = pig[0].getHealth();
                    pig[0].discard();
                    require(poisoned, "the pig is not poisoned");
                    require(health < 100, "the pig was not hurt");
                    require(hits.get() == 3 || hits.get() == 4, hits + " hits in 100 ticks, not 3 or 4");
                });
    }

    static Scene chain() {
        final AtomicInteger blasts = new AtomicInteger();
        final Block burning = TestClouds.BURNING.get();
        final Scene scene = new Scene("chain", "a blast clears a cloud, spares three that explode, and each of those goes off by itself");
        return scene
                .then(1, level -> {
                    for (int i = 0; i < 3; i++) {
                        level.setBlock(AT.east(i), burning.defaultBlockState().setValue(CloudBlock.LAYERS, 8), Block.UPDATE_ALL);
                    }
                    level.setBlock(AT.east().south(), TestClouds.SINKING.get().defaultBlockState(), Block.UPDATE_ALL);
                    final Vec3 middle = Vec3.atCenterOf(AT.east().above());
                    level.explode(null, middle.x, middle.y, middle.z, 2, Level.ExplosionInteraction.TNT);
                    require(level.getBlockState(AT.east().south()).isAir(), "the blast did not clear a cloud that does not explode");
                    for (int i = 0; i < 3; i++) {
                        require(layers(level, AT.east(i), burning) == 8, "the blast cleared a cloud that explodes: cell " + i);
                    }
                    scene.listen(ExplosionEvent.Detonate.class, e -> blasts.incrementAndGet());
                })
                .then(10, level -> {
                    for (int i = 0; i < 3; i++) {
                        require(level.getBlockState(AT.east(i)).isAir(), "a cloud set alight is still there: cell " + i);
                    }
                    require(blasts.get() == 3, blasts + " explosions followed, not 3");
                });
    }

    /** What a player wakes between two ticks is in the table before the next one starts, and a look at resting gas saves nothing. */
    static Scene between() {
        final BlockPos woken = AT.above(6);
        final long[] listed = new long[1];
        final boolean[] look = new boolean[1];
        final Scene scene = new Scene("between", "a cell woken between two ticks is saved before the next, and looking at resting gas saves nothing");
        return scene
                .then(1, level -> {
                    box(level, AT);
                    level.setBlock(AT, TestClouds.RISING.get().defaultBlockState().setValue(CloudBlock.LAYERS, 8), Block.UPDATE_ALL);
                    // This row's steps run after the service's tick, and its ears after the service's.
                    scene.listen(ServerTickEvent.Pre.class, e -> {
                        if (listed[0] == 0) {
                            listed[0] = ChunkTables.read(level.getChunkAt(woken)).due(GasTable.cell(woken.getX(), woken.getY(), woken.getZ()), NOT_WAITING);
                        }
                    });
                    scene.listen(LevelTickEvent.Post.class, e -> {
                        if (look[0] && e.getLevel() == level) {
                            look[0] = false;
                            gas(level).wake(AT.getX(), AT.getY(), AT.getZ(), level.getGameTime());
                        }
                    });
                    gas(level).wake(woken.getX(), woken.getY(), woken.getZ(), level.getGameTime() + 5000);
                })
                .then(40, level -> {
                    require(listed[0] > level.getGameTime(), "the cell was not in the table before the next tick: " + listed[0]);
                    require(due(level, AT) == NOT_WAITING, "gas at rest still waits for an update");
                    level.getChunkAt(AT).setUnsaved(false);
                    look[0] = true;
                })
                .then(0, level -> {
                    require(!look[0], "nobody looked at the gas");
                    require(due(level, AT) == NOT_WAITING, "the gas looked at still waits");
                    require(!level.getChunkAt(AT).isUnsaved(), "the chunk is to be saved again, and nothing in it changed");
                });
    }

    /** One chamber of the test rig, built twice, opened and taken away, all by its commands. */
    static Scene rig() {
        final BlockPos corner = AT.west(3);
        final BlockPos gas = corner.offset(1, 1, 1);
        final BlockPos partner = gas.offset(1, 1, 0);
        final BlockPos divider = gas.above();
        final String build = "rig rule effluvia_test:freeze";
        return new Scene("rig", "a chamber is built with its gas asleep, reacts once its red block goes, and is cleared; the next build takes it away, and a rig that is gone is left alone")
                .then(1, level -> {
                    effluvia(level, corner.east(5), build);
                    effluvia(level, corner, build);
                    require(level.getBlockState(gas.east(5)).isAir(), "the rig before it still stands");
                    effluvia(level, corner, build);
                    require(layers(level, gas, TestClouds.RISING.get()) == 8, "no full cell of gas: " + level.getBlockState(gas));
                    require(level.getFluidState(partner).isSource(), "no water: " + level.getBlockState(partner));
                    require(level.getBlockState(divider).is(Blocks.RED_STAINED_GLASS), "no red block: " + level.getBlockState(divider));
                    require(level.getBlockState(divider.north()).is(Blocks.LIGHT), "no gap before the red block: " + level.getBlockState(divider.north()));
                    require(due(level, gas) == NOT_WAITING, "the gas is awake");
                    require(signs(level) == 1, signs(level) + " signs, not 1");
                })
                .then(40, level -> {
                    require(layers(level, gas, TestClouds.RISING.get()) == 8, "gas left its cell with the chamber shut");
                    require(level.getBlockState(partner).is(Blocks.WATER), "the water froze with the chamber shut");
                    command(level, divider, "minecraft:air");
                })
                .then(40, level -> {
                    require(level.getBlockState(partner).is(Blocks.ICE), "the water did not freeze: " + level.getBlockState(partner));
                    command(level, corner.above(), "minecraft:stone");
                    effluvia(level, corner, "rig clear");
                    require(level.getBlockState(partner).is(Blocks.ICE), "a rig whose corner is gone was cleared all the same");
                    effluvia(level, corner, "rig clear force");
                    require(BlockPos.betweenClosedStream(corner, corner.offset(3, 4, 2)).allMatch(p -> level.getBlockState(p).isAir()), "something is left of the rig");
                    require(signs(level) == 0, "its sign is left");
                    level.setBlock(gas, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    effluvia(level, corner, "rig clear force");
                    require(level.getBlockState(gas).is(Blocks.STONE), "a rig cleared once was cleared again");
                    effluvia(level, corner, "put effluvia_test:rising 5");
                    require(layers(level, corner.west(3).above(3), TestClouds.RISING.get()) == 5, "put placed no 5 layers above");
                });
    }

    /** From where the rig's corner comes to stand at this place. */
    private static void effluvia(final ServerLevel level, final BlockPos corner, final String what) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),
                "execute positioned " + (corner.getX() - 3) + " " + corner.getY() + " " + corner.getZ() + " run effluvia " + what);
    }

    private static int signs(final ServerLevel level) {
        return level.getEntities(EntityType.TEXT_DISPLAY, new AABB(AT).inflate(8), e -> e.getTags().contains("effluvia_rig")).size();
    }

    /** A cell waiting far ahead must still wait after the data is loaded anew, in a level that has the new rules. */
    static Scene keep() {
        final long[] due = new long[1];
        final GasLevel[] before = new GasLevel[1];
        return new Scene("keep", "a data load gives the level new rules and keeps the cell that waits")
                .then(1, level -> {
                    due[0] = level.getGameTime() + 5000;
                    before[0] = gas(level);
                    before[0].wake(AT.getX(), AT.getY(), AT.getZ(), due[0]);
                    level.getServer().reloadResources(level.getServer().getPackRepository().getSelectedIds()).join();
                })
                .then(3, level -> {
                    require(gas(level) != before[0], "the level still runs the old rules");
                    require(due(level, AT) == due[0], "the cell is due at " + due(level, AT) + ", not " + due[0]);
                });
    }
}
