package dev.acemagex.cantrip.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Kept;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/** Every level's {@link World}, made when first asked for and kept until the server has stopped: a level is saved once more
 *  after it has closed. Server thread only. */
public final class Worlds {

    /** How {@link Keeping} is saved: asked of the level its creature is in, which is never made for the asking. */
    public static final IAttachmentSerializer<Tag, Keeping> KEEPING = new IAttachmentSerializer<>() {
        @Override
        public Keeping read(final IAttachmentHolder holder, final Tag tag, final HolderLookup.Provider registries) {
            return Keeping.read(holder(holder), tag);
        }

        @Override
        public @Nullable Tag write(final Keeping k, final HolderLookup.Provider registries) {
            return k.write();
        }
    };

    /** The battle a creature is in, for what it keeps. A creature that is not the one its level finds under its ID (one being
     *  copied, one already replaced) has nothing there. */
    static Keeping.Holder holder(final IAttachmentHolder creature) {
        return new Keeping.Holder() {
            @Override
            public Optional<Kept> keep() {
                return in().flatMap(w -> w.battle.keep(((LivingEntity) creature).getUUID()));
            }

            @Override
            public void gone() {
                in().ifPresent(w -> w.battle.gone(((LivingEntity) creature).getUUID()));
            }

            private Optional<World> in() {
                return creature instanceof LivingEntity e && e.level() instanceof ServerLevel l ? Cantrip.worlds().existing(l).filter(w -> w.holds(e)) : Optional.empty();
            }
        };
    }

    private final Staves staves;
    private final Map<ResourceKey<Level>, World> worlds = new HashMap<>();
    /** Who has come into a level, or holds a state no battle has: taken up once they can be found there, which is after the
     *  event of their joining, and without any event when a hidden chunk is shown again. Held weakly: one whose joining another mod refuses, or whose ID is taken, is never
     *  found and never said to be removed, and only this would keep it. */
    private final Map<ResourceKey<Level>, Set<LivingEntity>> arrived = new HashMap<>();

    private Driver driver = Driver.NONE;

    public Worlds(final Staves staves) {
        this.staves = staves;
    }

    /** What drives creatures in place of their goals; {@link Driver#NONE} until another mod's is set. */
    public Driver driver() {
        return driver;
    }

    public void driver(final Driver driver) {
        this.driver = driver;
    }

