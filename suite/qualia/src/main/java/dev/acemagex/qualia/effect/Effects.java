package dev.acemagex.qualia.effect;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeChangedEvent;
import dev.acemagex.qualia.quale.DefinitionsValue;
import dev.acemagex.qualia.quale.QualeSet;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/**
 * What a quale does, at run time (suite/qualia/docs/effects-attributes.md): reconciles an entity's attribute modifiers, mob
 * effects and particle entries with the loaded effect files when a value is written, when it joins a level, when the
 * rules reload and by hand; gives items their modifiers when the game asks a stack; keeps the health share; sends the
 * particles. Server side except the item listener, which runs wherever the game asks and reads that side's files.
 */
public final class Effects {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new Gson();
    /** Heddle's guidance for a channel's size; past it the load logs one warning. */
    public static final int SYNC_GUIDANCE = 64 * 1024;

    /** Why a reconcile runs: only a write fires a particle entry's {@code on_gain} burst. */
    public enum Reason { WRITE, JOIN, RELOAD, HAND }

    /** What Qualia holds on one entity, for {@code /qualia effects}. */
    public record Held(int modifiers, int effects, int particles) {
    }

    private final QualiaCore core;
    private final Supplier<AttachmentType<KeptHealth>> healthType;
    private final Supplier<AttachmentType<AppliedEffects>> recordType;
    private final Supplier<Optional<DefinitionsValue>> clientChannel;
    private final BiFunction<QualeSet, Function<JsonElement, DataResult<Quantity>>, EffectReader> clientReader;
    private final EffectFiles server = new EffectFiles();
    private volatile ClientView client = new ClientView(null, null, null, new EffectFiles());
    /** The client's level (0.6.0), handed over by the client entry point; always empty on a dedicated server. */
    private volatile Supplier<Optional<Level>> clientLevel = Optional::empty;
    /** Every attribute any effect file named since the server started: where stray modifiers are looked for. */
    private final Set<ResourceLocation> attributesSeen = ConcurrentHashMap.newKeySet();
    /** "type attribute" pairs already logged as lacking, this load. */
    private final Set<String> lackingLogged = ConcurrentHashMap.newKeySet();
    /**
     * Item effect files already logged on the client as naming a server-only type in a {@code number} formula (B-114,
     * H8). Emptied when the {@code qualia:effect_files} channel updates and when it is cleared on leaving a world.
     */
    private final Set<ResourceLocation> clientServerOnlyLogged = ConcurrentHashMap.newKeySet();
    /** Per level, the entities with particle entries that hold, and those entries. Server thread only. */
    private final Map<ResourceKey<Level>, Map<LivingEntity, List<EffectFile.ParticleEntry>>> particles = new HashMap<>();
    /**
     * Per level, the entities to reconcile again at a game time: Qualia's instance hidden under a timed potion and no
     * longer wanted as it is (B-114). The game posts no event when the potion runs out and the hidden instance comes
     * back on top, so the reconcile looks again then. Server thread only.
     */
    private final Map<ResourceKey<Level>, Map<LivingEntity, Long>> due = new HashMap<>();

    private record ClientView(Object source, Object definitions, Object registries, EffectFiles files) {
    }

    /**
     * @param clientChannel the {@code qualia:effect_files} channel's client value: on a dedicated server always empty
     */
    public Effects(final QualiaCore core, final Supplier<AttachmentType<KeptHealth>> healthType, final Supplier<AttachmentType<AppliedEffects>> recordType,
            final Supplier<Optional<DefinitionsValue>> clientChannel) {
        this(core, healthType, recordType, clientChannel, (defs, numbers) -> new EffectReader(defs.lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey,
                BuiltInRegistries.ITEM::containsKey, BuiltInRegistries.ATTRIBUTE::containsKey, BuiltInRegistries.MOB_EFFECT::containsKey,
                j -> DataResult.error(() -> "particles are not read on a client"), numbers));
    }

