package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.way.Share;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Gives a creature whose type has a tree its {@link Life}, and takes it away again: as it joins and leaves a level, as it
 * dies, and as the files are loaded anew. The life is ticked by a goal of the creature's own that takes no flag, so that
 * nothing stops it. Another, first in rank and never interrupted, holds every flag, so none of the creature's other goals runs
 * beside it, but while a state says `own_goals`.
 */
public final class Minds {
    private static final Logger LOG = LogUtils.getLogger();

    /** Looks for a way in one tick, by all creatures together: past that the next waits a tick. A placeholder. */
    static final int WAYS = 5;

    private final Supplier<AttachmentType<Kept>> kept;
    final Share ways = new Share(WAYS);
    final Finder finder = new Finder();
    public final Trees trees = new Trees(this::loaded);
    final Packs packs;
    /** Types already told of: thinking with the game's Brain, or with goals nothing holds still. */
    private final Set<EntityType<?>> told = new HashSet<>();
    private boolean again;
    /** Those that got a mind since the last tick. */
    private final List<Mob> arrived = new ArrayList<>();

    final Supplier<AttachmentType<Look>> looks;
    /** For those who look on. */
    public final Shows shows = new Shows(this);
    /** For those who turn numbers. */
    public final Tuner tuner = new Tuner(this);
    /** What guardians keep players from. */
    public final Lock lock = new Lock(this);

    public Minds(final Supplier<AttachmentType<Kept>> kept, final Supplier<AttachmentType<Look>> looks) {
        this.kept = kept;
        this.looks = looks;
        packs = new Packs(ways, trees, kept);
    }

