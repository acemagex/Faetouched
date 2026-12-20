package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * One thing a rule can be about, held in a {@link RuleContext} under a name the asker picks: an item stack, a fluid
 * stack, an entity, or (since 0.5.0) a block. A rule in data reaches it by carrying {@code "subject": "<name>"}, which
 * focuses the rule (and every rule inside it) on this subject: the context's {@code item()}, {@code fluid()},
 * {@code entity()} or {@code block()} becomes it.
 *
 * <p>Immutable. A stack is copied once, when the subject is made, and never again (a focus shares the copy); a rule
 * must not change it. An entity is held as a plain reference: Heddle stores nothing on it, and once it is not alive (dead,
 * discarded, or unloaded with its chunk) the subject reads as gone, and a rule focused on it answers as a stand-in.
 *
 * <p>A block is a position in a level and the block there: <b>live</b> ({@link #block(Level, BlockPos)}, the state read
 * from the level at each read, and absent while its chunk is not loaded: a chunk is never loaded for it) or <b>fixed</b>
 * ({@link #block(Level, BlockPos, BlockState)}, a given state, as a loot table hands over a block already broken). A
 * block subject is read, never written.
 */
public final class Subject {

    /** What a subject holds. More kinds may be added in later versions: a switch over it needs a default branch. */
    public enum Kind { ITEM, FLUID, ENTITY, BLOCK }

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,64}");

    private final Kind kind;
    private final Object value;
    /** For an entity: present until it is removed, even dead (not only while alive). */
    private final boolean untilRemoved;

    /** A block subject's value: where it is, and its state when fixed (null when live). */
    private record BlockAt(Level level, BlockPos pos, @Nullable BlockState fixed) {
        boolean loaded() {
            return fixed != null || (!level.isOutsideBuildHeight(pos) && level.isLoaded(pos));
        }

        @Nullable
        BlockState state() {
            if (fixed != null) return fixed;
            // isLoaded asks the chunk source whether it holds the chunk, and never loads one
            return loaded() ? level.getBlockState(pos) : null;
        }
    }

    private Subject(final Kind kind, final Object value) {
        this(kind, value, false);
    }

    private Subject(final Kind kind, final Object value, final boolean untilRemoved) {
        this.kind = kind;
        this.value = value;
        this.untilRemoved = untilRemoved;
    }

    /** An item stack subject. The stack is copied; an empty stack is allowed. */
    public static Subject item(final ItemStack stack) {
        return new Subject(Kind.ITEM, Objects.requireNonNull(stack, "stack").copy());
    }

    /** A fluid stack subject. The stack is copied; an empty stack is allowed. */
    public static Subject fluid(final FluidStack stack) {
        return new Subject(Kind.FLUID, Objects.requireNonNull(stack, "stack").copy());
    }

    /** An entity subject: the reference is held, nothing is stored on the entity. */
    public static Subject entity(final Entity entity) {
        return new Subject(Kind.ENTITY, Objects.requireNonNull(entity, "entity"));
    }

    /**
     * An entity subject present until the entity is removed, even once it is dead: for a question asked while an entity
     * dies (its loot is rolled in {@code die()}, at no health, when {@link #entity(Entity)} already reads as gone). Removed
     * (discarded, or unloaded with its chunk) it is gone as any entity subject. Since 0.5.0.
     */
    public static Subject entityUntilRemoved(final Entity entity) {
        return new Subject(Kind.ENTITY, Objects.requireNonNull(entity, "entity"), true);
    }

    /**
     * A live block subject: this position in this level, its state read from the level at each read. Not present while
     * the position's chunk is not loaded, or when it is outside the build height; a chunk is never loaded for it. Since 0.5.0.
     */
    public static Subject block(final Level level, final BlockPos pos) {
        return new Subject(Kind.BLOCK, new BlockAt(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos").immutable(), null));
    }

    /**
     * A fixed block subject: this state at this position, whatever the level now holds there (a block already broken, as
     * a loot table hands it over). Always present. Since 0.5.0.
     */
    public static Subject block(final Level level, final BlockPos pos, final BlockState state) {
        return new Subject(Kind.BLOCK, new BlockAt(Objects.requireNonNull(level, "level"), Objects.requireNonNull(pos, "pos").immutable(),
                Objects.requireNonNull(state, "state")));
    }

    /** Whether a subject's name is valid: 1 to 64 characters of {@code a-z}, {@code 0-9} and {@code _}. */
    public static boolean isValidName(final String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public Kind kind() {
        return kind;
    }

    /** The item stack, for an item subject: the subject's own copy, which a rule must not change. */
    public Optional<ItemStack> item() {
        return kind == Kind.ITEM ? Optional.of((ItemStack) value) : Optional.empty();
    }

    /** The fluid stack, for a fluid subject: the subject's own copy, which a rule must not change. */
    public Optional<FluidStack> fluid() {
        return kind == Kind.FLUID ? Optional.of((FluidStack) value) : Optional.empty();
    }

    /** The entity, for an entity subject while it is there: empty once it is removed or unloaded with its chunk. */
    public Optional<Entity> entity() {
        return kind == Kind.ENTITY && entityThere() ? Optional.of((Entity) value) : Optional.empty();
    }

    private boolean entityThere() {
        final Entity e = (Entity) value;
        return untilRemoved ? !e.isRemoved() : e.isAlive();
    }

    /** Whether an entity subject stays present until removed, even dead ({@link #entityUntilRemoved}). Since 0.5.0. */
    public boolean untilRemoved() {
        return untilRemoved;
    }

    /** The block's position, for a block subject (present whether or not its chunk is loaded). Since 0.5.0. */
    public Optional<BlockPos> blockPosition() {
        return kind == Kind.BLOCK ? Optional.of(((BlockAt) value).pos()) : Optional.empty();
    }

    /**
     * The block's state, for a block subject: the fixed state, or the live one read now while its chunk is loaded;
     * empty otherwise. Since 0.5.0.
     */
    public Optional<BlockState> blockState() {
        return kind == Kind.BLOCK ? Optional.ofNullable(((BlockAt) value).state()) : Optional.empty();
    }

    /** The level a block subject's position is in. Since 0.5.0. */
    public Optional<Level> level() {
        return kind == Kind.BLOCK ? Optional.of(((BlockAt) value).level()) : Optional.empty();
    }

    /**
     * False for an entity subject whose entity is gone: not alive ({@code Entity.isAlive()}), so dead (a mob in its death
     * animation, at no health), removed, or unloaded with its chunk (made with {@link #entityUntilRemoved}, only once it is
     * removed); and (since 0.5.0) for a live block subject whose chunk is not loaded, or outside the build height.
     */
    public boolean present() {
        return switch (kind) {
            case ENTITY -> entityThere();
            case BLOCK -> ((BlockAt) value).loaded();
            default -> true;
        };
    }

    /** A subject sharing this stack, not copying it: for a focus inside an outcome, where a named slot's stack stands in. */
    static Subject shared(final Kind kind, final Object stack) {
        return new Subject(kind, stack);
    }

    @Override
    public String toString() {
        return switch (kind) {
            case ITEM, FLUID -> kind.name().toLowerCase(java.util.Locale.ROOT) + " " + value;
            case ENTITY -> "entity " + ((Entity) value).getUUID() + (present() ? "" : " (gone)");
            case BLOCK -> {
                final BlockAt b = (BlockAt) value;
                final BlockState s = b.state();
                yield "block " + (s == null ? "(not loaded)" : BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString()) + " at "
                        + b.pos().toShortString() + (b.fixed() != null ? " (fixed)" : "");
            }
        };
    }
}
