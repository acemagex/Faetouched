package dev.acemagex.stint.replay;

import dev.acemagex.stint.api.RecordedAt;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** Where one recording is made or played, with what its acts share: the chips of a stroke share a tally, which bounds their pace. Internal. */
public final class Spot implements RecordedAt {

    private final Frame frame;
    private final Map<Object, Integer> numbers = new IdentityHashMap<>();
    private final Map<Integer, Object> shared = new HashMap<>();

    public Spot(final Frame frame) {
        this.frame = Objects.requireNonNull(frame, "frame");
    }

    @Override public BlockPos origin() { return frame.origin(); }
    @Override public Rotation turn() { return frame.turn(); }
    @Override public Vec3 in(final Vec3 world) { return frame.in(world); }
    @Override public Vec3 out(final Vec3 kept) { return frame.out(kept); }

    @Override
    public int number(final Object thing) {
        return numbers.computeIfAbsent(thing, t -> numbers.size());
    }

    @Override
    public <T> T shared(final int number, final Class<T> type, final Supplier<T> make) {
        return type.cast(shared.computeIfAbsent(number, n -> make.get()));
    }
}
