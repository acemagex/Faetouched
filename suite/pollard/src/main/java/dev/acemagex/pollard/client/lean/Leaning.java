package dev.acemagex.pollard.client.lean;

import com.mojang.logging.LogUtils;
import dev.acemagex.pollard.rules.Askew;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Bend;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.rules.Rootward;
import dev.acemagex.pollard.tree.Rooted;
import dev.acemagex.pollard.tree.Trunk;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Where each block of a leaning tree is drawn (docs/leaning.md). It is worked out when a map section is built, on the threads
 * that build it, and for the few blocks before the crosshair.
 */
public final class Leaning implements LeanHook.Asked, SeenPick.Trees {

    public static final Leaning INSTANCE = new Leaning();

    /** What one thread found of late: a tree does not change its foot, but one may be felled or grow thicker. */
    private static final class Found {
        private static final long KEPT = 500_000_000L;

        private WeakReference<Level> level = new WeakReference<>(null);
        private long since;
        private final Rootward.Known feet = new Rootward.Known();
        private final Map<BlockPos, Bend> bends = new HashMap<>();

        private Found in(final Level now) {
            final long time = System.nanoTime();
            if (level.get() != now || time - since > KEPT) {
                level = new WeakReference<>(now);
                since = time;
                feet.clear();
                bends.clear();
            }
            return this;
        }
    }

    private static final Logger LOG = LogUtils.getLogger();

    private final ThreadLocal<Found> found = ThreadLocal.withInitial(Found::new);
    /** The levels this client has: one, and with a mod that looks through portals more. */
    private final List<WeakReference<ClientLevel>> levels = new CopyOnWriteArrayList<>();
    private boolean held;
    private volatile boolean shown;
    private volatile boolean told;

    private Leaning() {
    }

    // ---- whether ---------------------------------------------------------------------------------------------------

    /** Once the game's blocks are there, and before a world is: sees whether trees can be drawn leaning at all. */
    void begin(final boolean wanted) {
        held = LeanHook.holds();
        if (!held) LOG.warn("Pollard: trees are drawn upright, since another mod or another version of the game keeps it from moving their blocks");
        else LeanHook.ask(this);
        want(wanted);
    }

    /** Whether the player wants to see it; true if that changes what is seen, and every map section is to be built anew. */
    boolean want(final boolean wanted) {
        final boolean before = shown;
        shown = held && wanted;
        return before != shown;
    }

    /** Whether trees are drawn leaning. */
    boolean shown() {
        return shown;
    }

    void entered(final ClientLevel level) {
        levels.removeIf(l -> l.get() == null);
        levels.addFirst(new WeakReference<>(level));
    }

    void left(final ClientLevel level) {
        levels.removeIf(l -> l.get() == null || l.get() == level);
    }

    // ---- where -----------------------------------------------------------------------------------------------------

    @Override
    public boolean moves(final BlockState state) {
        return Rooted.may(state.getBlock());
    }

    @Override
    public boolean wood(final BlockState state) {
        return Trunk.isWood(state.getBlock());
    }

    @Override
    public Vec3 offset(final BlockState state, final BlockGetter level, final BlockPos at) {
        return askew(state, level, at).map(Askew::low).orElse(Vec3.ZERO);
    }

    @Override
    public boolean strays(final BlockState state) {
        return moves(state) || Rooted.isShell(state.getBlock());
    }

    @Override
    public boolean solid(final BlockState state) {
        return wood(state) || Rooted.isShell(state.getBlock());
    }

    /** The game keeps a block for each piece of a thick trunk's bark; the trunk is drawn by the one in its middle. */
    @Override
    public Optional<Askew> seen(final BlockState state, final BlockGetter level, final BlockPos at) {
        if (!Rooted.isShell(state.getBlock())) return askew(state, level, at);
        final BlockPos middle = level instanceof final Level world ? Rooted.middle(world, at) : at;
        return askew(level.getBlockState(middle), level, middle);
    }

    /** How far beside its place the bark is drawn at this height above the foot. */
    public Vec3 bark(final Bark bark, final double up) {
        return shown ? bend(bark).at(up) : Vec3.ZERO;
    }

    static Bend bend(final Bark foot) {
        return Bend.of(Lean.at(foot.base()), foot.radius());
    }

    /** Where a block is drawn; none for one of no tree, and where trees stand upright. */
    Optional<Askew> askew(final BlockState state, final BlockGetter asked, final BlockPos at) {
        if (!shown) return Optional.empty();
        try {
            // whoever builds a section walks through it with one position that changes
            final BlockPos pos = at.immutable();
            return level(asked, pos, state).flatMap(level -> {
                final Found f = found.get().in(level);
                return Rooted.of(level, pos, state, f.feet).flatMap(on -> bend(level, on.foot(), f).map(bend -> wood(state) ? bend.wood(on.up()) : bend.whole(on.up())));
            });
        } catch (final RuntimeException ex) {
            // a chunk may be written while it is read here, and what stops a section from being built stops the game
            if (!told) LOG.warn("Pollard: a block of a tree at {} is drawn upright; this is said once", at.toShortString(), ex);
            told = true;
            return Optional.empty();
        }
    }

    private static Optional<Bend> bend(final Level level, final BlockPos foot, final Found f) {
        final Bend known = f.bends.get(foot);
        if (known != null) return Optional.of(known);
        final Optional<Bend> bend = Trunk.seen(level, foot).map(Leaning::bend);
        bend.ifPresent(b -> f.bends.put(foot, b));
        return bend;
    }

    /**
     * The level a block is in. Who builds a section asks with a copy of a few blocks about it, which ends long before a tree
     * does, so it is looked for by the block itself among the levels this client has. None for what only looks like a
     * level, as the blocks of a contraption: what moves is no tree.
     */
    private Optional<Level> level(final BlockGetter asked, final BlockPos at, final BlockState state) {
        if (asked instanceof final Level level) return level.isClientSide && level instanceof ClientLevel ? Optional.of(level) : Optional.empty();
        for (final WeakReference<ClientLevel> l : levels) {
            final ClientLevel level = l.get();
            if (level != null && level.getBlockState(at) == state) return Optional.of(level);
        }
        return Optional.empty();
    }
}