    /** For plain tests, which have no bootstrapped game registries. */
    Effects(final QualiaCore core, final Supplier<AttachmentType<KeptHealth>> healthType, final Supplier<AttachmentType<AppliedEffects>> recordType,
            final Supplier<Optional<DefinitionsValue>> clientChannel,
            final BiFunction<QualeSet, Function<JsonElement, DataResult<Quantity>>, EffectReader> clientReader) {
        this.core = core;
        this.healthType = healthType;
        this.recordType = recordType;
        this.clientChannel = clientChannel;
        this.clientReader = clientReader;
    }

    // ---- files

    /**
     * The client entry point hands over the client's level (0.6.0, suite/qualia/docs/effects-attributes.md), so a client reads an
     * item file's {@code number} with its registries and computes it for the tooltip. Common code names no client class.
     */
    public void setClientLevel(final Supplier<Optional<Level>> level) {
        clientLevel = level;
    }

    public EffectFiles server() {
        return server;
    }

    /** Called by the reload listener with what it accepted and refused. */
    public void setServer(final EffectFiles.Loaded loaded) {
        server.set(loaded);
        lackingLogged.clear();
        for (final EffectFile f : loaded.files()) for (final EffectFile.AttributeEntry a : f.attributes()) attributesSeen.add(a.attribute());
        final int size = channelSize(channelValue());
        if (size > SYNC_GUIDANCE) {
            LOG.warn("Qualia: the item effect files sent to clients take {} bytes, past Heddle's guidance of {}; past 1,000,000 Heddle refuses to send them, and clients' tooltips then lose or keep stale bonus lines (the server still applies them)",
                    size, SYNC_GUIDANCE);
        }
    }

    public void serverStopped() {
        server.clear();
        attributesSeen.clear();
        particles.clear();
        due.clear();
    }

    /** Whether any loaded effect file drives this quale (server). */
    public boolean hasEffects(final ResourceLocation quale) {
        return server.drives(quale);
    }

    /** The {@code qualia:effect_files} channel's value: each item file's ID and JSON. Entity files are not sent. */
    public DefinitionsValue channelValue() {
        final List<DefinitionsValue.Entry> entries = new ArrayList<>();
        for (final EffectFile f : server.loaded().files()) if (f.onItems()) entries.add(new DefinitionsValue.Entry(f.id(), GSON.toJson(f.source())));
        return new DefinitionsValue(entries);
    }

    private static int channelSize(final DefinitionsValue value) {
        int n = 0;
        for (final DefinitionsValue.Entry e : value.entries()) n += e.id().toString().getBytes(StandardCharsets.UTF_8).length + e.json().getBytes(StandardCharsets.UTF_8).length + 6;
        return n;
    }

    /** Leaving a world (B-114, H5, H8): drops the client's item files, what they were read from, and its once-per-file tooltip log set. */
    public void clearClient() {
        client = new ClientView(null, null, null, new EffectFiles());
        clientServerOnlyLogged.clear();
    }

    /** Whether the client's view holds item files, a channel value, or tooltip log state from a world. */
    boolean holdsClient() {
        return client.source() != null || client.definitions() != null || client.registries() != null
                || !client.files().loaded().files().isEmpty() || !clientServerOnlyLogged.isEmpty();
    }

    /** Whether {@code file} has already logged its server-only tooltip notice since the last channel update or clear. */
    boolean loggedServerOnly(final ResourceLocation file) {
        return clientServerOnlyLogged.contains(file);
    }

