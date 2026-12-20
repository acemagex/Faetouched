package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.Level;
import net.neoforged.fml.LogicalSide;
import org.jetbrains.annotations.Nullable;

/**
 * Where a merge runs: which side's loaded data a merger reads, the registries when available, and what kind of thing
 * the portions sit on. Made by the asker with {@link #of}; immutable. A merge carries no random source. Since 0.6.0.
 */
public final class MergeContext {

    private final LogicalSide side;
    @Nullable private final HolderLookup.Provider registries;
    private final MergeKind kind;

    private MergeContext(final LogicalSide side, @Nullable final HolderLookup.Provider registries, final MergeKind kind) {
        this.side = Objects.requireNonNull(side, "side");
        this.registries = registries;
        this.kind = Objects.requireNonNull(kind, "kind");
    }

    /**
     * A context with this logical side, optional registries, and kind.
     *
     * @param side whose loaded data the merger reads
     * @param registries the registries, or null when the asker has none to hand
     * @param kind what the portions sit on
     */
    public static MergeContext of(final LogicalSide side, @Nullable final HolderLookup.Provider registries, final MergeKind kind) {
        return new MergeContext(side, registries, kind);
    }

    /**
     * A context built from a level: its side ({@link LogicalSide#CLIENT} or {@link LogicalSide#SERVER}) and its
     * registries.
     *
     * @param level the level the merge runs in
     * @param kind what the portions sit on
     */
    public static MergeContext of(final Level level, final MergeKind kind) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(kind, "kind");
        return new MergeContext(level.isClientSide() ? LogicalSide.CLIENT : LogicalSide.SERVER, level.registryAccess(), kind);
    }

    /** Whose loaded data the merger reads; never guessed from the calling thread. */
    public LogicalSide side() {
        return side;
    }

    /** The registries, or empty where the asker has none (a client before a world is loaded, a plain test). */
    public Optional<HolderLookup.Provider> registries() {
        return Optional.ofNullable(registries);
    }

    /** What the portions sit on, as the asker says. */
    public MergeKind kind() {
        return kind;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof MergeContext other
                && side == other.side
                && Objects.equals(registries, other.registries)
                && kind == other.kind;
    }

    @Override
    public int hashCode() {
        return Objects.hash(side, registries, kind);
    }

    @Override
    public String toString() {
        return "MergeContext[side=" + side + ", kind=" + kind + (registries == null ? "" : ", registries=present") + "]";
    }
}