    public void register(final IEventBus bus) {
        bus.addListener(LevelTickEvent.Post.class, e -> { if (e.getLevel() instanceof ServerLevel l) tick(l); });
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (e.getLevel() instanceof ServerLevel l && e.getEntity() instanceof LivingEntity x) waits(l, x);
        });
        bus.addListener(EntityLeaveLevelEvent.class, e -> {
            if (e.getLevel() instanceof ServerLevel l && e.getEntity() instanceof LivingEntity x) leaves(l, x);
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            worlds.clear();
            arrived.clear();
        });
        new GameHits(this).register(bus);
    }

    /** {@code cantrip:restore_charges}, {@code cantrip:give_status}, {@code cantrip:broken}, {@code cantrip:break_step} and
     *  {@code cantrip:resistance}, for a pack's files [contract 2.7, 2.11, 2.13]. */
    public void registerHeddle(final RegisterHeddleEvent e) {
        e.outcome(Cantrip.id("restore_charges"), (settings, reader) -> restore(settings));
        e.outcome(Cantrip.id("give_status"), (settings, reader) -> give(settings));
        e.condition(Cantrip.id("broken"), (settings, reader) -> broken(settings));
        e.quantity(Cantrip.id("resistance"), (settings, reader) -> resistance(settings));
        e.quantity(Cantrip.id("break_step"), (settings, reader) -> DataResult.success(new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return ctx.entity().filter(x -> x.level() instanceof ServerLevel).map(x -> (double) at((ServerLevel) x.level()).battle.breakStep(x.getUUID())).orElse(0.0);
            }

            @Override
            public JsonObject source() {
                return settings;
            }
        }));
    }

    /** The resistance being shown of the context's creature, inside a resistance display; 0 anywhere else, where no element is
     *  meant. No battle is made to ask it. */
    private DataResult<Quantity> resistance(final JsonObject s) {
        for (final String key : s.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "cantrip:resistance reads no settings, not \"" + key + "\"");
        }
        return DataResult.success(new Quantity() {
            @Override
            public double value(final RuleContext ctx) {
                return ctx.entity().filter(x -> x.level() instanceof ServerLevel)
                        .flatMap(x -> existing((ServerLevel) x.level()).flatMap(w -> w.showing(x.getUUID()))).orElse(0);
            }

            @Override
            public JsonObject source() {
                return s;
            }
        });
    }

    /** Whether the context's creature is broken now. No battle is made to ask it. */
    private DataResult<Condition> broken(final JsonObject s) {
        for (final String key : s.keySet()) {
            if (!key.equals("type")) return DataResult.error(() -> "cantrip:broken reads no settings, not \"" + key + "\"");
        }
        return DataResult.success(new Condition() {
            @Override
            public Verdict test(final RuleContext ctx) {
                final boolean yes = ctx.entity().filter(x -> x.level() instanceof ServerLevel)
                        .flatMap(x -> existing((ServerLevel) x.level()).map(w -> w.battle.broken(x.getUUID()))).orElse(false);
                return Verdict.of(yes, Component.translatable("cantrip.rule.not_broken"));
            }

            @Override
            public JsonElement source() {
                return s;
            }
        });
    }

    private DataResult<Outcome> give(final JsonObject s) {
        for (final String key : s.keySet()) {
            if (!key.equals("type") && !key.equals("status")) return DataResult.error(() -> "cantrip:give_status reads status, not \"" + key + "\"");
        }
        final ResourceLocation status = s.has("status") && s.get("status").isJsonPrimitive() ? ResourceLocation.tryParse(s.get("status").getAsString()) : null;
        if (status == null) return DataResult.error(() -> "cantrip:give_status: \"status\" is a status's ID");
        return DataResult.success(new Outcome() {
            private boolean told;

            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                // statuses are read after rules may be, so a name that is none is told where it is used
                if (!Cantrip.definitions().statuses().containsKey(status)) {
                    if (!told) LogUtils.getLogger().warn("Cantrip: cantrip:give_status names {}, which is no status: nothing is given", status);
                    told = true;
                    return;
                }
                if (ctx.entity().orElse(null) instanceof LivingEntity x && x.level() instanceof ServerLevel l) {
                    final World w = at(l);
                    if (!w.found(x)) return; // still joining, or in no level: what mirrors a status could not find them
                    w.battle.give(w.combatant(x), status, ctx.actor().filter(p -> p != x).map(p -> p.getUUID()));
                }
            }

            @Override
            public JsonObject source() {
                return s;
            }
        });
    }

    private DataResult<Outcome> restore(final JsonObject s) {
        ChargeSelector which = ChargeSelector.ALL;
        OptionalInt amount = OptionalInt.of(1);
        try {
            for (final String key : s.keySet()) {
                if (!key.equals("type") && !key.equals("spells") && !key.equals("amount")) return DataResult.error(() -> "cantrip:restore_charges reads spells and amount, not \"" + key + "\"");
            }
            if (s.has("spells")) {
                if (s.get("spells").isJsonObject()) which = new ChargeSelector(Optional.empty(), Optional.of(ResourceLocation.parse(s.getAsJsonObject("spells").get("tag").getAsString())));
                else if (!s.get("spells").getAsString().equals("all")) which = new ChargeSelector(Optional.of(ResourceLocation.parse(s.get("spells").getAsString())), Optional.empty());
            }
            if (s.has("amount")) {
                amount = s.get("amount").getAsString().equals("all") ? OptionalInt.empty() : OptionalInt.of(s.get("amount").getAsInt());
                if (amount.isPresent() && amount.getAsInt() < 1) return DataResult.error(() -> "\"amount\" is \"all\" or a whole number from 1");
            }
        } catch (final RuntimeException e) {
            return DataResult.error(() -> "cantrip:restore_charges: \"spells\" is \"all\", a spell or {\"tag\": a tag}, \"amount\" \"all\" or a whole number: " + e.getMessage());
        }
        final ChargeSelector spells = which;
        final OptionalInt n = amount;
        return DataResult.success(new Outcome() {
            @Override
            public void apply(final RuleContext ctx, final Outputs outputs) {
                ctx.actor().filter(p -> p instanceof ServerPlayer).map(p -> (ServerPlayer) p).ifPresent(p -> {
                    staves.look(p);
                    at(p.serverLevel()).battle.restore(p.getUUID(), Battle.Avenue.ITEMS, spells, n);
                    staves.write(p);
                });
            }

            @Override
            public JsonObject source() {
                return s;
            }
        });
    }

    private final List<Consumer<World>> made = new ArrayList<>();

    /** Told of each level's as it is made, before anything happens in it. */
    public void onMade(final Consumer<World> l) {
        made.add(l);
    }

    public World at(final ServerLevel level) {
        World w = worlds.get(level.dimension());
        if (w == null) {
            w = new World(level, staves);
            worlds.put(level.dimension(), w);
            for (final Consumer<World> m : made) m.accept(w);
        }
        w.refresh();
        return w;
    }

    private void tick(final ServerLevel level) {
        if (!level.tickRateManager().runsNormally()) return;
        final World w = at(level);
        w.arena.newTick();
        final Set<LivingEntity> come = arrived.remove(level.dimension());
        if (come != null) for (final LivingEntity e : come) {
            if (w.found(e)) arrive(w, e);
            else if (!e.isRemoved()) waits(level, e);
        }
        w.dismissOwnerless();
        for (final ServerPlayer p : level.players()) staves.look(p);
        w.showChanged();
        if (level.getGameTime() % 20 == 0) hunted(w);
        w.battle.tick();
        w.behaves.tick();
        for (final ServerPlayer p : level.players()) staves.write(p);
    }

    /** Every level's that has been asked for; none is made. */
    Optional<World> existing(final ServerLevel level) {
        return Optional.ofNullable(worlds.get(level.dimension()));
    }

    private void waits(final ServerLevel level, final LivingEntity e) {
        arrived.computeIfAbsent(level.dimension(), k -> Collections.newSetFromMap(new WeakHashMap<>())).add(e);
    }

    private void leaves(final ServerLevel level, final LivingEntity e) {
        final World w = at(level);
        if (!e.isDeadOrDying() && w.battle.summoned(e.getUUID()).isPresent()) w.battle.summonLost(e.getUUID(), Battle.SummonLoss.DISMISSED, Optional.empty());
        if (e instanceof ServerPlayer) w.ownersGone.add(e.getUUID());
        w.leaving(e);
        if (!e.isRemoved()) waits(level, e);
    }

    private static void arrive(final World w, final LivingEntity e) {
        if (e.hasData(CantripEntities.SUMMON.get()) && w.battle.summoned(e.getUUID()).isEmpty()) {
            e.discard();                                                                  // from a save, or shown again: no battle has it
            return;
        }
        w.takeUp(e);
        w.behaves.arrived(e);
        final Keeping k = e.getData(CantripItems.KEEPING.get());
        if (!k.joined() && w.battle.joined(w.of(e))) k.markJoined();
        if (e instanceof ServerPlayer p) w.battle.present(p.getUUID());
        w.show(e, true);
    }

    /** A player any mob close by is after is in combat [contract 2.7]. */
    private void hunted(final World w) {
        for (final ServerPlayer p : w.level.players()) {
            if (w.level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), m -> m.getTarget() == p).isEmpty()) continue;
            combat(p);
        }
    }

    void combat(final ServerPlayer p) {
        staves.tempo(p.getUUID()).pushCombat(dev.acemagex.heddle.api.HeddleApi.activities().clock(p), CantripConfig.current().combatLinger());
    }

    Staves staves() {
        return staves;
    }
}