    /** The client's item files, read again whenever the channel's value or the client's definitions change. */
    public EffectFiles clientFiles() {
        final Optional<DefinitionsValue> v = clientChannel.get();
        final ClientView seen = client;
        if (v.isEmpty()) {
            if (seen.source() != null) {
                client = new ClientView(null, null, null, new EffectFiles());
                clientServerOnlyLogged.clear();
            }
            return client.files();
        }
        final QualeSet defs = core.definitions().client();
        // With a level, formulas are read with its registries and computed for the tooltip; before one exists, as in 8a.
        final Optional<Level> level = clientLevel.get();
        final Object registries = level.<Object>map(Level::registryAccess).orElse(null);
        if (seen.source() == v.get() && seen.definitions() == defs && seen.registries() == registries) return seen.files();
        final Function<JsonElement, DataResult<Quantity>> numbers = level.isPresent() ? HeddleApi.rules(level.get().registryAccess())::quantity
                : j -> DataResult.success(EffectReader.NOT_ON_CLIENT);
        final EffectReader reader = clientReader.apply(defs, numbers);
        final Map<ResourceLocation, JsonElement> files = new LinkedHashMap<>();
        for (final DefinitionsValue.Entry e : v.get().entries()) {
            try {
                files.put(e.id(), JsonParser.parseString(e.json()));
            } catch (final RuntimeException bad) {
                LOG.error("Qualia: the synced effect file {} could not be read: {}", e.id(), bad.toString());
            }
        }
        final EffectFiles.Loaded loaded = EffectFiles.load(files, reader);
        loaded.refused().forEach((id, why) -> LOG.error("Qualia: the synced effect file is left out on this side: {}", why));
        final EffectFiles made = new EffectFiles();
        made.set(loaded);
        client = new ClientView(v.get(), defs, registries, made);
        if (seen.source() != null && seen.source() != v.get()) clientServerOnlyLogged.clear();
        return made;
    }

