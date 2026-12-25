package dev.acemagex.anneal.test;

import dev.acemagex.anneal.command.Describe;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.BloomeryEntity;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.TroughEntity;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** The row that needs Create's jar beside it: a real Deployer over each station. {@code testing/deployer.json} runs it, and nothing else does. */
final class DeployerRows {

    /** How often each reaches down before the row looks at what they did. */
    private static final int CLICKS = 3;

    /** A Deployer two blocks above a station, and how often it has drawn its arm back. */
    private static final class Machine {
        private final BlockPos pos;
        private boolean back;
        private int clicks;

        private Machine(final BlockPos pos) {
            this.pos = pos;
        }

        private void look(final Scene s) {
            final BlockEntity machine = s.level.getBlockEntity(pos);
            final boolean now = machine != null && machine.saveWithoutMetadata(s.level.registryAccess()).getString("State").equals("RETRACTING");
            if (now && !back) clicks++;
            back = now;
        }
    }

    private DeployerRows() {
    }

    static void register(final Map<String, Consumer<Scene>> rows) {
        rows.put("deployer", DeployerRows::deployer);
    }

    /** Two lay charcoal into a hearth and a bloomery. One with a hammer strikes no blow, one with a bucket takes no bath, and one with flint and steel lights nothing. */
    private static void deployer(final Scene s) {
        s.check(ModList.get().isLoaded("create"), "Create is not loaded");
        final HearthEntity hearth = (HearthEntity) station(s, -4, AnnealBlocks.FORGE_HEARTH.get());
        final BloomeryEntity fed = (BloomeryEntity) station(s, -2, AnnealBlocks.BLOOMERY.get());
        final AnvilEntity anvil = (AnvilEntity) station(s, 0, AnnealBlocks.SMITHS_ANVIL.get());
        final TroughEntity trough = (TroughEntity) station(s, 2, AnnealBlocks.QUENCH_TROUGH.get());
        final BloomeryEntity cold = (BloomeryEntity) station(s, 4, AnnealBlocks.BLOOMERY.get());
        hearth.lay(Rows.piece(s, 700, 0, 2, 0));
        anvil.lay(Rows.piece(s, 1080, 0, 2, 0));
        trough.fill(new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME));
        cold.setFuel(new ItemStack(Items.CHARCOAL, 4));
        final FakePlayer p = s.smith("anneal_a");
        BloomRows.hold(p, new ItemStack(Items.RAW_IRON));
        BloomRows.press(s, p, cold);
        s.check(!cold.ore().isEmpty(), "the smith could not lay in ore: " + Describe.bloomery(cold));
        final List<Machine> machines = List.of(over(s, hearth, Items.CHARCOAL, 8), over(s, fed, Items.CHARCOAL, 8), over(s, anvil, AnnealItems.SMITHS_HAMMER.get(), 1),
                over(s, trough, Items.BUCKET, 1), over(s, cold, Items.FLINT_AND_STEEL, 1));
        s.until(1200, () -> {
            machines.forEach(m -> m.look(s));
            return machines.stream().allMatch(m -> m.clicks >= CLICKS);
        }, "each Deployer to reach down " + CLICKS + " times", () -> {
            s.check(hearth.fuel().is(Items.CHARCOAL) && !hearth.held().isEmpty() && hearth.extra() == 0, "the hearth: " + Scene.at(hearth));
            s.check(fed.fuel().getCount() >= CLICKS - 1 && fed.burn().isEmpty(), "the bloomery that is fed: " + Describe.bloomery(fed));
            s.check(!anvil.held().isEmpty() && Rows.stored(anvil).blows() == 2, "the anvil: " + Scene.at(anvil));
            s.check(!trough.fluid().isEmpty(), "the trough: " + Scene.at(trough));
            s.check(cold.burn().isEmpty() && !cold.ore().isEmpty(), "the bloomery that nobody lit: " + Describe.bloomery(cold));
            for (final Machine m : machines) for (final BlockPos pos : List.of(m.pos.east(), m.pos)) s.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            s.ok("");
        });
    }

    private static BlockEntity station(final Scene s, final int south, final Block block) {
        final BlockPos pos = s.at.south(south);
        s.level.setBlock(pos, block.defaultBlockState(), 3);
        return s.level.getBlockEntity(pos);
    }

    /** By commands: nothing here knows Create's classes. */
    private static Machine over(final Scene s, final BlockEntity station, final Item item, final int count) {
        final BlockPos pos = station.getBlockPos().above(2);
        console(s, pos, "create:deployer[facing=down,axis_along_first=true]{Mode:\"USE\",Inventory:[{Slot:0b,id:\"" + BuiltInRegistries.ITEM.getKey(item) + "\",count:" + count + "}]}");
        console(s, pos.east(), "create:creative_motor[facing=west]");
        return new Machine(pos);
    }

    private static void console(final Scene s, final BlockPos pos, final String block) {
        s.level.getServer().getCommands().performPrefixedCommand(s.level.getServer().createCommandSourceStack(), "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
    }
}
