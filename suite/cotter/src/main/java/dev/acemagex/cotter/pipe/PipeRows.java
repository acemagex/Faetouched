package dev.acemagex.cotter.pipe;

import com.mojang.logging.LogUtils;
import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import dev.acemagex.cotter.Cotter;
import dev.acemagex.cotter.test.Scene;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.MediumReading;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The server rows about open pipe ends. Each fills the end of a pipe of Create's own, as its pipes do each tick; milk is
 * the gas, by the test data. Test only.
 */
public final class PipeRows {

    /** Longer than a second, in which each end has its turn. */
    private static final int A_TURN = 25;

    /** What {@code cotter_test}'s file says, which is not what the mod's own says. */
    private static final PipeRules OF_THE_PACK = new PipeRules(100, 900);

    /** One gas that Heddle's medium handed to the gas engine. */
    private record Handed(BlockPos cell, FluidStack gas, IFluidHandler.FluidAction action) { }

    private static final ResourceLocation ENGINE = Cotter.id("test_engine");
    private static final List<Handed> HANDED = new ArrayList<>();

    private PipeRows() {
    }

    /** A gas engine that writes down what it is handed, takes it all and keeps none: to every other row it is as good as no engine. */
    public static void registerHeddle(final RegisterHeddleEvent e) {
        try {
            e.mediumEngine(ENGINE, new MediumEngine() {
                @Override
                public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final IFluidHandler.FluidAction action) {
                    HANDED.add(new Handed(cell.immutable(), stack, action));
                    return Emission.ventedAll(stack.getAmount());
                }

                @Override
                public MediumReading read(final ServerLevel level, final BlockPos cell) {
                    return MediumReading.EMPTY;
                }

                @Override
                public boolean simulating(final ServerLevel level, final BlockPos cell) {
                    return false;
                }
            });
        } catch (final IllegalStateException ex) {
            LogUtils.getLogger().warn("Cotter: another gas engine answers, so the row \"heddle\" can't run: {}", ex.getMessage());
        }
    }

    public static void put(final Map<String, Consumer<Scene>> rows) {
        rows.put("asked", PipeRows::asked);
        rows.put("solid", PipeRows::solid);
        rows.put("layer", PipeRows::layer);
        rows.put("waits", PipeRows::waits);
        rows.put("grades", PipeRows::grades);
        rows.put("saved", PipeRows::saved);
        rows.put("heddle", PipeRows::heddle);
    }

    /** One open end, and a stand-in for the gas engine that writes down what it was offered. */
    private static final class End {
        final Scene s;
        final BlockPos outlet;
        final IFluidHandler tank;
        final List<FluidStack> offers = new ArrayList<>();
        boolean room = true;

        End(final Scene s) {
            this(s, Direction.EAST);
        }

        End(final Scene s, final Direction out) {
            this.s = s;
            this.outlet = s.base.relative(out);
            final OpenEndedPipe pipe = new OpenEndedPipe(new BlockFace(s.base, out));
            pipe.manageSource(s.level, null);
            this.tank = pipe.provideHandler().getCapability();
            PipeEnds.of(s.level).forget(outlet);
            PipeEnds.taker = (level, cell, gas) -> {
                if (!cell.equals(outlet)) return 0;
                offers.add(gas);
                return room ? gas.getAmount() : 0;
            };
        }

        /** What a pump of 64 mB a tick does for so many ticks. */
        void run(final FluidStack gas, final int ticks) {
            for (int i = 0; i < ticks; i++) {
                final int took = tank.fill(gas.copyWithAmount(64), IFluidHandler.FluidAction.EXECUTE);
                s.check(took == 1, "Create took " + took + " mB of the gas in one go, not 1");
            }
        }

        long waiting() {
            return PipeEnds.of(s.level).waiting(outlet);
        }

        List<Integer> amounts() {
            return offers.stream().map(FluidStack::getAmount).toList();
        }
    }

    private static FluidStack gas() {
        return new FluidStack(NeoForgeMod.MILK, 1);
    }

    private static FluidStack grade(final String name) {
        final FluidStack out = gas();
        out.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return out;
    }

    /** Create asks Cotter for a gas, before its own handler for milk, and what runs out is counted. */
    private static void asked(final Scene s) {
        final End end = new End(s);
        s.check(OpenPipeEffectHandler.REGISTRY.get(NeoForgeMod.MILK.value()) instanceof GasOutlet, "Create does not ask Cotter about a gas");
        end.run(gas(), 7);
        s.check(end.waiting() == 7, end.waiting() + " mB wait after 7 ran out");
        // Create's area reaches farther down than the cell in front: where the pipe points down, its middle is another cell
        final End down = new End(s, Direction.DOWN);
        down.run(gas(), 3);
        s.check(down.waiting() == 3, down.waiting() + " mB wait below a pipe that points down, after 3 ran out");
        s.ok();
    }

    /** A fluid with a block stays Create's, though it is in the tag. */
    private static void solid(final Scene s) {
        final End end = new End(s);
        final Fluid thick = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("create", "chocolate"));
        s.check(!(OpenPipeEffectHandler.REGISTRY.get(thick) instanceof GasOutlet), "Cotter answers for a fluid that has a block");
        final int took = end.tank.fill(new FluidStack(thick, 64), IFluidHandler.FluidAction.EXECUTE);
        s.check(took == 64 && end.waiting() == 0, "Create took " + took + " mB of 64, and " + end.waiting() + " wait at the end");
        s.ok();
    }

    /** The numbers are the data pack's. Less than a layer stays; the last drop sends the layer out, once. */
    private static void layer(final Scene s) {
        s.check(PipeRules.now().equals(OF_THE_PACK), PipeRules.now() + " is in force, not the data pack's " + OF_THE_PACK);
        final End end = new End(s);
        final int layer = PipeRules.now().layer();
        end.run(gas(), layer - 1);
        s.later(A_TURN, () -> {
            s.check(end.offers.isEmpty(), "offered " + end.amounts() + " with less than a layer there");
            end.run(gas(), 1);
            s.later(2 * A_TURN, () -> {
                s.check(end.amounts().equals(List.of(layer)), "offered " + end.amounts() + ", not one layer of " + layer);
                s.check(end.waiting() == 0, end.waiting() + " mB still wait");
                s.ok();
            });
        });
    }

    /** With no room the gas waits, up to the most, is offered again, and comes out once there is room. */
    private static void waits(final Scene s) {
        final End end = new End(s);
        final int most = PipeRules.now().most();
        end.room = false;
        end.run(gas(), most + 200);
        s.later(2 * A_TURN, () -> {
            s.check(end.offers.size() >= 2, "offered " + end.offers.size() + " times in two turns");
            s.check(end.waiting() == most, end.waiting() + " mB wait, not " + most);
            end.room = true;
            s.later(A_TURN, () -> {
                s.check(end.waiting() < PipeRules.now().layer(), end.waiting() + " mB still wait with room for them");
                s.ok();
            });
        });
    }

    /** Two grades of one gas each fill a layer of their own, and keep their data. */
    private static void grades(final Scene s) {
        final End end = new End(s);
        final int layer = PipeRules.now().layer();
        for (int i = 0; i < layer + 5; i++) {
            end.run(grade("good"), 1);
            end.run(grade("bad"), 1);
        }
        s.later(A_TURN, () -> {
            s.check(end.amounts().equals(List.of(layer, layer)), "offered " + end.amounts() + ", not a layer of each");
            s.check(FluidStack.isSameFluidSameComponents(end.offers.get(0), grade("good")) && FluidStack.isSameFluidSameComponents(end.offers.get(1), grade("bad")),
                    "the grades did not come out as they went in");
            s.check(end.waiting() == 10, end.waiting() + " mB wait, not 5 of each");
            s.ok();
        });
    }

    /** What waits is written with the world, and read back the same. */
    private static void saved(final Scene s) {
        final End end = new End(s);
        end.room = false;
        final PipeEnds ends = PipeEnds.of(s.level);
        ends.setDirty(false);
        end.run(grade("good"), 60);
        end.run(gas(), 50);
        s.check(ends.isDirty(), "gas came to wait and the world was not told to save it");
        final CompoundTag tag = ends.save(new CompoundTag(), s.level.registryAccess());
        final PipeEnds back = PipeEnds.load(tag, s.level.registryAccess());
        s.check(back.waiting(end.outlet) == 110, back.waiting(end.outlet) + " mB came back, not 110");
        s.check(back.save(new CompoundTag(), s.level.registryAccess()).equals(tag), "what came back is not what was saved");
        s.ok();
    }

    /** The gas engine is handed the layer: in the cell in front of the pipe, with its data, and not only to say what it would take. */
    private static void heddle(final Scene s) {
        final End end = new End(s);
        s.check(HeddleApi.medium().engine().filter(ENGINE::equals).isPresent(), "this row is for a server without a gas engine of its own");
        PipeEnds.taker = PipeEnds.HEDDLE;
        HANDED.clear();
        end.run(grade("good"), PipeRules.now().layer());
        s.later(A_TURN, () -> {
            s.check(HANDED.size() == 1, "the engine was handed " + HANDED);
            final Handed one = HANDED.getFirst();
            s.check(one.cell().equals(end.outlet) && one.action() == IFluidHandler.FluidAction.EXECUTE, "handed " + one + ", not to do in " + end.outlet);
            s.check(FluidStack.matches(one.gas(), grade("good").copyWithAmount(PipeRules.now().layer())), "handed " + one + ", not one layer of what ran out");
            s.check(end.waiting() == 0, end.waiting() + " mB still wait");
            s.ok();
        });
    }
}
