package dev.acemagex.heddle.vanilla;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.heddle.api.Verdict;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootContextUser;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The mapping between a Heddle {@link RuleContext} and a vanilla {@link LootContext}, both ways (suite/heddle/docs/rules-vanilla-bridge.md).
 * Internal.
 *
 * <p>Into vanilla: built as {@code /execute if predicate} builds its context ({@code ExecuteCommand.checkCustomPredicate}),
 * against Heddle's own parameter set in which every parameter is optional, with the rule context's random source.
 * From vanilla: the loot context's parameters become named subjects under vanilla's own parameter names.
 */
public final class LootBridge {

    private static final Logger LOG = LogUtils.getLogger();

    /** Every vanilla loot parameter, in a fixed order. */
    static final List<LootContextParam<?>> ALL = List.of(LootContextParams.THIS_ENTITY, LootContextParams.LAST_DAMAGE_PLAYER,
            LootContextParams.DAMAGE_SOURCE, LootContextParams.ATTACKING_ENTITY, LootContextParams.DIRECT_ATTACKING_ENTITY,
            LootContextParams.ORIGIN, LootContextParams.BLOCK_STATE, LootContextParams.BLOCK_ENTITY, LootContextParams.TOOL,
            LootContextParams.EXPLOSION_RADIUS, LootContextParams.ENCHANTMENT_LEVEL, LootContextParams.ENCHANTMENT_ACTIVE);

    /** Heddle's own parameter set: every parameter optional, so building params can never refuse what a context holds. */
    static final LootContextParamSet ANY = setWithout(null);

    /** For each parameter (in {@link #ALL}'s order), the set of every other parameter: what finding a predicate's needs validates against. */
    private static final List<LootContextParamSet> ANY_BUT = allButEach();

    /** The subject names a loot context's things arrive under, and vanilla reads back: vanilla's own parameter names. */
    public static final String THIS_ENTITY = "this_entity";
    public static final String ATTACKING_ENTITY = "attacking_entity";
    public static final String DIRECT_ATTACKING_ENTITY = "direct_attacking_entity";
    public static final String LAST_DAMAGE_PLAYER = "last_damage_player";
    public static final String TOOL = "tool";
    public static final String BLOCK_STATE = "block_state";

    /**
     * How many bridge crossings may nest on one thread. Each crossing builds a fresh loot context with a fresh visited
     * set, so vanilla's own loop guard cannot see a loop that passes through Heddle (a predicate file holding a
     * {@code heddle:rule} whose rule names that predicate file): this counter stops it before the stack does.
     */
    static final int MAX_DEPTH = 16;
    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    private static final AtomicBoolean TOO_DEEP_LOGGED = new AtomicBoolean();

    private LootBridge() {
    }

    /** Enters one crossing: false (and nothing entered) when {@link #MAX_DEPTH} crossings are already open on this thread. */
    static boolean enter() {
        final int[] d = DEPTH.get();
        if (d[0] >= MAX_DEPTH) return false;
        d[0]++;
        return true;
    }

    /** Leaves a crossing {@link #enter()} opened. */
    static void exit() {
        DEPTH.get()[0]--;
    }

    /** The answer when crossings nest too deep: no, with a reason, and one error in the log (once per launch). */
    static Verdict tooDeep(final Object source) {
        if (TOO_DEEP_LOGGED.compareAndSet(false, true)) {
            LOG.error("Heddle: rules and vanilla predicates call each other more than {} deep (a loop through a predicate file?); answering no: {}", MAX_DEPTH, source);
        }
        return Verdict.no(Component.translatableWithFallback("heddle.condition.predicate.loop", "Predicates and rules call each other in a loop"));
    }

    /** What only a reload replaces: the server's reloadable registries holder (a loot context's resolver is new at every call). */
    static Object load(final LootContext lc) {
        return lc.getLevel().getServer().reloadableRegistries();
    }

    private static LootContextParamSet setWithout(@Nullable final LootContextParam<?> left) {
        final LootContextParamSet.Builder b = new LootContextParamSet.Builder();
        for (final LootContextParam<?> p : ALL) if (p != left) b.optional(p);
        return b.build();
    }

    private static List<LootContextParamSet> allButEach() {
        final List<LootContextParamSet> sets = new ArrayList<>();
        for (final LootContextParam<?> p : ALL) sets.add(setWithout(p));
        return List.copyOf(sets);
    }

