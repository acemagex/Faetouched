package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.stint.api.StepContext;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/**
 * Carving whole blocks (resolution 1): a block carved away need not leave air. A waterlogged one leaves its water, and it
 * is gone from the target all the same; were it still listed, the target's still-there check would find water where its
 * block stood and end the stint. One that would not break stays listed.
 */
class CarvedToWaterTest {

    private static final BlockPos DRY = new BlockPos(0, 64, 0);
    private static final BlockPos WET = new BlockPos(1, 64, 0);
    private static final BlockPos HARD = new BlockPos(2, 64, 0);
    private static Unsafe unsafe;

    @BeforeAll
    static void theGamesBlocks() throws ReflectiveOperationException {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        final Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        unsafe = (Unsafe) f.get(null);
    }

    @Test
    void aWaterloggedBlockCarvedAwayLeavesTheTarget() throws ReflectiveOperationException {
        final World level = (World) unsafe.allocateInstance(World.class);
        level.blocks = new HashMap<>(Map.of(DRY, Blocks.OAK_STAIRS.defaultBlockState(),
                WET, Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true), HARD, Blocks.BEDROCK.defaultBlockState()));
        final List<BlockPos> members = List.of(DRY, WET, HARD);
        final var grid = CarveStep.blocksGrid("test", members, 0, p -> true);
        final List<BlockPos> dropped = new ArrayList<>();
        final IntList cells = new IntArrayList(new int[] {grid.index(0, 0, 0), grid.index(1, 0, 0), grid.index(2, 0, 0)});
        final long removed = CarveStep.breakBlocks(context(level, dropped), new CarveStep.Piece(grid, null, DRY, null, members), cells, 0);
        assertEquals(Blocks.WATER, level.getBlockState(WET).getBlock(), "the control: it left its water");
        assertEquals(List.of(DRY, WET), dropped);
        assertEquals(0b011, removed);
    }

    @SuppressWarnings("unchecked")
    private static StepContext<CarveStep.Settings, CarveStep.State> context(final ServerLevel level, final List<BlockPos> dropped) {
        return (StepContext<CarveStep.Settings, CarveStep.State>) Proxy.newProxyInstance(StepContext.class.getClassLoader(), new Class<?>[] {StepContext.class}, (self, m, args) -> switch (m.getName()) {
            case "level" -> level;
            case "player" -> Optional.empty();
            case "dropMembers" -> dropped.addAll((Collection<BlockPos>) args[0]) ? null : null;
            default -> throw new AssertionError(m.getName());
        });
    }

    /** A few blocks, made without the level's constructor; broken as the game does it, each leaves its own fluid. */
    private static final class World extends ServerLevel {
        private Map<BlockPos, BlockState> blocks;

        private World() {
            super(null, null, null, null, null, null, null, false, 0, List.of(), false, null);
        }

        @Override
        public BlockState getBlockState(final BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public boolean destroyBlock(final BlockPos pos, final boolean drop, final Entity by, final int depth) {
            final BlockState was = getBlockState(pos);
            if (was.is(Blocks.BEDROCK)) return false;
            blocks.put(pos.immutable(), was.getFluidState().createLegacyBlock());
            return true;
        }
    }
}
