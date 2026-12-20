package dev.acemagex.heddle.api;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a rule is asked about: one kind of context for conditions, quantities and outcomes alike.
 *
 * <p>Made by the mod that asks and never changed by the one that answers: it is immutable, and the builder copies
 * the stacks it is given, so an answer can never change the asker's own stacks. Every field but the level may be
 * empty. A rule reads only from its context, so a value that changes over time can later arrive here without
 * changing any caller. Fields may be added in later versions, always optional.
 *
 * <p>Since 0.4.0 a context also holds <b>named subjects</b> ({@link Subject}: item stacks, fluid stacks, entities under
 * names the asker picks), its own {@link #entity()}, and a {@link #random() random source}. A rule written with
 * {@code "subject": "<name>"} is evaluated on {@link #focus(String)}. A context is meant for one evaluation, or one
 * tick: it holds entities by reference, and its random source moves on with every draw.
 */
public final class RuleContext {

    private final Level level;
    @Nullable private final BlockPos position;
    @Nullable private final String part;
    @Nullable private final Player actor;
    @Nullable private final ItemStack item;
    @Nullable private final FluidStack fluid;
    @Nullable private final Entity entity;
    private final boolean entityUntilRemoved;
    @Nullable private final Subject block;
    /** The state given to {@link Builder#block(BlockState)}, kept so a {@link #toBuilder()} copy places it at its own position. */
    @Nullable private final BlockState ownBlockState;
    private final double score;
    private final boolean hasScore;
    private final Map<String, Subject> subjects;
    @Nullable private final RandomSource random;
    @Nullable private final TargetView target;
    /** Focused copies already made, by name; replaced whole on a miss, so readers never see a map being changed. */
    private volatile Map<String, RuleContext> focused = Map.of();

    private RuleContext(final Level level, @Nullable final BlockPos position, @Nullable final String part, @Nullable final Player actor,
            @Nullable final ItemStack item, @Nullable final FluidStack fluid, @Nullable final Entity entity, final boolean entityUntilRemoved,
            @Nullable final Subject block, @Nullable final BlockState ownBlockState, final double score, final boolean hasScore, final Map<String, Subject> subjects, @Nullable final RandomSource random,
            @Nullable final TargetView target) {
        this.level = level;
        this.position = position;
        this.part = part;
        this.actor = actor;
        this.item = item;
        this.fluid = fluid;
        this.entity = entity;
        this.entityUntilRemoved = entityUntilRemoved;
        this.block = block;
        this.ownBlockState = ownBlockState;
        this.score = score;
        this.hasScore = hasScore;
        this.subjects = subjects;
        this.random = random;
        this.target = target;
    }

    /** Starts a context in this level (the dimension). The level is the one field that is required. */
    public static Builder of(final Level level) {
        return new Builder(Objects.requireNonNull(level, "level"));
    }

    /** The dimension. Never null. */
    public Level level() {
        return level;
    }

    /** A block position the question is about. */
    public Optional<BlockPos> position() {
        return Optional.ofNullable(position);
    }

    /** A named slot or part at that position. */
    public Optional<String> part() {
        return Optional.ofNullable(part);
    }

    /** The player acting. */
    public Optional<Player> actor() {
        return Optional.ofNullable(actor);
    }

    /** The item stack the question is about: the context's own copy, which a rule must not change. */
    public Optional<ItemStack> item() {
        return Optional.ofNullable(item);
    }

    /** The fluid stack the question is about: the context's own copy, which a rule must not change. */
    public Optional<FluidStack> fluid() {
        return Optional.ofNullable(fluid);
    }

    /**
     * The entity the question is about, beside {@link #item()} and {@link #fluid()}: empty once it is not alive (dead,
     * removed, or unloaded with its chunk); given with {@link Builder#entityUntilRemoved} (or focused on a subject made
     * with {@link Subject#entityUntilRemoved}), empty only once it is removed. Since 0.4.0.
     */
    public Optional<Entity> entity() {
        if (entity == null) return Optional.empty();
        final boolean there = entityUntilRemoved ? !entity.isRemoved() : entity.isAlive();
        return there ? Optional.of(entity) : Optional.empty();
    }

    /**
     * The block the question is about, beside {@link #item()}, {@link #fluid()} and {@link #entity()}: the context's own
     * ({@link Builder#block(BlockState)}, at {@link #position()}), or the focused block subject's. For a live block subject it
     * is read from the level at each call, and empty while its chunk is not loaded. Since 0.5.0.
     */
    public Optional<BlockState> block() {
        return block == null ? Optional.empty() : block.blockState();
    }

    /** A number from 0 to 1, when the question follows a scored step. */
    public OptionalDouble score() {
        return hasScore ? OptionalDouble.of(score) : OptionalDouble.empty();
    }

    /**
     * The target the question is about (a stint's vein, plot or log), as a rule sees it: its identity and its named numbers,
     * read by the quantity {@code heddle:target_number}. Kept by a focus and by {@link #toBuilder()}. Since 0.9.0.
     */
    public Optional<TargetView> target() {
        return Optional.ofNullable(target);
    }

    /** A named subject, or empty when the context holds none by that name. Since 0.4.0. */
    public Optional<Subject> subject(final String name) {
        return Optional.ofNullable(subjects.get(name));
    }

    /** The subjects' names, in the order they were given. Since 0.4.0. */
    public Set<String> subjectNames() {
        return subjects.keySet();
    }

    /**
     * The source every random rule draws from: the one given to the builder ({@link Builder#random}, {@link Builder#seed});
     * else the level's own, {@code level().getRandom()}, which is to be used on the level's thread. Shared by this
     * context's focused copies and {@link #toBuilder()} copies, so one evaluation draws from one stream. Since 0.4.0.
     */
    public RandomSource random() {
        return random != null ? random : level.getRandom();
    }

    /**
     * This context focused on a named subject: a copy whose item, fluid, entity and block are the subject's (the others
     * empty), with every other field and every subject kept; a focus on a block subject (since 0.5.0) also moves the level
     * and the position to the block's, since a block is a position. Empty when there is no subject by that name, or it
     * names an entity that is gone or a live block whose chunk is not loaded. Copies no stack (the copy shares this context's own), and is made once per name and kept, so
     * asking again costs a map lookup. Since 0.4.0.
     */
    public Optional<RuleContext> focus(final String name) {
        final Subject s = subjects.get(name);
        if (s == null || !s.present()) return Optional.empty();
        final RuleContext known = focused.get(name);
        if (known != null) return Optional.of(known);
        final RuleContext made = focusedOn(s, subjects);
        final Map<String, RuleContext> next = new HashMap<>(focused);
        next.put(name, made);
        focused = Map.copyOf(next);
        return Optional.of(made);
    }

    /**
     * This context focused on a named subject for an outcome: when {@code outputs} has a named slot of that name, its
     * current stack stands in for the subject (shared, not copied), so a later step reads what an earlier step wrote,
     * and the name need not be a subject at all; otherwise as {@link #focus(String)}. The stack is taken when the focus
     * is made, so it is current for an outcome focused after the write: a focused {@code sequence} hands its later steps
     * the stack from before its earlier steps replaced it, unless those later steps carry the subject themselves.
     * Since 0.4.0.
     */
    public Optional<RuleContext> focus(final String name, final Outputs outputs) {
        final Object slot = outputs.slot(name);
        if (slot == null) return focus(name);
        final Subject s = Subject.shared(slot instanceof ItemStack ? Subject.Kind.ITEM : Subject.Kind.FLUID, slot);
        final Map<String, Subject> withSlot = new LinkedHashMap<>(subjects);
        withSlot.put(name, s);
        return Optional.of(focusedOn(s, Collections.unmodifiableMap(withSlot)));
    }

    private RuleContext focusedOn(final Subject s, final Map<String, Subject> subjectsKept) {
        if (s.kind() == Subject.Kind.BLOCK) {
            // a block is a position: a focus on it moves the context's level and position to the block's (since 0.5.0)
            return new RuleContext(s.level().orElse(level), s.blockPosition().orElse(position), part, actor, null, null, null, false, s, null,
                    score, hasScore, subjectsKept, random, target);
        }
        return new RuleContext(level, position, part, actor, s.item().orElse(null), s.fluid().orElse(null), s.entity().orElse(null), s.untilRemoved(), null, null,
                score, hasScore, subjectsKept, random, target);
    }

    /** A builder holding this context's fields, to make a changed copy. */
    public Builder toBuilder() {
        final Builder b = new Builder(level);
        b.position = position;
        b.part = part;
        b.actor = actor;
        b.item = item;
        b.fluid = fluid;
        b.entity = entity;
        b.entityUntilRemoved = entityUntilRemoved;
        // an own block given as a state is placed again at the copy's position when built; a focused block stays as it is
        if (ownBlockState != null) b.blockState = ownBlockState;
        else b.block = block;
        b.score = score;
        b.hasScore = hasScore;
        b.subjects.putAll(subjects);
        b.random = random;
        b.target = target;
        return b;
    }

    @Override
    public String toString() {
        return "RuleContext[level=" + level.dimension().location() + (position != null ? ", position=" + position.toShortString() : "")
                + (part != null ? ", part=" + part : "") + (actor != null ? ", actor=" + actor.getGameProfile().getName() : "")
                + (item != null ? ", item=" + item : "") + (fluid != null ? ", fluid=" + fluid : "")
                + (entity != null ? ", entity=" + entity.getUUID() : "") + (block != null ? ", " + block : "")
                + (hasScore ? ", score=" + score : "") + (subjects.isEmpty() ? "" : ", subjects=" + subjects)
                + (target != null ? ", target=" + target.identity().asKey() : "") + "]";
    }

    /** Builds a {@link RuleContext}. Every setter is optional. */
    public static final class Builder {
        private final Level level;
        @Nullable private BlockPos position;
        @Nullable private String part;
        @Nullable private Player actor;
        @Nullable private ItemStack item;
        @Nullable private FluidStack fluid;
        @Nullable private Entity entity;
        private boolean entityUntilRemoved;
        @Nullable private Subject block;
        @Nullable private BlockState blockState;
        private double score;
        private boolean hasScore;
        private final Map<String, Subject> subjects = new LinkedHashMap<>();
        @Nullable private RandomSource random;
        @Nullable private TargetView target;

        private Builder(final Level level) {
            this.level = level;
        }

        public Builder position(@Nullable final BlockPos position) {
            this.position = position == null ? null : position.immutable();
            return this;
        }

        public Builder part(@Nullable final String part) {
            this.part = part;
            return this;
        }

        public Builder actor(@Nullable final Player actor) {
            this.actor = actor;
            return this;
        }

        /** Copies the stack: later changes to the caller's stack do not reach the context, nor the reverse. */
        public Builder item(@Nullable final ItemStack item) {
            this.item = item == null ? null : item.copy();
            return this;
        }

        /** Copies the stack, as {@link #item(ItemStack)} does. */
        public Builder fluid(@Nullable final FluidStack fluid) {
            this.fluid = fluid == null ? null : fluid.copy();
            return this;
        }

        /** The entity the question is about: held by reference, nothing stored on it. Since 0.4.0. */
        public Builder entity(@Nullable final Entity entity) {
            this.entity = entity;
            this.entityUntilRemoved = false;
            return this;
        }

        /**
         * The entity the question is about, present until it is removed, even once dead (as {@link Subject#entityUntilRemoved}):
         * for a question asked while it dies. Since 0.5.0.
         */
        public Builder entityUntilRemoved(@Nullable final Entity entity) {
            this.entity = entity;
            this.entityUntilRemoved = true;
            return this;
        }

        /**
         * The context's own block: this state, at {@link #position(BlockPos)} (fixed: the level is not read). A context
         * with an own block needs a position; {@link #build()} refuses one without. Null clears it. Since 0.5.0.
         */
        public Builder block(@Nullable final BlockState state) {
            this.blockState = state;
            this.block = null;
            return this;
        }

        /** A score from 0 to 1. Refuses anything outside that range, or not a number. */
        public Builder score(final double score) {
            if (!(score >= 0.0 && score <= 1.0)) throw new IllegalArgumentException("a score must be from 0 to 1, not " + score);
            this.score = score;
            this.hasScore = true;
            return this;
        }

        /** Clears the score. */
        public Builder noScore() {
            this.hasScore = false;
            this.score = 0.0;
            return this;
        }

        /**
         * A named subject. A second subject under a name replaces the first. Refuses a name that is not 1 to 64
         * characters of {@code a-z}, {@code 0-9} and {@code _}. Since 0.4.0.
         */
        public Builder subject(final String name, final Subject subject) {
            if (!Subject.isValidName(name)) throw new IllegalArgumentException("a subject's name is 1 to 64 characters of a-z, 0-9 and _, not \"" + name + "\"");
            subjects.put(name, Objects.requireNonNull(subject, "subject"));
            return this;
        }

        /** {@code subject(name, Subject.item(stack))}: the stack is copied. Since 0.4.0. */
        public Builder itemSubject(final String name, final ItemStack stack) {
            return subject(name, Subject.item(stack));
        }

        /** {@code subject(name, Subject.fluid(stack))}: the stack is copied. Since 0.4.0. */
        public Builder fluidSubject(final String name, final FluidStack stack) {
            return subject(name, Subject.fluid(stack));
        }

        /** {@code subject(name, Subject.entity(entity))}. Since 0.4.0. */
        public Builder entitySubject(final String name, final Entity entity) {
            return subject(name, Subject.entity(entity));
        }

        /** {@code subject(name, Subject.block(level, pos))}, in this builder's level: a live block. Since 0.5.0. */
        public Builder blockSubject(final String name, final BlockPos pos) {
            return subject(name, Subject.block(level, pos));
        }

        /** {@code subject(name, Subject.block(level, pos, state))}, in this builder's level: a fixed block. Since 0.5.0. */
        public Builder blockSubject(final String name, final BlockPos pos, final BlockState state) {
            return subject(name, Subject.block(level, pos, state));
        }

        /** Takes a subject off (for a {@link RuleContext#toBuilder()} copy). Since 0.4.0. */
        public Builder noSubject(final String name) {
            subjects.remove(name);
            return this;
        }

        /** The random source every random rule draws from: shared, not copied, so draws advance it. Since 0.4.0. */
        public Builder random(final RandomSource random) {
            this.random = Objects.requireNonNull(random, "random");
            return this;
        }

        /**
         * A fresh random source from this seed ({@code new XoroshiroRandomSource(seed)}, which mixes the seed first, so
         * neighbouring seeds such as tick counts or entity IDs give unrelated draws; vanilla's {@code RandomSource.create}
         * does not, and its first draws for seeds 0 to 39 fell on the same side of one half). Two contexts built with the
         * same seed, asked the same rules in the same order, give the same answers. Since 0.4.0.
         */
        public Builder seed(final long seed) {
            this.random = new XoroshiroRandomSource(seed);
            return this;
        }

        /** The target the question is about; null clears it. Since 0.9.0. */
        public Builder target(@Nullable final TargetView target) {
            this.target = target;
            return this;
        }

        public RuleContext build() {
            Subject ownBlock = block;
            if (blockState != null) {
                if (position == null) throw new IllegalStateException("a context's own block needs a position");
                ownBlock = Subject.block(level, position, blockState);
            }
            return new RuleContext(level, position, part, actor, item, fluid, entity, entityUntilRemoved, ownBlock, blockState, score, hasScore,
                    subjects.isEmpty() ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(subjects)), random, target);
        }
    }
}