    /** A loot context made from a rule's context, or null when its level is not a server level. */
    @Nullable
    static LootContext toLoot(final RuleContext ctx) {
        if (!(ctx.level() instanceof ServerLevel level)) return null;
        final LootParams.Builder b = new LootParams.Builder(level);
        final Entity thisEntity = ctx.entity()
                .or(() -> entitySubject(ctx, THIS_ENTITY))
                .orElse(ctx.actor().orElse(null));
        final Vec3 origin = ctx.position().map(Vec3::atCenterOf).orElse(thisEntity == null ? null : thisEntity.position());
        final ItemStack tool = ctx.item().or(() -> ctx.subject(TOOL).flatMap(Subject::item)).orElse(null);
        final BlockState block = ctx.block().or(() -> ctx.subject(BLOCK_STATE).flatMap(Subject::blockState)).orElse(null);
        final Player lastPlayer = entitySubject(ctx, LAST_DAMAGE_PLAYER).filter(e -> e instanceof Player).map(e -> (Player) e).orElse(null);
        b.withOptionalParameter(LootContextParams.THIS_ENTITY, thisEntity);
        b.withOptionalParameter(LootContextParams.ORIGIN, origin);
        b.withOptionalParameter(LootContextParams.TOOL, tool);
        b.withOptionalParameter(LootContextParams.BLOCK_STATE, block);
        b.withOptionalParameter(LootContextParams.ATTACKING_ENTITY, entitySubject(ctx, ATTACKING_ENTITY).orElse(null));
        b.withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, entitySubject(ctx, DIRECT_ATTACKING_ENTITY).orElse(null));
        b.withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, lastPlayer);
        return new LootContext.Builder(b.create(ANY)).withOptionalRandomSource(ctx.random()).create(Optional.empty());
    }

    private static Optional<Entity> entitySubject(final RuleContext ctx, final String name) {
        return ctx.subject(name).flatMap(Subject::entity);
    }

    /**
     * A rule context made from a loot context. {@code made} is the stack a loot function is making (the context's own
     * item), or null in a loot condition (whose own item is the tool).
     */
    public static RuleContext fromLoot(final LootContext lc, @Nullable final ItemStack made) {
        final RuleContext.Builder b = RuleContext.of(lc.getLevel()).random(lc.getRandom());
        final Vec3 origin = lc.getParamOrNull(LootContextParams.ORIGIN);
        final BlockPos pos = origin == null ? null : BlockPos.containing(origin);
        b.position(pos);
        // An entity's loot is rolled in die(), at no health: until removed, not only while alive.
        final Entity thisEntity = lc.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (thisEntity != null) {
            b.entityUntilRemoved(thisEntity);
            b.subject(THIS_ENTITY, Subject.entityUntilRemoved(thisEntity));
        }
        final Entity attacker = lc.getParamOrNull(LootContextParams.ATTACKING_ENTITY);
        if (attacker != null) b.subject(ATTACKING_ENTITY, Subject.entityUntilRemoved(attacker));
        final Entity direct = lc.getParamOrNull(LootContextParams.DIRECT_ATTACKING_ENTITY);
        if (direct != null) b.subject(DIRECT_ATTACKING_ENTITY, Subject.entityUntilRemoved(direct));
        final Player lastPlayer = lc.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
        if (lastPlayer != null) {
            b.subject(LAST_DAMAGE_PLAYER, Subject.entityUntilRemoved(lastPlayer));
            b.actor(lastPlayer);
        } else if (thisEntity instanceof Player p) {
            b.actor(p);
        }
        final ItemStack tool = lc.getParamOrNull(LootContextParams.TOOL);
        if (tool != null) b.itemSubject(TOOL, tool);
        if (made != null) b.item(made);
        else if (tool != null) b.item(tool);
        final BlockState state = lc.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state != null && pos != null) {
            b.block(state);
            b.blockSubject(BLOCK_STATE, pos, state);
        }
        return b.build();
    }

    /** The parameters a loot context holds, by vanilla's names (for a reason). */
    static Set<LootContextParam<?>> supplied(final LootContext lc) {
        final Set<LootContextParam<?>> out = new LinkedHashSet<>();
        for (final LootContextParam<?> p : ALL) if (lc.hasParam(p)) out.add(p);
        return out;
    }

    /**
     * The parameters a condition or number provider refers to, as vanilla's validator reports them: those whose absence
     * from Heddle's set adds a problem. Thirteen validations; the caller caches the answer per load.
     */
    static Set<LootContextParam<?>> referenced(final LootContextUser user, final HolderGetter.Provider resolver) {
        final int base = problems(user, ANY, resolver);
        final Set<LootContextParam<?>> out = new LinkedHashSet<>();
        for (int i = 0; i < ALL.size(); i++) {
            if (problems(user, ANY_BUT.get(i), resolver) > base) out.add(ALL.get(i));
        }
        return out;
    }

    private static int problems(final LootContextUser user, final LootContextParamSet set, final HolderGetter.Provider resolver) {
        final ProblemReporter.Collector collector = new ProblemReporter.Collector();
        user.validate(new ValidationContext(collector, set, resolver));
        return collector.get().size();
    }

    /** A parameter's vanilla name, as written in loot tables ({@code this_entity}). */
    static String name(final LootContextParam<?> p) {
        return p.getName().getPath();
    }
}
