package dev.acemagex.dwindle.cells;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What stands in one tiny block (docs/tiny-blocks.md).
 *
 * @param whole the block as large as it, or air
 * @param small the small pieces, by their {@linkplain Spot#part part} less one: none at all, or eight, air where none stands
 * @param rest  whether the whole one is a part of the real block that was carved here (docs/tiny-carving.md)
 */
record Cell(BlockState whole, List<BlockState> small, boolean rest) {

    private static final BlockState NOTHING = Blocks.AIR.defaultBlockState();
    static final Cell AIR = new Cell(NOTHING, List.of(), false);

    Cell {
        small = small.stream().allMatch(BlockState::isAir) ? List.of() : List.copyOf(small);
    }

    /** What stands at a part of it. */
    BlockState at(final int part) {
        return part == 0 ? whole : small.isEmpty() ? NOTHING : small.get(part - 1);
    }

    Cell with(final int part, final BlockState state) {
        final BlockState now = state.isAir() ? NOTHING : state;
        if (part == 0) return new Cell(now, small, false);
        final List<BlockState> next = new ArrayList<>(small.isEmpty() ? Collections.nCopies(Spot.PARTS - 1, NOTHING) : small);
        next.set(part - 1, now);
        return new Cell(whole, next, rest);
    }

    /** The same with a part of a real block in it. */
    Cell rest(final BlockState of) {
        return new Cell(of, small, !of.isAir());
    }

    /** The parts where one of this kind stands, a bit for each. */
    int parts(final Predicate<BlockState> kind) {
        int out = 0;
        for (int p = small.isEmpty() ? 0 : small.size(); p >= 0; p--) if (!at(p).isAir() && kind.test(at(p))) out |= 1 << p;
        return out;
    }

    /** How many block states it takes to write it down. */
    int count() {
        return 1 + (int) small.stream().filter(s -> !s.isAir()).count();
    }

    /** All that stands in it, air left out. */
    Stream<BlockState> blocks() {
        return Stream.concat(Stream.of(whole), small.stream()).filter(s -> !s.isAir());
    }
}