    public void register(final IEventBus bus) {
        bus.addListener(AddReloadListenerEvent.class, e -> {
            trees.registries = e.getServerResources().getRegistryLookup();
            e.addListener(trees);
        });
        // who was called in does not come back with its land: whoever called it may call again. Nor does a guardian: its record puts it back
        bus.addListener(EventPriority.HIGHEST, false, EntityJoinLevelEvent.class, e -> {
            if (!(e.getEntity() instanceof Mob mob) || !(e.getLevel() instanceof ServerLevel level)) return;
            final Kept k = mob.hasData(kept) ? mob.getData(kept) : null;
            final boolean called = e.loadedFromDisk() && k != null && k.summoner != null && !Summons.owned(mob);
            if (!called && !lock.keeper.copy(level, mob, k)) return;
            e.getEntity().discard(); // out of its seat too: what it rode counts it as a rider already
            e.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, e -> {
            if (!(e.getEntity() instanceof Mob mob) || e.getLevel().isClientSide()) return;
            final Kept k = mob.hasData(kept) ? mob.getData(kept) : null;
            if (k != null && k.life == null) k.carried = !e.loadedFromDisk() && k.mind != null;
            join(mob);
        });
        bus.addListener(EntityLeaveLevelEvent.class, e -> {
            if (e.getEntity() instanceof Mob mob && !e.getLevel().isClientSide()) leave(mob);
        });
        bus.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, e -> {
            final Life life = of(e.getEntity());
            if (life == null) return;
            life.end("it died"); // its turn ends with its tasks, and then it is gone from its group
            packs.gone(life, true);
        });
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            final Life life = of(e.getEntity());
            if (life != null && e.getNewDamage() > 0) {
                life.hurt();
                if (e.getSource().getEntity() != null && e.getSource().getEntity() == life.grip.who()) life.grip.dealt(e.getNewDamage());
            }
        });
        bus.addListener(LivingIncomingDamageEvent.class, e -> {
            final Life life = of(e.getEntity());
            if (life != null && life.holds("untouchable") && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
            // its eyes stay where they are when its box is low: under a roof that its box fits, it is not walled in
            if (e.getSource().is(DamageTypes.IN_WALL) && (Look.low(e.getEntity(), looks) || holder(e.getEntity()) != null)) e.setCanceled(true);
        });
        bus.addListener(EntityTickEvent.Post.class, e -> {
            Look.lay(e.getEntity(), looks); // on both sides
            final Life life = e.getEntity().level().isClientSide() ? null : of(e.getEntity());
            if (life == null) return;
            life.moved();
            Summons.go(life, this);
        });
        bus.addListener(EntityMountEvent.class, Minds.this::onMount);
        // the game saves what a player rides with them, and takes it out of the world as they leave
        bus.addListener(EventPriority.HIGHEST, false, PlayerEvent.PlayerLoggedOutEvent.class, e -> free(e.getEntity()));
        bus.addListener(ServerStoppingEvent.class, e -> e.getServer().getPlayerList().getPlayers().forEach(this::free));
        bus.addListener(ServerTickEvent.Pre.class, e -> {
            ways.turn();
            if (again) bind(e.getServer());
            if (!arrived.isEmpty()) {
                final List<Mob> now = List.copyOf(arrived);
                arrived.clear();
                now.forEach(this::settleIn);
            }
            packs.tick(e.getServer().getTickCount());
        });
        bus.addListener(ServerTickEvent.Post.class, e -> {
            Cost.ways(finder.tick(Crossings.left(e.getServer().getTickCount()))); // out of the one sum for all that look about
            Cost.turn();
        });
        bus.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) finder.gone(level);
        });
        bus.addListener(ServerAboutToStartEvent.class, e -> {
            Cost.reset();
            packs.files(trees.groups()); // the first files are read before there is a server to bind
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            again = false;
            arrived.clear();
            ways.clear();
            packs.clear();
            finder.clear();
            trees.clear();
        });
    }

    /** The life of a creature that has one, or null. */
    @Nullable
    public Life of(@Nullable final Entity e) {
        return e instanceof Mob mob && mob.hasData(kept.get()) ? mob.getData(kept.get()).life : null;
    }

    /** What is kept of a creature with a mind, for commands that tell it something; null for any other. */
    @Nullable
    Kept kept(final Entity e) {
        return of(e) == null ? null : e.getData(kept.get());
    }

    /** A guardian is put back into the world by its record, and nothing of what it was at comes with it. */
    void fresh(final Mob mob, final Vec3 home, final Vec3 stood) {
        final Kept k = mob.getData(kept.get());
        k.mind = null;
        k.home = home;
        k.stood = stood;
        k.rises = null;
        k.loaded = false;
    }

    /** It is a guardian no more, whether anybody sees it now or not. */
    void guardsNothing(final Mob mob) {
        if (of(mob) != null) of(mob).guards(null);
        else if (mob.hasData(kept.get())) mob.getData(kept.get()).guardian = null;
    }

    /** Someone calls it, or nobody any more. */
    public void call(final Entity e, @Nullable final LivingEntity who) {
        final Kept k = kept(e);
        if (k != null) k.caller = who == null ? null : who.getUUID();
    }

    public void tell(final Entity e, final String word, final boolean on) {
        final Kept k = kept(e);
        if (k != null && on) k.told.add(word);
        else if (k != null) k.told.remove(word);
    }

    /** What scripts and other mods ask and tell, by the api. */
    public InstinctApi.Hands hands() {
        return new InstinctApi.Hands() {
            @Override
            public String state(@Nullable final Entity e) {
                final Life life = of(e);
                return life == null ? null : life.mind.at() == null ? "" : life.mind.at();
            }

            @Override
            public void tell(final Entity e, final String word, final boolean on) {
                Minds.this.tell(e, word, on);
            }

            @Override
            public boolean told(final Entity e, final String word) {
                final Kept k = kept(e);
                return k != null && k.told.contains(word);
            }

            @Override
            public void call(final Entity e, @Nullable final LivingEntity who) {
                Minds.this.call(e, who);
            }

            @Override
            public String clip(final Entity e) {
                if (!e.hasData(looks)) return "";
                final Look l = e.getData(looks);
                return l.clip.isEmpty() ? "" : l.number + " " + l.began + " " + l.clip;
            }

            @Override
            public int glow(final Entity e) {
                return e.hasData(looks) ? e.getData(looks).glow : 0;
            }

            @Override
            public void crosses(final String type, @Nullable final InstinctApi.Look look, @Nullable final InstinctApi.Move move) {
                Crossings.set(type, look, move);
            }

            @Override
            public void keepsAway(@Nullable final InstinctApi.KeepsAway by) {
                Judging.keeps = by;
            }

            @Override
            public String leader(final Entity creature) {
                final Life life = of(creature);
                return life == null || life.member == null ? null : life.member.leader();
            }

            @Override
            public double crossing(final Entity e, final String way, final String number, final double otherwise) {
                final Life life = of(e);
                return life == null ? otherwise : life.grown.tree().body.moves.getOrDefault(way, Map.of()).getOrDefault(number, otherwise);
            }

            @Override
            public boolean boxed(final Entity e) {
                return e.hasData(looks) && e.getData(looks).high > 0;
            }
        };
    }

    /** The game takes MOVE and LOOK from every goal while a mob rides, and JUMP in a boat: the mind's goal would stop. */
    private void onMount(final EntityMountEvent e) {
        if (e.getLevel().isClientSide()) return;
        if (e.isDismounting()) return;
        if (of(e.getEntityBeingMounted()) != null && e.getEntityMounting() instanceof Mob) e.setCanceled(true);
        if (of(e.getEntityMounting()) != null && refuses(of(e.getEntityMounting()), e.getEntityBeingMounted())) e.setCanceled(true);
    }

    /** What a creature with a mind does not board: a boat, which stops its goals. One with an area boards nothing, for it could be taken out. */
    private static boolean refuses(final Life who, final Entity what) {
        return what instanceof Boat || who.grown.tree().area != null;
    }

    /** Who holds them in its hand, or null. */
    @Nullable
    private Life holder(final Entity e) {
        final Life by = e.isPassenger() ? of(e.getRootVehicle()) : null;
        return by != null && by.grip.who() == e ? by : null;
    }

    private void free(final Entity e) {
        final Life by = holder(e);
        if (by != null) by.grip.leaves();
    }

    // ---- joining and leaving ----

    private void join(final Mob mob) {
        final Trees.Grown grown = trees.of(mob.getType());
        if (grown != null && of(mob) == null) begin(mob, grown);
    }

    private void begin(final Mob mob, final Trees.Grown grown) {
        if (brained(mob) || mob instanceof EnderDragon) {
            if (told.add(mob.getType())) LOG.warn("Instinct: {} thinks with {}, which no tree can hold still: {} does not drive it", mob.getType(), mob instanceof EnderDragon ? "phases of its own" : "the game's Brain", grown.file());
            return;
        }
        release(mob); // one that left a level and joined again still has the goals of its last life
        final Kept k = mob.getData(kept.get());
        k.life = new Life(mob, k, grown, looks, ways, finder);
        arrived.add(mob);
        packs.add(k.life);
        first(mob.goalSelector, new Hush(k.life));
        mob.goalSelector.addGoal(Integer.MIN_VALUE, new MindGoal(k.life));
        first(mob.targetSelector, new Hush(k.life));
        final List<String> free = new ArrayList<>();
        for (final GoalSelector goals : List.of(mob.goalSelector, mob.targetSelector)) {
            for (final WrappedGoal g : goals.getAvailableGoals()) if (g.getFlags().isEmpty() && !(g.getGoal() instanceof MindGoal)) free.add(g.getGoal().getClass().getSimpleName());
        }
        if (!free.isEmpty() && told.add(mob.getType())) LOG.info("Instinct: {} has goals that take no flag and run beside its mind: {}", mob.getType(), free);
    }

    /**
     * What waits until it is wholly there: who mounted before it had a mind is set down, and one that comes back fresh is
     * healed and put where it can stand well, once the land about it can be looked at.
     */
    private void settleIn(final Mob mob) {
        final Life life = of(mob);
        if (life == null || mob.isRemoved()) return;
        life.kept.up(mob);
        for (final Entity rider : List.copyOf(mob.getPassengers())) {
            if (Grip.seat(rider)) rider.discard(); // whoever sat there was in its hand as the world was last saved
            else if (rider instanceof Mob) rider.stopRiding();
        }
        if (mob.getVehicle() != null && refuses(life, mob.getVehicle())) mob.stopRiding();
        final Kept k = life.kept;
        if (k.loaded && life.grown.tree().fresh) {
            if (!((ServerLevel) mob.level()).isPositionEntityTicking(mob.blockPosition())) {
                arrived.add(mob); // nor does it do anything until then
                return;
            }
            if (!k.waits) mob.setHealth(mob.getMaxHealth());
            final Stands stands = new Stands(life);
            final Vec3 back = stands.back();
            k.waits = back == null && stands.waits();
            if (k.waits) {
                arrived.add(mob);
                return;
            }
            if (back == null && stands.homeKnown()) LOG.warn("Instinct: {} ({}) can stand neither where it last stood nor near its home at {}: it stays where it is", mob.getType(), mob.getStringUUID(), k.home);
            else if (back != null && back.distanceTo(mob.position()) > 0.5) mob.teleportTo(back.x, back.y, back.z);
        }
        k.loaded = false;
    }

    /** Takes the mind's goals out, each stopped first: the game's removeAllGoals leaves their flags locked by a goal that is gone. */
    private static void release(final Mob mob) {
        for (final GoalSelector goals : List.of(mob.goalSelector, mob.targetSelector)) {
            for (final WrappedGoal g : List.copyOf(goals.getAvailableGoals())) if (g.getGoal() instanceof Hush || g.getGoal() instanceof MindGoal) goals.removeGoal(g.getGoal());
        }
    }

    void leave(final Mob mob) {
        final Life life = of(mob);
        if (life == null) return;
        life.leave();
        packs.gone(life, false);
    }

    /** Its own goals have run and shall no more: each is stopped, and the mind's take their flags at the next look. */
    static void still(final Mob mob) {
        for (final GoalSelector goals : List.of(mob.goalSelector, mob.targetSelector)) {
            for (final WrappedGoal g : goals.getAvailableGoals()) if (g.isRunning() && !g.getFlags().isEmpty()) g.stop();
        }
        mob.getNavigation().stop();
        mob.setTarget(null);
    }

    /** The game's Brain has memories only in creatures that think with it. */
    @SuppressWarnings("deprecation")
    static boolean brained(final Mob mob) {
        return !mob.getBrain().getMemories().isEmpty();
    }

    /**
     * Puts a goal before all others of a creature and stops those that run. The game begins goals in the order they were
     * added, and one that runs and may not be interrupted keeps its flags from any other, whatever its rank.
     */
    private static void first(final GoalSelector goals, final Goal goal) {
        final List<WrappedGoal> others = new ArrayList<>(goals.getAvailableGoals());
        for (final WrappedGoal g : others) g.stop();
        goals.getAvailableGoals().clear();
        goals.addGoal(Integer.MIN_VALUE, goal);
        goals.getAvailableGoals().addAll(others);
    }

    // ---- files loaded anew ----

    /** Whether creatures hunt together; without it each hunts as one that has no group. */
    void groups(final boolean on) {
        packs.let(on);
        again |= on;
    }

    /** Whether files were loaded that no creature goes by yet: each does from the next tick on. */
    boolean loading() {
        return again;
    }

    private void loaded() {
        again = ServerLifecycleHooks.getCurrentServer() != null;
        tuner.loaded();
        told.clear();
    }

    private void bind(final MinecraftServer server) {
        again = false;
        packs.files(trees.groups());
        for (final ServerLevel level : server.getAllLevels()) {
            final List<Mob> mobs = new ArrayList<>();
            for (final Entity e : level.getAllEntities()) if (e instanceof Mob mob && mob.isAlive()) mobs.add(mob);
            for (final Mob mob : mobs) bind(mob);
        }
    }

    private void bind(final Mob mob) {
        final Trees.Grown next = trees.of(mob.getType());
        final Life life = of(mob);
        if (life == null) {
            if (next != null) begin(mob, next);
        } else if (next == null) {
            life.leave(); // what lasts is kept: the files may come back
            life.kept.up(mob);
            packs.gone(life, false);
            life.show();
            release(mob);
        } else {
            if (!next.same(life.grown)) life.reload(next);
            packs.add(life);
        }
    }

    // ---- the goals ----

    /** Holds every flag of a selector and does nothing: for whom it goes is the mind's to say. */
    private static final class Hush extends Goal {
        private final Life life;

        Hush(final Life life) {
            this.life = life;
            setFlags(EnumSet.allOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return !life.holds("own_goals");
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }
    }

    private final class MindGoal extends Goal {
        private final Life life;

        MindGoal(final Life life) {
            this.life = life;
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (life.kept.life == null) {
                life.back();
                packs.add(life);
                again = true; // its files may have changed meanwhile
            }
            life.tick();
        }
    }
}