    /** Tags changed: the lazy maps are cleared; on the server's data load, every loaded living entity is reconciled once. */
    public void onTags(final TagsUpdatedEvent e) {
        if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            client.files().tagsChanged();
            return;
        }
        server.tagsChanged();
        final MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        if (s != null) reloadPass(s);
    }

    /**
     * The reload pass: every loaded living entity's held and worn items' modifiers put back from the current files, then
     * the entity reconciled. Run after a data reload, and by hand by {@code /qualia effects reload} (a test cannot post
     * the reload's event without running every other mod's listener too). Returns how many entities it passed over.
     */
    public int reloadPass(final MinecraftServer s) {
        int n = 0;
        for (final ServerLevel level : s.getAllLevels()) {
            final List<LivingEntity> living = new ArrayList<>();
            for (final Entity entity : level.getAllEntities()) if (entity instanceof LivingEntity le && !le.isRemoved()) living.add(le);
            for (final LivingEntity le : living) {
                reapplyItems(le);
                reconcile(le, Reason.RELOAD, level);
                n++;
            }
        }
        return n;
    }

    /** The client's channel value changed: its item maps and once-per-file tooltip log set go (the next ask reads the files again). */
    public void onClientUpdate() {
        client.files().tagsChanged();
        clientServerOnlyLogged.clear();
    }

    // ---- hooks

    public void onChanged(final QualeChangedEvent e) {
        if (!(e.entity() instanceof LivingEntity le) || le.level().isClientSide() || le.isRemoved()) return;
        if (!EffectPlan.changeReconciles(server.forEntity(le.getType()), e.quale())) return;
        reconcile(le, Reason.WRITE, le.level());
    }

    public void onJoin(final EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof LivingEntity le)) return;
        if (!EffectPlan.joinReconciles(!server.forEntity(le.getType()).isEmpty(), !attributesSeen.isEmpty(),
                le.hasData(recordType.get()), le.hasData(healthType.get()))) return;
        reconcile(le, Reason.JOIN, e.getLevel());
    }

    public void onLeave(final EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof LivingEntity le)) return;
        final Map<LivingEntity, List<EffectFile.ParticleEntry>> m = particles.get(e.getLevel().dimension());
        if (m != null) m.remove(le);
        final Map<LivingEntity, Long> d = due.get(e.getLevel().dimension());
        if (d != null) d.remove(le);
    }

    /** Reconciles the entity again once the instance over Qualia's has run out ({@code ticks} from now, plus one). */
    private void lookAgain(final LivingEntity le, final int ticks) {
        if (!(le.level() instanceof ServerLevel sl)) return;
        final long at = sl.getGameTime() + ticks + 1L;
        due.computeIfAbsent(sl.dimension(), k -> new IdentityHashMap<>()).merge(le, at, Math::min);
    }

    /** By hand: how many modifiers and effects changed. Server only; 0 on a client. */
    public int refresh(final Entity entity) {
        if (!(entity instanceof LivingEntity le) || le.level().isClientSide()) return 0;
        return reconcile(le, Reason.HAND, le.level());
    }

    /** What Qualia holds on an entity now. */
    public Held held(final Entity entity) {
        if (!(entity instanceof LivingEntity le)) return new Held(0, 0, 0);
        int mods = 0;
        for (final ResourceLocation rl : attributesSeen) {
            final AttributeInstance inst = instance(le, rl);
            if (inst == null) continue;
            for (final AttributeModifier m : inst.getModifiers()) if (EffectPlan.isEntityModifier(m.id())) mods++;
        }
        final AppliedEffects rec = le.getExistingDataOrNull(recordType.get());
        final Map<LivingEntity, List<EffectFile.ParticleEntry>> m = particles.get(le.level().dimension());
        final List<EffectFile.ParticleEntry> live = m == null ? null : m.get(le);
        return new Held(mods, rec == null ? 0 : rec.applied().size(), live == null ? 0 : live.size());
    }

    // ---- the reconcile

    /** Brings one living entity's modifiers, effects and particle entries in line with the files; returns how many changed. */
    public int reconcile(final LivingEntity le, final Reason why, final Level level) {
        final QualeSet set = core.definitions().server();
        final List<EffectFile> files = server.forEntity(le.getType());
        final RuleContext[] ctx = new RuleContext[1];
        final Supplier<RuleContext> context = () -> {
            if (ctx[0] == null) ctx[0] = RuleContext.of(level).entity(le).position(le.blockPosition()).build();
            return ctx[0];
        };

        // what the files want
        final Map<ResourceLocation, Map<ResourceLocation, EffectPlan.Want>> wanted = new LinkedHashMap<>();
        final EffectPlan.EffectWants effects = new EffectPlan.EffectWants();
        final List<EffectFile.ParticleEntry> live = new ArrayList<>();
        for (final EffectFile f : files) {
            final Optional<Quale> q = set.get(f.quale());
            if (q.isEmpty()) continue;
            final int stored = core.read(le, q.get());
            final boolean isStored = core.isStored(le, q.get());
            final double reading = q.get().shape().read(stored);
            for (final EffectFile.AttributeEntry a : f.attributes()) {
                if (!EffectPlan.applies(a.when(), true, stored)) continue;
                final double amount = EffectPlan.amount(a, reading, number(a.number(), context));
                if (amount == 0.0) continue;
                if (instance(le, a.attribute()) == null) {
                    final String key = BuiltInRegistries.ENTITY_TYPE.getKey(le.getType()) + " " + a.attribute();
                    if (lackingLogged.add(key)) LOG.info("Qualia: {} has no attribute {}, so {} skips that entry for it", BuiltInRegistries.ENTITY_TYPE.getKey(le.getType()), a.attribute(), f.id());
                    continue;
                }
                wanted.computeIfAbsent(a.attribute(), k -> new LinkedHashMap<>())
                        .put(EffectPlan.modifierId(f.id(), a.index(), EffectPlan.ENTITY), new EffectPlan.Want(amount, a.operation()));
            }
            for (final EffectFile.EffectEntry ef : f.effects()) {
                if (!EffectPlan.applies(ef.when(), isStored, stored)) continue;
                effects.want(ef, EffectPlan.amplifier(ef.amplifier(), reading, number(ef.amplifier().number(), context)));
            }
            for (final EffectFile.ParticleEntry p : f.particles()) if (EffectPlan.applies(p.when(), isStored, stored)) live.add(p);
        }

        // what is on it: Qualia's entity modifiers on every attribute any file named
        final Map<ResourceLocation, Map<ResourceLocation, EffectPlan.Want>> present = new LinkedHashMap<>();
        for (final ResourceLocation rl : attributesSeen) {
            final AttributeInstance inst = instance(le, rl);
            if (inst == null) continue;
            for (final AttributeModifier m : inst.getModifiers()) {
                if (EffectPlan.isEntityModifier(m.id())) present.computeIfAbsent(rl, k -> new LinkedHashMap<>()).put(m.id(), new EffectPlan.Want(m.amount(), m.operation()));
            }
        }

        final EffectPlan.ModifierPlan<ResourceLocation> plan = EffectPlan.modifiers(wanted, present);
        final float health = le.getHealth();
        final float oldMax = le.getMaxHealth();
        for (final EffectPlan.Remove<ResourceLocation> r : plan.removes()) {
            final AttributeInstance inst = instance(le, r.attribute());
            if (inst != null) inst.removeModifier(r.id());
        }
        for (final EffectPlan.Put<ResourceLocation> p : plan.puts()) {
            final AttributeInstance inst = instance(le, p.attribute());
            if (inst != null) inst.addOrUpdateTransientModifier(new AttributeModifier(p.id(), p.want().amount(), p.want().operation()));
        }
        health(le, plan.touches(maxHealth()), health, oldMax);
        int changed = plan.size();
        changed += effects(le, effects);
        particles(le, live, why, level);
        return changed;
    }

    private static DoubleSupplier number(final Optional<dev.acemagex.heddle.api.Quantity> number, final Supplier<RuleContext> context) {
        return () -> number.map(q -> q.value(context.get())).orElse(0.0);
    }

    private static ResourceLocation maxHealth() {
        return Attributes.MAX_HEALTH.unwrapKey().orElseThrow().location();
    }

    /** The kept health put back, or the share kept; then {@code qualia:health} kept exactly while a Qualia maximum-health modifier is on. */
    private void health(final LivingEntity le, final boolean touched, final float health, final float oldMax) {
        final KeptHealth kept = le.getExistingDataOrNull(healthType.get());
        final Float pending = kept == null ? null : kept.pending();
        if (!le.isDeadOrDying() && (pending != null || touched)) {
            final float h = EffectPlan.health(health, oldMax, le.getMaxHealth(), pending);
            if (!Float.isNaN(h)) le.setHealth(h);
        }
        if (kept != null) kept.clearPending();
        boolean ours = false;
        final AttributeInstance inst = le.getAttribute(Attributes.MAX_HEALTH);
        if (inst != null) for (final AttributeModifier m : inst.getModifiers()) if (EffectPlan.isEntityModifier(m.id())) ours = true;
        if (ours && kept == null) le.getData(healthType.get());
        else if (!ours && kept != null) le.removeData(healthType.get());
    }

    private int effects(final LivingEntity le, final EffectPlan.EffectWants wants) {
        final AppliedEffects rec = le.getExistingDataOrNull(recordType.get());
        final Map<ResourceLocation, Integer> recorded = rec == null ? Map.of() : rec.applied();
        if (recorded.isEmpty() && wants.amplifiers().isEmpty()) return 0;
        final Map<ResourceLocation, Integer> after = new LinkedHashMap<>();
        final Set<ResourceLocation> all = new java.util.LinkedHashSet<>(recorded.keySet());
        all.addAll(wants.amplifiers().keySet());
        int changed = 0;
        for (final ResourceLocation id : all) {
            final Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(id);
            if (holder.isEmpty()) continue;
            final Integer want = wants.amplifiers().get(id);
            final List<EffectPlan.Present> before = chain(le, holder.get());
            final EffectPlan.EffectStep step = EffectPlan.effectStep(want, recorded.get(id), before);
            final int resurfaces = EffectPlan.resurfacesIn(want, recorded.get(id), before);
            if (resurfaces >= 0) lookAgain(le, resurfaces);
            if (step.removeTop()) le.removeEffect(holder.get());
            Integer keep = step.record();
            if (step.apply()) {
                final EffectFile.EffectEntry entry = wants.entry(id);
                final MobEffectInstance inst = new MobEffectInstance(holder.get(), MobEffectInstance.INFINITE_DURATION, want, false, entry.particles(), entry.icon());
                inst.getCures().clear();
                for (final String cure : entry.cures()) inst.getCures().add(EffectCure.get(cure));
                le.addEffect(inst);
                // A weaker or equal instance already there (a potion) is merged into by MobEffectInstance.update, which
                // changes amplifier, duration and flags but never the cures: the instance on top would keep the potion's
                // milk and totem cures. When the top is now Qualia's, its cures are set to the entry's.
                final MobEffectInstance top = le.getEffect(holder.get());
                if (top != null && top.isInfiniteDuration() && top.getAmplifier() == want) {
                    top.getCures().clear();
                    for (final String cure : entry.cures()) top.getCures().add(EffectCure.get(cure));
                }
                // kept only if it took (an entity may not be affected): Qualia's instance is somewhere in the chain
                keep = null;
                for (final EffectPlan.Present p : chain(le, holder.get())) if (p.isQualias(want)) keep = want;
            }
            if (step.changes()) changed++;
            if (keep != null) after.put(id, keep);
        }
        if (after.isEmpty()) {
            if (rec != null) le.removeData(recordType.get());
        } else if (!after.equals(recorded)) {
            le.setData(recordType.get(), new AppliedEffects(after));
        }
        return changed;
    }

    private static List<EffectPlan.Present> chain(final LivingEntity le, final Holder<MobEffect> effect) {
        final MobEffectInstance inst = le.getEffect(effect);
        return inst == null ? List.of() : EffectPlan.chain(inst.save());
    }

    private void particles(final LivingEntity le, final List<EffectFile.ParticleEntry> live, final Reason why, final Level level) {
        if (!(level instanceof ServerLevel sl)) return;
        final Map<LivingEntity, List<EffectFile.ParticleEntry>> m = particles.computeIfAbsent(sl.dimension(), k -> new IdentityHashMap<>());
        final List<EffectFile.ParticleEntry> before = live.isEmpty() ? m.remove(le) : m.put(le, List.copyOf(live));
        if (why != Reason.WRITE) return;
        for (final EffectFile.ParticleEntry p : live) {
            if (p.onGain() && (before == null || !before.contains(p))) burst(sl, le, p);
        }
    }

    /** Sends each live entry's burst on its tick, spread over ticks by the entity's id. */
    public void onTick(final LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel sl)) return;
        lookAgainDue(sl);
        final Map<LivingEntity, List<EffectFile.ParticleEntry>> m = particles.get(sl.dimension());
        if (m == null || m.isEmpty()) return;
        final long time = sl.getGameTime();
        final Iterator<Map.Entry<LivingEntity, List<EffectFile.ParticleEntry>>> it = m.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<LivingEntity, List<EffectFile.ParticleEntry>> en = it.next();
            final LivingEntity le = en.getKey();
            // Not added by the end of a tick: its join was cancelled (ServerLevel.addEntity returns false and discards
            // nothing), so it never joins or leaves. A spawn that succeeds is added within the same call; a later join
            // reconciles it back in.
            if (le.isRemoved() || le.level() != sl || !le.isAddedToLevel()) {
                it.remove();
                continue;
            }
            for (final EffectFile.ParticleEntry p : en.getValue()) {
                if (Math.floorMod(time + le.getId(), (long) p.every()) == 0) burst(sl, le, p);
            }
        }
    }

    /** Reconciles each entity whose time to look again has come (one map lookup when none waits). */
    private void lookAgainDue(final ServerLevel sl) {
        final Map<LivingEntity, Long> d = due.get(sl.dimension());
        if (d == null || d.isEmpty()) return;
        final long time = sl.getGameTime();
        final List<LivingEntity> now = new ArrayList<>();
        final Iterator<Map.Entry<LivingEntity, Long>> it = d.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<LivingEntity, Long> en = it.next();
            final LivingEntity le = en.getKey();
            if (le.isRemoved() || le.level() != sl || !le.isAddedToLevel()) {
                it.remove();
            } else if (en.getValue() <= time) {
                it.remove();
                now.add(le);
            }
        }
        // after the walk: a reconcile may ask to look again, which writes into this map
        for (final LivingEntity le : now) reconcile(le, Reason.HAND, sl);
    }

    private static void burst(final ServerLevel sl, final LivingEntity le, final EffectFile.ParticleEntry p) {
        sl.sendParticles(p.particle(), le.getX(), le.getY() + le.getBbHeight() / 2.0, le.getZ(), p.count(),
                p.spreadX() * le.getBbWidth(), p.spreadY() * le.getBbHeight(), p.spreadZ() * le.getBbWidth(), p.speed());
    }

    // ---- items

    /**
     * Evaluates one item attribute entry for {@link #onItemModifiers}, logging once per file on a client when its
     * formula names a server-only type (B-114, H8). Package-private so plain tests can exercise the real logged set.
     */
    EffectPlan.ItemModifier itemModifier(final ResourceLocation file, final EffectFile.AttributeEntry entry, final int stored, final double reading,
            final boolean clientSide, final Function<Quantity, OptionalDouble> evaluate) {
        final EffectPlan.ItemModifier m = EffectPlan.itemModifier(file, entry, stored, reading, clientSide, clientServerOnlyLogged, evaluate);
        if (m.logServerOnly()) {
            LOG.warn("Qualia: the formula of {} names a type that answers only on the server, so the tooltip shows no bonus for it", file);
        }
        return m;
    }

    /** The game asks a stack for its modifiers, on either side: each item file's entries that apply, one modifier per slot. */
    public void onItemModifiers(final ItemAttributeModifierEvent e) {
        final ItemStack stack = e.getItemStack();
        if (stack.isEmpty()) return;
        final boolean clientSide = core.threadIsClient();
        final List<EffectFile> files = (clientSide ? clientFiles() : server).forItem(stack.getItem());
        if (files.isEmpty()) return;
        final QualeSet set = core.definitions().side(clientSide);
        final Equipable equipable = Equipable.get(stack);
        final EquipmentSlot worn = equipable == null ? null : equipable.getEquipmentSlot();
        for (final EffectFile f : files) {
            final Optional<Quale> q = set.get(f.quale());
            if (q.isEmpty() || f.slots().isEmpty()) continue;
            final int stored = core.read(stack, q.get());
            final double reading = q.get().shape().read(stored);
            final List<EquipmentSlot> slots = EffectPlan.slots(f.slots().get(), worn);
            for (final EffectFile.AttributeEntry a : f.attributes()) {
                final EffectPlan.ItemModifier mod = itemModifier(f.id(), a, stored, reading, clientSide, formula -> {
                    // The server asks with its overworld; a client (0.6.0) with the level its player stands in, for the tooltip only.
                    final Level at;
                    if (clientSide) {
                        at = clientLevel.get().orElse(null);
                    } else {
                        final MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
                        at = s == null ? null : s.overworld();
                    }
                    if (at == null) return OptionalDouble.empty();
                    return OptionalDouble.of(formula.value(RuleContext.of(at).item(stack).build()));
                });
                if (!mod.add()) continue;
                final Optional<Holder.Reference<Attribute>> holder = BuiltInRegistries.ATTRIBUTE.getHolder(a.attribute());
                if (holder.isEmpty()) continue;
                for (final EquipmentSlot slot : slots) {
                    e.addModifier(holder.get(), new AttributeModifier(EffectPlan.modifierId(f.id(), a.index(), slot.getName()), mod.amount(), a.operation()),
                            EquipmentSlotGroup.bySlot(slot));
                }
            }
        }
    }

    /** After a reload, worn and held stacks are the same, so the game would keep their old modifiers: put on what the current files give. */
    private void reapplyItems(final LivingEntity le) {
        for (final ResourceLocation rl : attributesSeen) {
            final AttributeInstance inst = instance(le, rl);
            if (inst == null) continue;
            for (final AttributeModifier m : inst.getModifiers()) if (EffectPlan.isOurs(m.id()) && !EffectPlan.isEntityModifier(m.id())) inst.removeModifier(m.id());
        }
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            final ItemStack stack = le.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            stack.forEachModifier(slot, (attribute, modifier) -> {
                if (!EffectPlan.isOurs(modifier.id())) return;
                final AttributeInstance inst = le.getAttribute(attribute);
                if (inst != null) inst.addOrUpdateTransientModifier(modifier);
            });
        }
    }

    private static AttributeInstance instance(final LivingEntity le, final ResourceLocation attribute) {
        final Optional<Holder.Reference<Attribute>> holder = BuiltInRegistries.ATTRIBUTE.getHolder(attribute);
        return holder.isEmpty() ? null : le.getAttribute(holder.get());
    }
}
