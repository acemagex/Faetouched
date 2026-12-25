package dev.acemagex.cotter.grade;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.SmartInventory;
import dev.acemagex.cotter.Cotter;
import dev.acemagex.cotter.test.Scene;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

/**
 * The server rows about grades, on Create's own machines and the recipes of {@code cotter_test}. A number the game keeps on
 * any stack stands in for a grade, and a listener of the rows' own for the mod that answers. Test only.
 */
public final class GradeRows {

    /** Enough for a deployer at full speed, and for a fan, which takes 150 ticks. */
    private static final int A_MACHINES_TIME = 600;

    /** One notice as a listener got it: its process, and what it says went in. */
    private record Heard(ResourceLocation process, List<ItemStack> items, List<FluidStack> fluids) { }

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<Heard> HEARD = new ArrayList<>();
    private static final Map<ResourceLocation, Consumer<Outputs>> ANSWERS = new HashMap<>();

    private GradeRows() {
    }

    public static void hear(final MadeEvent e) {
        HEARD.add(new Heard(e.process(), e.consumedItems(), e.consumedFluids()));
        ANSWERS.getOrDefault(e.process(), o -> { }).accept(e.outputs());
    }

    public static void put(final Map<String, Consumer<Scene>> rows) {
        rows.put("washed", with(GradeRows::washed));
        rows.put("furnace", with(GradeRows::furnace));
        rows.put("threw", with(GradeRows::threw));
        rows.put("deployer", with(GradeRows::deployer));
        rows.put("spout", with(GradeRows::spout));
        rows.put("assembly", with(GradeRows::assembly));
        rows.put("basin", with(GradeRows::basin));
        rows.put("room", with(GradeRows::room));
        rows.put("starts", with(GradeRows::starts));
        rows.put("reload", with(GradeRows::reload));
        rows.put("qualia", with(GradeRows::qualia));
    }

    private static Consumer<Scene> with(final Consumer<Scene> row) {
        return s -> {
            HEARD.clear();
            ANSWERS.clear();
            row.accept(s);
        };
    }

    // ---- the rows ---------------------------------------------------------------------------------------------------------

    /** Three sticks washed at once: one notice with all three, and what is answered is what comes out. */
    private static void washed(final Scene s) {
        final List<ItemStack> plain = AllFanProcessingTypes.SPLASHING.process(of(Items.STICK, 3, 40), s.level);
        heard(s, "test/washed", List.of(of(Items.STICK, 3, 40)), List.of());
        gives(s, plain, List.of(of(Items.BAMBOO, 3, 0)), "with no answer it is Create's own");
        grade("test/washed", 41);
        final List<ItemStack> graded = AllFanProcessingTypes.SPLASHING.process(of(Items.STICK, 3, 40), s.level);
        gives(s, graded, List.of(of(Items.BAMBOO, 3, 41)), "the answer comes out");
        graded.removeFirst();   // as Create does
        s.ok();
    }

    /** A real fan behind a campfire smokes a depot's beef: a furnace makes that too, so the machine has an ID of its own. */
    private static void furnace(final Scene s) {
        final String process = "machine/minecraft/cooked_beef_from_smoking";
        grade(process, 41);
        set(s, s.base, "minecraft:campfire[lit=true]");
        set(s, s.base.west(), "create:encased_fan[facing=east]");
        final DepotBlockEntity depot = (DepotBlockEntity) set(s, s.base.east().below(), "create:depot");
        depot.setHeldItem(of(Items.BEEF, 2, 40));
        motor(s, s.base.west(2), "east");
        s.until(A_MACHINES_TIME, () -> !depot.getHeldItem().is(Items.BEEF), "the fan never smoked the beef", () -> {
            heard(s, process, List.of(of(Items.BEEF, 2, 40)), List.of());
            gives(s, List.of(depot.getHeldItem()), List.of(of(Items.COOKED_BEEF, 2, 41)), "the answer lies on the depot");
            s.ok();
        });
    }

    /** A machine would throw again whenever the world is loaded. */
    private static void threw(final Scene s) {
        ANSWERS.put(Cotter.id("test/threw"), o -> {
            throw new IllegalStateException("a stand-in fault");
        });
        for (int i = 0; i < 2; i++) gives(s, AllFanProcessingTypes.SPLASHING.process(of(Items.STRING, 1, 40), s.level), List.of(of(Items.BAMBOO, 1, 0)), "it comes out plain");
        s.ok();
    }

