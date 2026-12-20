package dev.acemagex.qualia.life;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.EntityValues;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Qualia on living things: breeding and spawn rules (run by NeoForge's events and by hand), the copy at a player's
 * respawn after death by each quale's {@code on_death} and its {@code then} outcomes, and the copy at a mob's
 * conversion followed by the spawn rules for {@code conversion} (suite/qualia/docs/breeding-spawning.md,
 * suite/qualia/docs/entities.md).
 */
public final class Life {

    private static final Logger LOG = LogUtils.getLogger();

    private final QualiaCore core;
    private final LifeRules rules = new LifeRules();
    /** Players marked by a death clone, with the values they keep, until their respawn finishes. Not saved. */
    private final Map<UUID, Optional<QualiaValues>> pending = new ConcurrentHashMap<>();
    /** Each quale's {@code then} outcome, read once per definition (keyed by the definition object). */
    private final Map<Quale, Optional<Outcome>> deathOutcomes = new ConcurrentHashMap<>();
    /** The definitions {@link #deathOutcomes} was filled for (server thread only). */
    private QualeSet deathOutcomesFor;

    public Life(final QualiaCore core) {
        this.core = core;
    }

    public LifeRules rules() {
        return rules;
    }

    /** The server stopped. */
    public void clear() {
        rules.clear();
        pending.clear();
        deathOutcomes.clear();
    }

    private static boolean matches(final LifeRule rule, final Object type) {
        final EntityType<?> t = (EntityType<?>) type;
        if (rule.types().contains(BuiltInRegistries.ENTITY_TYPE.getKey(t))) return true;
        for (final ResourceLocation tag : rule.tags()) {
            if (t.is(TagKey.create(Registries.ENTITY_TYPE, tag))) return true;
        }
        return false;
    }

    private List<LifeRule> matching(final LifeRule.Kind kind, final Entity entity) {
        return rules.matching(kind, entity.getType(), Life::matches);
    }

    /** Refuses a base context whose level is not {@code level} (B-114, H6). */
    static void requireLevel(final Level level, @Nullable final RuleContext base) {
        Objects.requireNonNull(level, "level");
        if (base != null && base.level() != level) {
            throw new IllegalArgumentException("Qualia: the base context's level does not match the level given");
        }
    }

    /**
     * A fresh builder for {@code level}, copied from {@code base} with {@link RuleContext#toBuilder()} so the caller's
     * context is never changed (its random source is shared, as {@code toBuilder()} shares it), or started empty when
     * {@code base} is null. Refuses a {@code base} whose level is not {@code level} (B-114, H6).
     */
    static RuleContext.Builder copyBase(final Level level, @Nullable final RuleContext base) {
        requireLevel(level, base);
        return base != null ? base.toBuilder() : RuleContext.of(level);
    }

    // ---- breeding

    /** NeoForge's birth event, listened to last; a cancelled birth makes no child and is not heard. */
    public void onBaby(final BabyEntitySpawnEvent e) {
        final Entity child = e.getChild();
        if (child == null || !(child.level() instanceof ServerLevel level)) return;
        breed(level, e.getParentA(), e.getParentB(), child, e.getCausedByPlayer(), null);
    }

    /** Runs every breeding rule for the child's type. @return how many entries and outcomes ran */
    public int breed(final ServerLevel level, final Entity parentA, final Entity parentB, final Entity child, @Nullable final Player player,
            @Nullable final RuleContext base) {
        requireLevel(level, base);
        final List<LifeRule> found = matching(LifeRule.Kind.BREEDING, child);
        if (found.isEmpty()) return 0;
        final RuleContext.Builder b = copyBase(level, base).position(child.blockPosition()).entity(child)
                .entitySubject(LifeReader.PARENT_A, parentA).entitySubject(LifeReader.PARENT_B, parentB).entitySubject(LifeReader.OFFSPRING, child);
        if (player != null) b.actor(player).entitySubject(LifeReader.PLAYER, player);
        final RuleContext ctx = b.build();
        int ran = 0;
        for (final LifeRule rule : found) {
            for (final LifeRule.Entry entry : rule.entries()) ran += runEntry(entry, ctx);
            if (rule.outcome().isPresent()) {
                rule.outcome().get().apply(ctx, Outputs.none());
                ran++;
            }
        }
        return ran;
    }

    /** One breeding entry on the context's subjects: 1 when it wrote, 0 when nothing could be read. */
    private int runEntry(final LifeRule.Entry e, final RuleContext ctx) {
        final Quale q = e.quale();
        final int value;
        if (e.value().isPresent()) {
            value = e.value().getAsInt();
        } else if (e.number().isPresent()) {
            final double n = e.number().get().value(ctx);
            final OptionalInt v = Double.isFinite(n) ? q.shape().fromNumber(n) : OptionalInt.empty();
            if (v.isEmpty()) return 0;
            final int read = q.shape().land(v.getAsInt());
            value = e.through().map(t -> t.apply(q.shape(), read)).orElse(read);
        } else {
            final List<Portion> portions = new ArrayList<>();
            for (final String name : e.from()) {
                final Optional<Entity> parent = ctx.subject(name).filter(Subject::present).flatMap(Subject::entity);
                parent.ifPresent(p -> portions.add(new Portion(core.read(p, q), 1)));
            }
            if (portions.isEmpty()) return 0;
            final int read = e.pick() != CarryRule.Pick.NONE
                    ? CarryRule.pick(portions, true, ctx.random().nextDouble())
                    : q.shape().combine(e.combining().orElseThrow(), portions);
            value = e.through().map(t -> t.apply(q.shape(), read)).orElse(read);
        }
        final QualeSet set = core.definitions().server();
        boolean wrote = false;
        for (final String name : e.to()) {
            final Optional<Entity> target = ctx.subject(name).filter(Subject::present).flatMap(Subject::entity);
            if (target.isEmpty()) continue;
            final DataResult<?> r = core.put(target.get(), q, value, set);
            if (r.error().isEmpty()) wrote = true;
        }
        return wrote ? 1 : 0;
    }

    // ---- spawning

    /**
     * NeoForge's spawn event, listened to last and even when cancelled (a cancelled event still spawns the mob; only
     * {@code isSpawnCancelled()} stops it). Skipped: a spawn that is cancelled, world generation (its level is not a
     * {@link ServerLevel}), and conversions (run after Qualia's copy instead). A type no rule names costs one lookup.
     */
    public void onFinalizeSpawn(final FinalizeSpawnEvent e) {
        if (e.isSpawnCancelled() || e.getSpawnType() == MobSpawnType.CONVERSION) return;
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        final List<LifeRule> found = matching(LifeRule.Kind.SPAWN, e.getEntity());
        if (found.isEmpty()) return;
        runSpawn(level, e.getEntity(), e.getSpawnType().name().toLowerCase(Locale.ROOT), found, null, true, null, e.getX(), e.getY(), e.getZ());
    }

    /** Runs every spawn rule for the entity's type and this spawn type, by hand. @return how many outcomes ran */
    public int spawned(final ServerLevel level, final Entity entity, final String spawnType, @Nullable final Player player, @Nullable final RuleContext base) {
        requireLevel(level, base);
        final List<LifeRule> found = matching(LifeRule.Kind.SPAWN, entity);
        if (found.isEmpty()) return 0;
        return runSpawn(level, entity, spawnType, found, player, false, base, entity.getX(), entity.getY(), entity.getZ());
    }

    private int runSpawn(final ServerLevel level, final Entity entity, final String spawnType, final List<LifeRule> found, @Nullable final Player given,
            final boolean search, @Nullable final RuleContext base, final double x, final double y, final double z) {
        final List<LifeRule> run = new ArrayList<>();
        int within = 0;
        boolean readsPlayer = false;
        for (final LifeRule r : found) {
            if (!r.spawnTypes().isEmpty() && !r.spawnTypes().contains(spawnType)) continue;
            if (r.spawnTypes().isEmpty() && LifeReader.NOT_COVERED.contains(spawnType)) continue;
            run.add(r);
            if (r.readsPlayer()) {
                readsPlayer = true;
                within = Math.max(within, r.playerWithin());
            }
        }
        if (run.isEmpty()) return 0;
        // the nearest player, searched for only when a rule that ran may read one: a pass over the level's players
        final Player nearest = given != null ? given
                : search && readsPlayer ? level.getNearestPlayer(x, y, z, within, EntitySelector.NO_SPECTATORS) : null;
        int ran = 0;
        for (final LifeRule r : run) {
            final Player p = nearest != null && (given != null || nearest.distanceToSqr(x, y, z) <= (double) r.playerWithin() * r.playerWithin()) ? nearest : null;
            final RuleContext.Builder b = copyBase(level, base).position(BlockPos.containing(x, y, z)).entity(entity)
                    .entitySubject(LifeReader.ENTITY, entity);
            if (p != null) b.actor(p).entitySubject(LifeReader.PLAYER, p);
            else b.actor(null).noSubject(LifeReader.PLAYER);
            r.outcome().orElseThrow().apply(b.build(), Outputs.none());
            ran++;
        }
        return ran;
    }

    // ---- conversion

    /**
     * After a mob converts (the game posted the conversion event): every value of the old mob is copied onto the new
     * one (its values win over any the new one already has), then the spawn rules for {@code conversion} run on it.
     */
    public void onConvert(final LivingConversionEvent.Post e) {
        final Entity old = e.getEntity();
        final Entity outcome = e.getOutcome();
        if (outcome == null || !(outcome.level() instanceof ServerLevel level)) return;
        final EntityValues entities = core.entities();
        final QualiaValues before = entities.get(old);
        if (before != null) {
            final QualeSet set = core.definitions().server();
            final Map<ResourceLocation, Integer> merged = new TreeMap<>(QualeSet.ORDER);
            final QualiaValues already = entities.get(outcome);
            if (already != null) merged.putAll(already.map());
            // every value of a quale on entities; an undeclared quale's value too, kept untouched as on stacks; a
            // declared quale whose file no longer lists entity is not carried over
            before.map().forEach((qid, v) -> {
                final Optional<Quale> q = set.get(qid);
                if (q.isEmpty() || q.get().carries(dev.acemagex.qualia.api.Carrier.ENTITY)) merged.put(qid, v);
            });
            entities.put(outcome, Values.land(merged, set.lookup()), set.lookup());
        }
        final List<LifeRule> found = matching(LifeRule.Kind.SPAWN, outcome);
        if (!found.isEmpty()) runSpawn(level, outcome, "conversion", found, null, true, null, outcome.getX(), outcome.getY(), outcome.getZ());
    }

    // ---- a player's death

    /** A player is cloned: after a death, the values each quale keeps are held until the respawn finishes. */
    public void onClone(final PlayerEvent.Clone e) {
        if (!e.isWasDeath() || e.getEntity().level().isClientSide()) return;
        final QualiaValues kept = DeathCopy.kept(core.entities().get(e.getOriginal()), core.definitions().server().lookup());
        pending.put(e.getEntity().getUUID(), Optional.ofNullable(kept));
    }

    /**
     * A player respawned. Only for one a death clone marked, and never on leaving the End: puts the kept values on the
     * new player, then runs each quale's {@code then} outcome in quale ID order, subject {@code player}.
     */
    public void onRespawn(final PlayerEvent.PlayerRespawnEvent e) {
        final Player player = e.getEntity();
        final Optional<QualiaValues> kept = pending.remove(player.getUUID());
        if (kept == null || e.isEndConquered() || !(player.level() instanceof ServerLevel level)) return;
        final QualeSet set = core.definitions().server();
        core.entities().put(player, kept.orElse(null), set.lookup());
        // the outcomes read for an earlier load's definitions are dropped once the definitions are a new set
        if (deathOutcomesFor != set) {
            deathOutcomes.clear();
            deathOutcomesFor = set;
        }
        for (final Quale q : set.all()) {
            final Optional<JsonElement> then = q.onDeath().then();
            if (then.isEmpty()) continue;
            final Optional<Outcome> outcome = deathOutcomes.computeIfAbsent(q, x -> {
                final DataResult<Outcome> r = HeddleApi.rules(level.registryAccess()).outcome(then.get());
                r.error().ifPresent(err -> LOG.error("Qualia: {}'s on_death outcome does not read: {}", q.id(), err.message()));
                return r.result();
            });
            if (outcome.isEmpty()) continue;
            final RuleContext ctx = RuleContext.of(level).position(player.blockPosition()).actor(player).entity(player).entitySubject(LifeReader.PLAYER, player).build();
            outcome.get().apply(ctx, Outputs.none());
        }
    }
}