    /** A real deployer over a depot, then what it only wears or keeps, and then a washing, which has nothing to do with it. */
    private static void deployer(final Scene s) {
        grade("test/placed", 41);
        final DepotBlockEntity depot = (DepotBlockEntity) set(s, s.base.below(2), "create:depot");
        final DeployerBlockEntity deployer = (DeployerBlockEntity) set(s, s.base, "create:deployer[facing=down,axis_along_first=true]");
        motor(s, s.base.east(), "west");
        s.later(3, () -> {
            deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, of(Items.FEATHER, 2, 7));
            depot.setHeldItem(of(Items.STICK, 1, 40));
            s.until(A_MACHINES_TIME, () -> !depot.getHeldItem().is(Items.STICK), "the deployer never worked", () -> {
                heard(s, "test/placed", List.of(of(Items.STICK, 1, 40), of(Items.FEATHER, 1, 7)), List.of());
                gives(s, List.of(depot.getHeldItem(), deployer.getPlayer().getMainHandItem()), List.of(of(Items.BAMBOO, 1, 41), of(Items.FEATHER, 1, 7)), "the answer lies on the depot, and one feather is gone");
                for (final Item item : List.of(Items.FLINT, Items.SHEARS)) {
                    HEARD.clear();
                    deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, of(item, 1, 7));
                    final String process = item == Items.FLINT ? "test/kept" : "test/worn";
                    BeltDeployerCallbacks.activate(new TransportedItemStack(of(Items.STICK, 1, 40)), BlockEntityBehaviour.get(depot, TransportedItemStackHandlerBehaviour.TYPE), deployer, recipe(s, process).value());
                    heard(s, process, List.of(of(Items.STICK, 1, 40)), List.of());
                }
                HEARD.clear();
                AllFanProcessingTypes.SPLASHING.process(of(Items.STICK, 1, 40), s.level);
                heard(s, "test/washed", List.of(of(Items.STICK, 1, 40)), List.of());
                s.ok();
            });
        });
    }

    /** One of four sticks takes a quarter of a bucket; the same call as a spout's. */
    private static void spout(final Scene s) {
        grade("test/filled", 41);
        final ItemStack sticks = of(Items.STICK, 4, 40);
        final FluidStack tank = water(1000, 9);
        final ItemStack out = FillingBySpout.fillItem(s.level, 250, sticks, tank);
        heard(s, "test/filled", List.of(of(Items.STICK, 1, 40)), List.of(water(250, 9)));
        gives(s, List.of(out, sticks), List.of(of(Items.BAMBOO, 1, 41), of(Items.STICK, 3, 40)), "the answer comes out");
        s.check(tank.getAmount() == 750, "the spout took " + (1000 - tank.getAmount()) + " mB");
        s.ok();
    }

    /** Two rounds of a real deployer and a spout. Between them the item is written and read as the world does it. */
    private static void assembly(final Scene s) {
        grade("test/assembled", 41);
        final DepotBlockEntity depot = (DepotBlockEntity) set(s, s.base.below(2), "create:depot");
        final DeployerBlockEntity deployer = (DeployerBlockEntity) set(s, s.base, "create:deployer[facing=down,axis_along_first=true]");
        motor(s, s.base.east(), "west");
        s.later(3, () -> {
            deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, of(Items.STRING, 2, 7));
            depot.setHeldItem(of(Items.LEATHER, 1, 40));
            round(s, depot, 1, () -> round(s, depot, 2, () -> {
                heard(s, "test/assembled", List.of(of(Items.LEATHER, 1, 40), of(Items.STRING, 2, 7)), List.of(water(200, 9)));
                gives(s, List.of(depot.getHeldItem()), List.of(of(Items.BOOK, 1, 41)), "the answer is the whole of it");
                s.ok();
            }));
        });
    }

    private static void round(final Scene s, final DepotBlockEntity depot, final int round, final Runnable then) {
        final int before = step(depot.getHeldItem());
        s.until(A_MACHINES_TIME, () -> step(depot.getHeldItem()) == before + 1, "the deployer never worked in round " + round, () -> {
            s.check(HEARD.isEmpty(), "a notice before the last step: " + HEARD);
            final ItemStack between = ItemStack.parse(s.level.registryAccess(), depot.getHeldItem().save(s.level.registryAccess())).orElse(ItemStack.EMPTY);
            s.check(ItemStack.matches(between, depot.getHeldItem()), "the item between two steps is saved as " + between.getComponents());
            final WentIn in = between.get(Cotter.WENT_IN.get());
            final WentIn want = WentIn.item(of(Items.LEATHER, 1, 40)).and(WentIn.item(of(Items.STRING, round, 7))).and(round == 1 ? WentIn.NOTHING : WentIn.fluid(water(100, 9)));
            s.check(want.equals(in), "after the deployer of round " + round + " it holds " + in);
            s.check(between.getOrDefault(DataComponents.REPAIR_COST, 0) == 40, "the item between two steps shows no grade");
            depot.setHeldItem(FillingBySpout.fillItem(s.level, 100, between, water(100, 9)));
            then.run();
        });
    }

    private static int step(final ItemStack stack) {
        final var assembly = stack.get(AllDataComponents.SEQUENCED_ASSEMBLY);
        return assembly == null ? 0 : assembly.step();
    }

    /** A look posts nothing, and a run one notice, though Create goes through it twice. */
    private static void basin(final Scene s) {
        grade("test/mixed", 41);
        final BasinBlockEntity basin = newBasin(s);
        fill(s, basin.getInputInventory(), of(Items.STICK, 3, 40), of(Items.STRING, 1, 7));
        basin.getTanks().getFirst().getCapability().fill(water(1000, 9), IFluidHandler.FluidAction.EXECUTE);
        final Recipe<?> recipe = recipe(s, "test/mixed").value();
        s.check(BasinRecipe.match(basin, recipe), "the recipe does not start");
        s.check(HEARD.isEmpty(), "a notice for a look");
        s.check(BasinRecipe.apply(basin, recipe), "the recipe does not run");
        heard(s, "test/mixed", List.of(of(Items.STICK, 2, 40), of(Items.STRING, 1, 7)), List.of(water(250, 9)));
        gives(s, all(basin.getOutputInventory()), List.of(of(Items.BAMBOO, 2, 41), of(Items.PAPER, 1, 41)), "the answers lie in the basin");
        gives(s, all(basin.getInputInventory()), List.of(of(Items.STICK, 1, 40)), "only what the notice named is gone");
        final FluidStack made = basin.getTanks().getSecond().getCapability().getFluidInTank(0);
        s.check(FluidStack.matches(made, marked(new FluidStack(Fluids.LAVA, 100), 41)), "the tank holds " + made + " " + made.getComponents());
        s.check(basin.getTanks().getFirst().getCapability().getFluidInTank(0).getAmount() == 750, "the wrong amount is gone");
        s.check(recipe(s, "test/mixed").value().getResultItem(s.level.registryAccess()).getOrDefault(DataComponents.REPAIR_COST, 0) == 0, "the recipe itself has a grade now");
        s.ok();
    }

    /** Two results and one free slot: Create lets each pass by itself, and the second would be lost, with a grade or without. */
    private static void room(final Scene s) {
        final Recipe<?> recipe = recipe(s, "test/two").value();
        BasinBlockEntity basin = null;
        for (final boolean answered : new boolean[] {false, true}) {
            HEARD.clear();
            if (answered) grade("test/two", 41);
            basin = newBasin(s);
            fill(s, basin.getInputInventory(), of(Items.STICK, 1, 40), of(Items.FEATHER, 1, 7));
            litter(basin, 8);
            for (int i = 0; i < 2; i++) {
                s.check(!BasinRecipe.apply(basin, recipe), "it runs with one free slot for two results, answered: " + answered);
                gives(s, all(basin.getInputInventory()), List.of(of(Items.STICK, 1, 40), of(Items.FEATHER, 1, 7)), "nothing is used up, answered: " + answered);
            }
            s.check(HEARD.size() == 1, HEARD.size() + " notices for one run that was refused twice, answered: " + answered);
        }
        ANSWERS.clear();
        basin.getOutputInventory().setStackInSlot(0, ItemStack.EMPTY);
        s.check(BasinRecipe.apply(basin, recipe), "it does not run with two free slots");
        s.check(HEARD.size() == 1, "the run that was refused is asked about anew");
        final List<ItemStack> out = all(basin.getOutputInventory());
        s.check(out.stream().anyMatch(i -> ItemStack.matches(i, of(Items.BAMBOO, 1, 41))) && out.stream().anyMatch(i -> ItemStack.matches(i, of(Items.PAPER, 1, 41))), "the basin holds " + told(out));
        s.ok();
    }

    /** One place, and in it the same thing of another grade: the recipe may start, runs if the grade is that one, and else once in vain. */
    private static void starts(final Scene s) {
        final Recipe<?> recipe = recipe(s, "test/one").value();
        for (final int grade : new int[] {6, 5}) {
            grade("test/one", grade);
            final BasinBlockEntity basin = newBasin(s);
            fill(s, basin.getInputInventory(), of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7));
            litter(basin, 8);
            basin.getOutputInventory().setStackInSlot(8, of(Items.BAMBOO, 1, 5));
            s.check(BasinRecipe.match(basin, recipe), "it does not start beside another grade");
            s.check(BasinRecipe.apply(basin, recipe) == (grade == 5), "with the grade " + grade + " beside 5 it runs: " + (grade != 5));
            if (grade == 5) gives(s, List.of(basin.getOutputInventory().getStackInSlot(8)), List.of(of(Items.BAMBOO, 2, 5)), "it lies with its like");
            else s.check(!BasinRecipe.match(basin, recipe), "it starts again, though the same comes out");
        }
        inTurns(s);
        s.ok();
    }

    /** Two recipes in one basin, and both find only another grade: each starts in vain once, and then the basin rests. */
    private static void inTurns(final Scene s) {
        HEARD.clear();
        final BasinBlockEntity basin = newBasin(s);
        fill(s, basin.getInputInventory(), of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7), of(Items.FEATHER, 1, 7));
        litter(basin, 7);
        basin.getOutputInventory().setStackInSlot(7, of(Items.BAMBOO, 1, 5));
        basin.getOutputInventory().setStackInSlot(8, of(Items.PAPER, 1, 5));
        final List<String> both = List.of("test/one", "test/two");
        for (final String process : both) {
            grade(process, 6);
            s.check(BasinRecipe.match(basin, recipe(s, process).value()), process + " does not start beside another grade");
            s.check(!BasinRecipe.apply(basin, recipe(s, process).value()), process + " runs beside another grade");
        }
        for (final String process : both) s.check(!BasinRecipe.match(basin, recipe(s, process).value()), process + " starts again after the other was refused");
        s.check(HEARD.size() == 2, HEARD.size() + " notices for two recipes");
    }

    /** A mixer that runs while the data is loaded anew finishes with the recipe it began with. A basin that was refused asks anew. */
    private static void reload(final Scene s) {
        grade("test/one", 41);
        final BasinBlockEntity full = newBasin(s);
        fill(s, full.getInputInventory(), of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7));
        litter(full, 9);
        final Recipe<?> old = recipe(s, "test/one").value();
        s.check(!BasinRecipe.apply(full, old), "it runs in a full basin");
        final CompletableFuture<Void> done = s.level.getServer().reloadResources(List.copyOf(s.level.getServer().getPackRepository().getSelectedIds()));
        s.until(A_MACHINES_TIME, done::isDone, "the data was never loaded anew", () -> {
            s.check(recipe(s, "test/one").value() != old, "the data was not loaded anew");
            grade("test/one", 42);
            HEARD.clear();
            full.getOutputInventory().setStackInSlot(0, ItemStack.EMPTY);
            s.check(BasinRecipe.apply(full, recipe(s, "test/one").value()), "the new recipe does not run");
            heard(s, "test/one", List.of(of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7)), List.of());
            gives(s, List.of(full.getOutputInventory().getStackInSlot(0)), List.of(of(Items.BAMBOO, 1, 42)), "the answer is from after the reload");
            HEARD.clear();
            final BasinBlockEntity running = newBasin(s);
            fill(s, running.getInputInventory(), of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7));
            s.check(BasinRecipe.apply(running, old), "the old recipe does not run");
            heard(s, "test/one", List.of(of(Items.STICK, 1, 40), of(Items.FLINT, 1, 7)), List.of());
            s.ok();
        });
    }

    /** With Qualia there and two carry rules of the rows' own: a limit of 60 on a washing, and the lowest of two in a basin. */
    private static void qualia(final Scene s) {
        if (!ModList.get().isLoaded("qualia")) {
            LOG.info("[cotter-test] qualia is not here, so the row asks nothing");
            s.ok();
            return;
        }
        for (final int[] grade : new int[][] {{80, 60}, {40, 40}}) {
            gives(s, AllFanProcessingTypes.SPLASHING.process(even(s, "rabbit_hide", grade[0]).copyWithCount(3), s.level), List.of(even(s, "leather", grade[1]).copyWithCount(3)), "washed at " + grade[0]);
        }
        final BasinBlockEntity basin = newBasin(s);
        fill(s, basin.getInputInventory(), even(s, "rabbit_hide", 80), even(s, "rabbit_hide", 40));
        s.check(BasinRecipe.apply(basin, recipe(s, "test/graded_mix").value()), "the recipe does not run");
        gives(s, all(basin.getOutputInventory()), List.of(even(s, "leather", 40)), "mixed of 80 and 40");
        s.ok();
    }

    /** As a command would write it: no class here names Qualia. */
    private static ItemStack even(final Scene s, final String item, final int percent) {
        try {
            final var read = new ItemParser(s.level.registryAccess()).parse(new StringReader("minecraft:" + item + "[qualia:values={format:1,values:{\"cotter_test:evenness\":" + percent + "}}]"));
            return new ItemStack(read.item(), 1, read.components());
        } catch (final CommandSyntaxException ex) {
            throw new IllegalStateException("Qualia writes its values in another way", ex);
        }
    }

    // ---- what they share --------------------------------------------------------------------------------------------------

    /** With a mark that stands in for a grade; 0 for none. */
    private static ItemStack of(final Item item, final int count, final int grade) {
        final ItemStack stack = new ItemStack(item, count);
        if (grade > 0) stack.set(DataComponents.REPAIR_COST, grade);
        return stack;
    }

    private static FluidStack marked(final FluidStack fluid, final int grade) {
        fluid.set(DataComponents.REPAIR_COST, grade);
        return fluid;
    }

    private static FluidStack water(final int amount, final int grade) {
        return marked(new FluidStack(Fluids.WATER, amount), grade);
    }

    /** From now on all that this process makes gets the grade. */
    private static void grade(final String process, final int grade) {
        ANSWERS.put(Cotter.id(process), o -> {
            o.items().forEach(i -> i.set(DataComponents.REPAIR_COST, grade));
            o.fluids().forEach(f -> f.set(DataComponents.REPAIR_COST, grade));
        });
    }

    private static RecipeHolder<?> recipe(final Scene s, final String name) {
        return s.level.getRecipeManager().byKey(Cotter.id(name)).orElseThrow(() -> new IllegalStateException("no recipe " + name));
    }

    /** One notice since the last look, with just this in it. */
    private static void heard(final Scene s, final String process, final List<ItemStack> items, final List<FluidStack> fluids) {
        s.check(HEARD.size() == 1, HEARD.size() + " notices, not one: " + HEARD);
        final Heard h = HEARD.getFirst();
        s.check(h.process.equals(Cotter.id(process)), "the notice is about " + h.process);
        s.check(new WentIn(h.items, h.fluids).equals(new WentIn(items, fluids)), "the notice names " + told(h.items) + " and " + h.fluids);
    }

    private static void gives(final Scene s, final List<ItemStack> there, final List<ItemStack> want, final String what) {
        s.check(there != null && ItemStack.listMatches(there, want), what + ", and there is " + told(there));
    }

    private static String told(final List<ItemStack> stacks) {
        return stacks == null ? "nothing" : stacks.stream().map(i -> i + " of grade " + i.getOrDefault(DataComponents.REPAIR_COST, 0)).toList().toString();
    }

    private static List<ItemStack> all(final SmartInventory inventory) {
        return IntStream.range(0, inventory.getSlots()).mapToObj(inventory::getStackInSlot).filter(i -> !i.isEmpty()).toList();
    }

    private static void fill(final Scene s, final SmartInventory inventory, final ItemStack... stacks) {
        for (final ItemStack stack : stacks) s.check(ItemHandlerHelper.insertItemStacked(inventory, stack, false).isEmpty(), "the basin does not take " + stack);
    }

    /** So many slots of what comes out, each full of something else. */
    private static void litter(final BasinBlockEntity basin, final int slots) {
        for (int i = 0; i < slots; i++) basin.getOutputInventory().setStackInSlot(i, of(Items.COBBLESTONE, 1, 100 + i));
    }

    /** Another one each time: nothing is kept for it. */
    private static BasinBlockEntity newBasin(final Scene s) {
        s.level.removeBlock(s.base, false);
        return (BasinBlockEntity) set(s, s.base, "create:basin[facing=down]");
    }

    private static void motor(final Scene s, final BlockPos at, final String facing) {
        ((CreativeMotorBlockEntity) set(s, at, "create:creative_motor[facing=" + facing + "]")).generatedSpeed.setValue(CreativeMotorBlockEntity.MAX_SPEED);
    }

    /** Sets a block by what a command would call it, and gives back what stands in it. */
    private static Object set(final Scene s, final BlockPos at, final String block) {
        try {
            s.level.setBlockAndUpdate(at, BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), block, false).blockState());
        } catch (final CommandSyntaxException ex) {
            throw new IllegalStateException("no block " + block, ex);
        }
        return s.level.getBlockEntity(at);
    }
}
