package dev.acemagex.stint.run;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.Harvest;
import dev.acemagex.heddle.api.HarvestContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.TargetView;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.DrawResult;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.Moment;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.StintBegunEvent;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.api.StintRecords;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.Stints;
import dev.acemagex.stint.api.Workpieces;
import dev.acemagex.stint.data.Defs.InputDef;
import dev.acemagex.stint.data.Defs.ResultDef;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.data.Defs.TargetFile;
import dev.acemagex.stint.data.Defs.YieldDef;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.record.RecordFile;
import dev.acemagex.stint.replay.ActForms;
import dev.acemagex.stint.seq.Progress;
import dev.acemagex.stint.table.TracingTableEntity;
import dev.acemagex.stint.table.TracingTables;
import dev.acemagex.stint.work.Placed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Stint's engine: begins stints, runs their steps, resolves, completes and fails them, and keeps deadlines on the world's
 * game time (docs/architecture.md). Server thread only. One per running server; made at server
 * start, dropped at its stop.
 */
public final class Engine implements Stints, StintRecords {

    static final Logger LOG = LogUtils.getLogger();
    /** The cause Stint's harvest asks Heddle with, so Stint's own guard lets it through. */
    public static final ResourceLocation HARVEST = ResourceLocation.fromNamespaceAndPath("stint", "harvest");

    /** What the engine reports changes to (the sending to watchers). */
    public interface Listener {
        void changed(Rec r);

        void ended(Rec r);

        void holders(Rec r);

        void choreography(Rec r, Rec.Playing playing);

        /** 0.9.0: a live session's view, for everyone watching. */
        void live(Rec r, dev.acemagex.stint.net.Payloads.Live view);
    }

    private final MinecraftServer server;
    private final Supplier<StintData> data;
    private final Registry registry;
    private final Consumer<net.neoforged.bus.api.Event> post;
    private final Sessions sessions;
    private final Zones zones;
    /** 0.3.1 (B-168): the input claims of the target files' kinds and of each record in play (in the file, not released). */
    private final Places places;
    /** 0.9.0: the live sessions in memory. */
    private final Lives lives;
    /** 0.11.0: the finishes under way or waiting. */
    private final Finishes finishes;
    /** 0.24.0: what each player at work held a moment ago. */
    private final Hands<ItemStack> hands = new Hands<>(ItemStack::isSameItemSameComponents, ItemStack::copy);
    private Listener listener = new Listener() {
        @Override public void changed(final Rec r) { }
        @Override public void ended(final Rec r) { }
        @Override public void holders(final Rec r) { }
        @Override public void choreography(final Rec r, final Rec.Playing p) { }
        @Override public void live(final Rec r, final dev.acemagex.stint.net.Payloads.Live v) { }
    };
    /** Deadlines not yet resolved: (game time, identity key, step ID). */
    private final PriorityQueue<Due> deadlines = new PriorityQueue<>();
    /** Deadlines passed whose target was not loaded: tried again each second. */
    private final List<Due> waiting = new ArrayList<>();
    /** 0.21.0: the numbers of targets whose stint has not begun. */
    private final Drawn<TargetFile, Found> drawn = new Drawn<>();

    /** All that a target's numbers can hang on: put another log in the same place, and they are drawn anew. */
    private record Found(Target target, Optional<Placed.Like> from, Map<String, Double> live) { }

    /** Records whose target must be checked at the end of the tick (a member broken). */
    private final Map<String, TargetIdentity> recheck = new HashMap<>();

    record Due(long at, TargetIdentity id, String step) implements Comparable<Due> {
        String key() {
            return id.asKey();
        }

        @Override
        public int compareTo(final Due o) {
            return Long.compare(at, o.at);
        }
    }

    public Engine(final MinecraftServer server, final Supplier<StintData> data, final Registry registry, final Consumer<net.neoforged.bus.api.Event> post) {
        this.server = server;
        this.data = data;
        this.registry = registry;
        this.post = post;
        this.sessions = new Sessions(this);
        this.zones = new Zones(this);
        this.places = new Places(this);
        this.lives = new Lives(this);
        this.finishes = new Finishes(this);
        file().beforeSave(lives::flush);
        for (final Rec r : file().all()) {
            for (final Rec.Step s : r.steps) {
                if (s.state == StepState.PENDING && s.deadline.isPresent()) deadlines.add(new Due(s.deadline.getAsLong(), r.identity(), s.id));
            }
            r.clock.ifPresent(at -> deadlines.add(new Due(at, r.identity(), CLOCK)));
            if (!r.released && r.expected != null) zones.rewatchLater(r);
            if (!r.released && r.playing != null) playing.put(r.identity().asKey(), r.identity());
            finishes.read(r);
            places.sync(r);
        }
        places.claimKinds();
    }

    /** Records with a choreography not yet over (0.2.0): checked each tick, so its end reaches the record's open steps, also after a restart. */
    private final Map<String, TargetIdentity> playing = new HashMap<>();

    /** Registry-aware NBT ops, for item stacks and prop lines in records. */
    public net.minecraft.resources.RegistryOps<net.minecraft.nbt.Tag> ops() {
        return net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, server.registryAccess());
    }

    /** 0.20.0: who hears of each act a step takes: nobody, outside the golem proofs' rows. */
    private ActNotice notice = ActNotice.NONE;

    public void notice(final ActNotice n) {
        this.notice = java.util.Objects.requireNonNull(n, "n");
    }

    public void listener(final Listener l) {
        this.listener = l;
    }

    public MinecraftServer server() {
        return server;
    }

    public Sessions sessions() {
        return sessions;
    }

    void listenerHolders(final Rec r) {
        listener.holders(r);
    }

    void listenerLive(final Rec r, final dev.acemagex.stint.net.Payloads.Live view) {
        listener.live(r, view);
    }

    /** A begun step's shown data for the summary ({@code StepType.shown}), left out past {@code Summary.MAX_SHOWN} (4 KiB) as NBT. */
    public Optional<CompoundTag> shown(final Rec r, final int i) {
        final SequenceFile seq = sequenceOf(r);
        if (seq == null || i >= seq.steps().size()) return Optional.empty();
        if (!begun(r.steps.get(i))) return waits(r, seq, i);
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return Optional.empty();
        final StepDef d = seq.steps().get(i);
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), Optional.empty());
        try {
            Optional<CompoundTag> t = shownRaw(d.type(), c);
            // 0.2.0: the props the step owns travel inside its shown data, under the key Stint reserves
            final Optional<net.minecraft.nbt.ListTag> props = dev.acemagex.stint.record.PropStore.shown(r, d.id(), ops());
            if (props.isPresent()) {
                final CompoundTag withProps = t.map(CompoundTag::copy).orElseGet(CompoundTag::new);
                if (withProps.contains(dev.acemagex.stint.api.StintProp.SHOWN_KEY)) {
                    // the type's own data wins: its props are not sent (logged once per type)
                    if (shownKeyLogged.add(d.typeId().toString())) LOG.warn("Stint: step type {} wrote the key {} Stint reserves in its shown data: its props are not sent", d.typeId(), dev.acemagex.stint.api.StintProp.SHOWN_KEY);
                } else {
                    withProps.put(dev.acemagex.stint.api.StintProp.SHOWN_KEY, props.get());
                    t = Optional.of(withProps);
                }
            }
            // 0.8.0: the later step whose act ends this one, for that step's client half
            if (d.endedBy().isPresent() && r.steps.get(i).state == StepState.PENDING) {
                final CompoundTag with = t.map(CompoundTag::copy).orElseGet(CompoundTag::new);
                with.putString(ENDED_BY, d.endedBy().get());
                t = Optional.of(with);
            }
            // 0.11.0: the line a finish's light runs along: since when, for how long and in what colour
            if (r.finish != null && r.finish.begun && seq.finish().filter(f -> f.along().equals(d.id())).isPresent()) {
                final CompoundTag with = t.map(CompoundTag::copy).orElseGet(CompoundTag::new);
                with.put(FINISH, finishes.light(r, seq));
                t = Optional.of(with);
            }
            // 0.24.0: what each act on it asks of the hand; left out where there is no room for it, since the server asks all the same
            if (r.steps.get(i).state == StepState.PENDING && d.type().handAtEveryAct() && !d.hand().parts().isEmpty()) {
                final CompoundTag with = t.map(CompoundTag::copy).orElseGet(CompoundTag::new);
                HandRule.put(with, d.hand().sent());
                if (nbtBytes(with) <= dev.acemagex.stint.net.Summary.MAX_SHOWN) t = Optional.of(with);
                else if (shownKeyLogged.add(HandRule.KEY + " " + r.sequence + " " + d.id())) LOG.warn("Stint: step {} of {}: its needs do not fit beside what it shows, so the player is not told of the tool", d.id(), r.identity().asKey());
            }
            if (t.isEmpty()) return t;
            final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.write(t.get(), new java.io.DataOutputStream(out));
            if (out.size() > dev.acemagex.stint.net.Summary.MAX_SHOWN) {
                LOG.warn("Stint: step {} of {} showed {} bytes, past {}: left out", d.id(), r.identity().asKey(), out.size(), dev.acemagex.stint.net.Summary.MAX_SHOWN);
                return Optional.empty();
            }
            return t;
        } catch (final RuntimeException | java.io.IOException ex) {
            LOG.error("Stint: step {} of {} threw showing itself: {}", d.id(), r.identity().asKey(), ex.toString());
            return Optional.empty();
        } finally {
            c.close();
        }
    }

    /** 0.24.0: of an open step that has not begun, for want of its tool, say: what each act on it asks of the hand. */
    private Optional<CompoundTag> waits(final Rec r, final SequenceFile seq, final int i) {
        final StepDef d = seq.steps().get(i);
        if (!d.type().handAtEveryAct() || d.hand().parts().isEmpty() || !Progress.open(seq.optionals(), states(r)).contains(i)) return Optional.empty();
        final CompoundTag t = new CompoundTag();
        t.putBoolean(HandRule.WAITS, true);
        HandRule.put(t, d.hand().sent());
        return nbtBytes(t) <= dev.acemagex.stint.net.Summary.MAX_SHOWN ? Optional.of(t) : Optional.empty();
    }

    private final Set<String> shownKeyLogged = new java.util.HashSet<>();

    /** 0.8.0: the key Stint writes into an open step's shown data: the later step whose act ends it. */
    public static final String ENDED_BY = "stint_ended_by";
    /** 0.11.0: the key Stint writes into the shown data of the step a finish runs its light along: {@code { start, ticks, colour, off }}. */
    public static final String FINISH = "stint_finish";

    /** A pending step's deadline as clients see it: its own, or the sequence's clock when that covers it and is sooner (0.8.0). */
    public OptionalLong deadline(final Rec r, final int i) {
        final Rec.Step s = r.steps.get(i);
        if (r.clock.isEmpty() || s.state != StepState.PENDING) return s.deadline;
        final SequenceFile seq = sequenceOf(r);
        if (seq == null || seq.clock().isEmpty()) return s.deadline;
        if (i < seq.index(seq.clock().get().from()) || i > seq.index(seq.clock().get().through())) return s.deadline;
        return s.deadline.isPresent() && s.deadline.getAsLong() < r.clock.getAsLong() ? s.deadline : r.clock;
    }

    /** A tag's size as written (NBT), Integer.MAX_VALUE when it cannot be written. */
    static int nbtBytes(final CompoundTag t) {
        try {
            final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.write(t, new java.io.DataOutputStream(out));
            return out.size();
        } catch (final java.io.IOException ex) {
            return Integer.MAX_VALUE;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Optional<CompoundTag> shownRaw(final StepType type, final Ctx c) {
        return type.shown(c);
    }

    public Zones zones() {
        return zones;
    }

    public Places places() {
        return places;
    }

    public Lives lives() {
        return lives;
    }

    public RecordFile file() {
        return server.overworld().getDataStorage().computeIfAbsent(RecordFile.factory(), RecordFile.NAME);
    }

    public StintData data() {
        return data.get();
    }

    public long now() {
        return server.overworld().getGameTime();
    }

    // ---- reading ---------------------------------------------------------------------------------------------------

    public RecordView view(final Rec r) {
        final SequenceFile seq = sequenceOf(r);
        return Views.of(r, seq, sessions.holders(r), dev.acemagex.stint.record.PropStore.all(r, ops()), i -> stroke(r, seq, i));
    }

    /** 0.16.0: the one stroke of a trace that has one. */
    private Optional<dev.acemagex.stint.api.StrokeView> stroke(final Rec r, final SequenceFile seq, final int i) {
        if (seq == null || r.released || i >= seq.steps().size()) return Optional.empty();
        final StepDef d = seq.steps().get(i);
        if (!(d.settings() instanceof dev.acemagex.stint.step.TraceStep.Settings t) || t.within().isEmpty()) return Optional.empty();
        // state() gives a step its first state, and one that has a state has begun: a view must not begin it
        if (!begun(r.steps.get(i))) return NOT_DRAWN;
        try {
            return Optional.of(((dev.acemagex.stint.step.TraceStep.State) state(r, i, d)).view());
        } catch (final RuntimeException ex) {
            // every path takes a view, a tick's deadlines and a reset among them: a state this version cannot read stops none
            if (strokeLogged.add(r.identity().asKey())) LOG.error("Stint: the stroke of step {} of {} cannot be read: {}", d.id(), r.identity().asKey(), ex.toString());
            return NOT_DRAWN;
        }
    }

    private static final Optional<dev.acemagex.stint.api.StrokeView> NOT_DRAWN = Optional.of(new dev.acemagex.stint.api.StrokeView(OptionalLong.empty(), Optional.empty()));
    private final Set<String> strokeLogged = new java.util.HashSet<>();

    /**
     * The sequence a record plays, or null when it no longer loads or has changed since the stint began (its steps' IDs
     * or types differ from the record's): such a record is kept and never played, on any path (a touch, a tick's
     * deadline, a chunk load, a leaving, an act, a command), until an operator resets or prunes it. Logged once.
     */
    SequenceFile sequenceOf(final Rec r) {
        if (r.sequence == null) return null;
        final SequenceFile seq = data().sequence(r.sequence).orElse(null);
        if (seq == null || matches(r, seq)) return seq;
        if (mismatchLogged.add(r.identity().asKey())) {
            LOG.error("Stint: the sequence {} of {} changed since the stint began (its steps' IDs or types differ): the record is kept and cannot be played; /stint reset or prune it",
                    seq.id(), r.identity().asKey());
        }
        return null;
    }

    /** True when the record's sequence loads but has changed since the stint began. */
    boolean sequenceChanged(final Rec r) {
        return r.sequence != null && data().sequence(r.sequence).map(s -> !matches(r, s)).orElse(false);
    }

    /**
     * 0.14.0: whether a record's target is a station: a block that is a target alone ({@code heddle:block}; since 0.23.0
     * also one another mod's kind finds, such as a tree by its foot), which its sequence leaves standing. Such a block is
     * somebody's table or anvil, not ore: a touch must not shut it for good.
     */
    boolean station(final Rec r) {
        return alone(r.identity(), r.target.members().size()) && data().target(r.file)
                .flatMap(tf -> data().sequence(r.sequence != null ? r.sequence : tf.sequence())).filter(s -> !s.harvest()).isPresent();
    }

    private static final ResourceLocation STATION = ResourceLocation.fromNamespaceAndPath("heddle", "block");

    static boolean alone(final TargetIdentity target, final int members) {
        return target.kind().equals(STATION) || !target.kind().getNamespace().equals(STATION.getNamespace()) && target.id() instanceof TargetId.AtBlock && members == 1;
    }

    Optional<TargetSpec> spec(final Rec r) {
        return data().target(r.file).map(TargetFile::spec);
    }

    public Optional<ServerLevel> level(final Rec r) {
        if (r.identity().id() instanceof TargetId.OfEntity e) {
            return HeddleApi.targets().entity(server, e.uuid()).map(x -> (ServerLevel) x.level());
        }
        return r.identity().dimension().map(server::getLevel);
    }

    /** Whether the target is loaded now: a block's or zone's first chunk, or the entity present. */
    boolean loaded(final Rec r) {
        // 0.9.0: a live session's zone counts as loaded only whole, and compared with its expected blocks since
        if (lives.live(r)) return zones.watched(r);
        if (r.identity().id() instanceof TargetId.OfEntity e) return HeddleApi.targets().entity(server, e.uuid()).isPresent();
        final Optional<ServerLevel> l = level(r);
        if (l.isEmpty()) return false;
        final BlockPos p = switch (r.identity().id()) {
            case TargetId.AtBlock b -> b.pos();
            case TargetId.Zone z -> z.corner();
            case TargetId.OfEntity e -> BlockPos.ZERO;
        };
        return l.get().getChunkSource().hasChunk(p.getX() >> 4, p.getZ() >> 4);
    }

    @Override
    public Optional<RecordView> get(final TargetIdentity identity) {
        return file().get(identity).map(this::view);
    }

    @Override
    public Optional<RecordView> at(final ResourceKey<Level> dimension, final BlockPos pos) {
        return file().at(dimension, pos).map(this::view);
    }

    @Override
    public Optional<RecordView> of(final Entity entity) {
        return file().of(entity.getUUID()).map(this::view);
    }

    @Override
    public List<RecordView> inChunk(final ResourceKey<Level> dimension, final ChunkPos chunk) {
        return file().inChunk(dimension, chunk).stream().map(this::view).toList();
    }

    @Override
    public int size() {
        return file().size();
    }

    @Override
    public Optional<RecordView> byKey(final String identityKey) {
        return file().all().stream().filter(r -> r.identity().asKey().equals(identityKey)).findFirst().map(this::view);
    }

    /** The record itself by its key (internal callers: the session listener, commands). */
    public Optional<Rec> recordByKey(final String identityKey) {
        return file().all().stream().filter(r -> r.identity().asKey().equals(identityKey)).findFirst();
    }

    @Override
    public <C> Optional<C> live(final TargetIdentity target, final Class<C> type) {
        return file().get(target).filter(zones::watched).flatMap(r -> lives.read(r, type));
    }

    // ---- beginning -------------------------------------------------------------------------------------------------

    /** Why a stint failed last, for a begin or a touch whose stint failed inside it (0.9.0). */
    private Component lastFailure = Component.translatable("stint.failed.no_detail");

    @Override
    public StintStart begin(final ServerPlayer player, final ResourceLocation targetFile, final Touched touched, final Object args) {
        java.util.Objects.requireNonNull(args, "args");
        final Optional<SequenceFile> seq = data().target(targetFile).flatMap(tf -> data().sequence(tf.sequence()));
        final int i = seq.map(Lives::liveIndex).orElse(-1);
        if (i >= 0 && seq.get().steps().get(i).settings() instanceof dev.acemagex.stint.step.LiveSession.Settings s && !s.mechanic().beginArgs().isInstance(args)) {
            LOG.error("Stint: a stint on {} was begun with arguments of {}, and its mechanic {} takes {}: refused", targetFile, args.getClass().getName(),
                    s.mechanicId(), s.mechanic().beginArgs().getName());
            return new StintStart.Refused(Component.translatable("stint.begin.bad_args"));
        }
        lives.pendingArgs = args;
        try {
            return begin(player, targetFile, touched);
        } finally {
            // a sequence with no live step, or one whose live step did not begin in this call
            if (lives.pendingArgs != null) LOG.debug("Stint: the arguments of a begin on {} were not used: no live step began in it", targetFile);
            lives.pendingArgs = null;
        }
    }

    /** 0.25.0: what the stint begun in this call is to be: a recording's, with its luck. */
    private Rec.Played begunFor;
    private long begunLuck;

    /** 0.25.0: begins a stint that a recording is played on ({@code Replay}). */
    public StintStart play(final ServerPlayer worker, final ResourceLocation targetFile, final Touched touched, final Rec.Played played, final long luck) {
        begunFor = java.util.Objects.requireNonNull(played, "played");
        begunLuck = luck;
        try {
            return begin(worker, targetFile, touched);
        } finally {
            begunFor = null;
        }
    }

    @Override
    public StintStart touch(final ServerPlayer player, final Touched touched) {
        final Optional<Rec> existing = recordOf(player.serverLevel(), touched);
        if (existing.isPresent()) return takeUp(player, existing.get());
        // a file that cannot take the target does not speak for the next: two may share a block and differ in size (B-216)
        StintStart refused = null;
        // 0.14.0: a piece put down half worked goes on under the file it began under, whichever others could take it
        final Optional<TargetFile> own = touched instanceof Touched.Block b ? workFile(player.serverLevel(), b.pos()) : Optional.empty();
        for (final TargetFile tf : own.isPresent() ? List.of(own.get()) : data().asked()) {
            // 0.21.0: a file for other workpieces is as good as not there, so it refuses nothing either
            if (own.isEmpty() && touched instanceof Touched.Block b && !Placed.fits(tf.pieces(), player.serverLevel(), List.of(b.pos()))) continue;
            final TargetFound found;
            try {
                found = tf.spec().find(new FindContext(player.serverLevel(), Optional.of(player), touched));
            } catch (final RuntimeException ex) {
                LOG.error("Stint: target file {} failed finding a target: {}", tf.id(), ex.toString());
                continue;
            }
            switch (found) {
                case TargetFound.Refused r -> {
                    // 0.3.1 (B-168): a refusal is the stint's only when the touched thing is of what the spec starts from
                    if (refused == null && refusalCounts(tf.spec(), player.serverLevel(), touched)) refused = new StintStart.Refused(r.reason());
                }
                case TargetFound.Found f -> {
                    final Optional<Rec> again = file().get(f.target().identity());
                    if (again.isEmpty() && own.isEmpty() && !Placed.fits(tf.pieces(), player.serverLevel(), f.target().members())) continue;
                    return again.isPresent() ? takeUp(player, again.get()) : start(player, tf, f.target(), null);
                }
                default -> { }
            }
        }
        return refused != null ? refused : new StintStart.NotThis();
    }

    @Override
    public StintStart begin(final ServerPlayer player, final ResourceLocation targetFile, final Touched touched) {
        final Optional<TargetFile> tf = data().target(targetFile);
        if (tf.isEmpty()) return new StintStart.Refused(Component.translatable("stint.begin.no_file", targetFile.toString()));
        final TargetFound found = tf.get().spec().find(new FindContext(player.serverLevel(), Optional.of(player), touched));
        return switch (found) {
            case TargetFound.Refused r -> new StintStart.Refused(r.reason());
            case TargetFound.Found f -> {
                final Optional<Rec> existing = file().get(f.target().identity());
                // 0.21.0: named outright, a file still takes only the workpieces it is for; one put down half worked is its own
                final boolean own = touched instanceof Touched.Block b && workFile(player.serverLevel(), b.pos()).filter(tf.get()::equals).isPresent();
                if (existing.isEmpty() && !own && !Placed.fits(tf.get().pieces(), player.serverLevel(), f.target().members())) yield new StintStart.NotThis();
                // 0.21.0: a kept record goes on under its own file, whose mechanic takes no other file's arguments
                if (existing.isPresent() && !existing.get().file.equals(tf.get().id())) lives.pendingArgs = null;
                yield existing.isPresent() ? takeUp(player, existing.get()) : start(player, tf.get(), f.target(), null);
            }
            default -> new StintStart.NotThis();
        };
    }

    /**
     * Whether a target file's refusal of a touch is the stint's to show (0.3.1, B-168): the touched block's block is one
     * the spec starts from ({@code claimBlocks}), or the touched entity's type one of its {@code claimEntities}. A spec
     * naming neither set (a kind that does not answer them) keeps 0.3.0's rule: its refusal counts, since Stint cannot
     * tell. Anything else touched (an unloaded block, a block or entity of another kind) is no member: the press goes on.
     */
    static <B, E> boolean refusalCounts(final Set<B> blocks, final Set<E> entities, final Optional<B> touchedBlock, final Optional<E> touchedEntity) {
        if (blocks.isEmpty() && entities.isEmpty()) return true;
        if (touchedBlock.isPresent()) return blocks.contains(touchedBlock.get());
        if (touchedEntity.isPresent()) return entities.contains(touchedEntity.get());
        return false;
    }

    private static boolean refusalCounts(final TargetSpec spec, final ServerLevel level, final Touched touched) {
        // a staked box (a zone's) is no click: its refusals keep 0.3.0's rule
        if (touched instanceof Touched.Box) return true;
        final Set<net.minecraft.world.level.block.Block> blocks;
        final Set<net.minecraft.world.entity.EntityType<?>> entities;
        try {
            blocks = spec.claimBlocks();
            entities = spec.claimEntities();
        } catch (final RuntimeException ex) {
            // a spec whose sets fail keeps 0.3.0's rule (its refusal counts), as find's own failures are caught above
            LOG.error("Stint: a target spec failed naming what it starts from: {}", ex.toString());
            return true;
        }
        final Optional<net.minecraft.world.level.block.Block> block = touched instanceof Touched.Block b && level.isLoaded(b.pos())
                ? Optional.of(level.getBlockState(b.pos()).getBlock()) : Optional.empty();
        final Optional<net.minecraft.world.entity.EntityType<?>> type = touched instanceof Touched.OfEntity e ? Optional.of(e.entity().getType()) : Optional.empty();
        return refusalCounts(blocks, entities, block, type);
    }

    private Optional<Rec> recordOf(final ServerLevel level, final Touched touched) {
        return switch (touched) {
            case Touched.Block b -> file().at(level.dimension(), b.pos());
            case Touched.OfEntity e -> file().of(e.entity().getUUID());
            case Touched.Box box -> file().at(level.dimension(), new BlockPos(box.box().minX(), box.box().minY(), box.box().minZ()));
        };
    }

    /** A touch of a record already kept: a released one starts again; one in play is taken up. */
    private StintStart takeUp(final ServerPlayer player, final Rec r) {
        final Optional<TargetFile> tf = data().target(r.file);
        if (tf.isEmpty()) return new StintStart.Refused(Component.translatable("stint.begin.file_gone", r.file.toString()));
        // 0.11.0: a finishing record's changed members leave it, and the rest go on
        if (!finishes.settle(r)) return new StintStart.Refused(Component.translatable("stint.target.gone"));
        // a zone in play is still there while its blocks are as expected (its watch decides); every other record asks its kind
        final boolean zoneInPlay = !r.released && r.identity().id() instanceof TargetId.Zone;
        if (!zoneInPlay && stillThere(r) == StillThere.GONE) {
            end(r, StintEndReason.TARGET_GONE, Optional.empty(), Optional.of(player));
            return new StintStart.Refused(Component.translatable("stint.target.gone"));
        }
        if (r.released) return start(player, tf.get(), r.target, r);
        // 0.9.0: the arguments of a begin are for a new stint only: this one is in play, whatever step begins now
        // (0.21.0: unless nothing on it has begun, a listener having taken what its first step draws: then nobody had them)
        if (lives.pendingArgs != null && !Begins.untouched(r)) {
            LOG.debug("Stint: {} is in play already: the arguments of a begin on it are ignored", r.identity().asKey());
            lives.pendingArgs = null;
        }
        final int failedIn = failures;
        final SequenceFile seq = sequenceOf(r);
        if (seq == null) {
            return new StintStart.Refused(sequenceChanged(r) ? Component.translatable("stint.begin.sequence_changed", String.valueOf(r.sequence))
                    : Component.translatable("stint.begin.sequence_gone", String.valueOf(r.sequence)));
        }
        // 0.9.0: a live session is taken up only with its whole zone loaded and compared again
        if (lives.live(r) && !zones.watched(r)) return new StintStart.Refused(Component.translatable("stint.begin.move_closer"));
        // 0.9.0: a live session's mechanic says who may join it, before its room is looked at
        final boolean joins = lives.playing(r) && !sessions.holds(player, r);
        if (joins && !lives.mayJoin(r, player)) return new StintStart.NotThis();
        // 0.21.0: one on which nothing has begun is asked as a new one is, before anybody holds it
        final Map<Integer, Asked> asked = Begins.untouched(r) && !overdue(r) ? askOpen(r, seq, player) : Map.of();
        final Optional<Component> no = refusal(asked);
        if (no.isPresent()) return new StintStart.Refused(no.get());
        final Optional<Component> held = sessions.claim(player, r);
        if (held.isPresent()) return new StintStart.Refused(held.get());
        resolveDue(r);
        if (!alive(r)) return new StintStart.Refused(Component.translatable("stint.target.ended"));
        if (joins) {
            lives.holder(r, player, dev.acemagex.stint.api.HolderChange.JOINED, Optional.empty());
            if (!alive(r)) return gone(r, seq, failedIn);
        }
        // 0.2.0: the open steps already begun hear that the stint was taken up (a beat begun before a restart, whose session never left)
        for (final int i : Progress.open(seq.optionals(), states(r))) {
            if (!alive(r)) break;
            if (!begun(r.steps.get(i)) || r.steps.get(i).state != StepState.PENDING) continue;
            final StepDef d = seq.steps().get(i);
            call(r, seq, i, Optional.of(player), c -> resumedRaw(d.type(), c));
        }
        if (!alive(r)) return gone(r, seq, failedIn);
        if (Progress.complete(seq.optionals(), states(r))) {
            complete(r, Optional.of(player));
        } else {
            Optional<Component> refused = Optional.empty();
            for (final int i : Progress.open(seq.optionals(), states(r))) {
                if (!alive(r)) break;
                openStep(r, seq, i, Optional.of(player)); // open already, unless its stint did not begin (letGo)
                final Optional<Component> why = beginStep(r, seq, i, Optional.of(player), Begins.stands(r, asked, i));
                if (why.isPresent()) refused = why;
            }
            if (letGo(r, refused)) return new StintStart.Refused(refused.get());
        }
        if (!alive(r)) return gone(r, seq, failedIn);
        listener.changed(r);
        return new StintStart.Resumed(view(r));
    }

    /**
     * What a step said to beginning now: why not, or empty with how many of each input it draws. Worked out once and drawn as
     * asked (0.21.0), since a count may be random: worked out again, it could refuse a stint already begun.
     */
    private record Asked(Optional<Component> no, int[] wants) { }

    private static final int[] NONE = {};

    private static Optional<Component> refusal(final Map<Integer, Asked> asked) {
        return Begins.refusal(asked.values().stream().map(Asked::no).toList());
    }

    /** 0.21.0: what each open step not yet begun says to beginning now for this player. Nothing is drawn or changed. */
    private Map<Integer, Asked> askOpen(final Rec r, final SequenceFile seq, final ServerPlayer player) {
        final Map<Integer, Asked> out = new LinkedHashMap<>();
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return out;
        for (final int i : Progress.open(seq.optionals(), states(r))) {
            if (!begun(r.steps.get(i))) out.put(i, ask(r, i, seq.steps().get(i), level.get(), player));
        }
        return out;
    }

    /** Whether a step's deadline or the sequence's clock has run out and is still to be resolved. */
    private boolean overdue(final Rec r) {
        return r.clock.isPresent() && r.clock.getAsLong() <= now()
                || r.steps.stream().anyMatch(s -> s.state == StepState.PENDING && s.deadline.isPresent() && s.deadline.getAsLong() <= now());
    }

    /**
     * 0.21.0: when no step began after all, though asked before it would have (a listener of the begin took what it draws),
     * nobody holds the target and none of its time runs; the record stays, and the next touch asks again. Whether it did.
     */
    private boolean letGo(final Rec r, final Optional<Component> refused) {
        if (refused.isEmpty() || !alive(r) || r.released || !Begins.untouched(r)) return false;
        final String key = r.identity().asKey();
        stopClock(r);
        Begins.close(r);
        deadlines.removeIf(d -> d.key().equals(key));
        file().setDirty();
        sessions.release(r);
        listenerHolders(r);
        listener.changed(r);
        return true;
    }

    /** 0.21.0: where a target's numbers wait until a stint of this file begins on it. */
    private static String waitsAt(final ResourceLocation file, final TargetIdentity target) {
        return target.asKey() + " " + file;
    }

    /** The numbers waiting for a stint of a file to begin on a target, for Stint's own rows. */
    public Map<String, Double> waitingNumbers(final ResourceLocation file, final TargetIdentity target) {
        return drawn.waiting(waitsAt(file, target));
    }

    /** What a touch answers when the stint ended inside it: that it failed (0.9.0), or the record as it was. */
    private StintStart gone(final Rec r, final SequenceFile seq, final int failedIn) {
        return failures == failedIn ? new StintStart.Resumed(Views.of(r, seq, Set.of(), List.of(), i -> stroke(r, seq, i))) : new StintStart.Refused(lastFailure);
    }

    private final Set<String> mismatchLogged = new java.util.HashSet<>();

    /** True when the record's steps are its sequence's steps, the same IDs and types in the same order. */
    static boolean matches(final Rec r, final SequenceFile seq) {
        if (r.steps.size() != seq.steps().size()) return false;
        for (int i = 0; i < r.steps.size(); i++) {
            if (!r.steps.get(i).id.equals(seq.steps().get(i).id()) || !r.steps.get(i).type.equals(seq.steps().get(i).typeId())) return false;
        }
        return true;
    }

    /** The most members a blob may have for a stint: every client holds every member (the summary carries them). */
    public static final int MAX_MEMBERS = dev.acemagex.stint.net.Summary.MAX_MEMBERS;

    /** Why a stint may not begin on this target now, or empty. */
    private Optional<Component> refuseStart(final ServerPlayer player, final TargetFile tf, final Target target, final Rec released) {
        if (file().frozen()) return Optional.of(Component.translatable("stint.begin.frozen"));
        if (target.identity().asKey().length() > 256) return Optional.of(Component.translatable("stint.begin.too_long"));
        if (target.identity().id() instanceof TargetId.AtBlock && target.members().size() > MAX_MEMBERS) {
            return Optional.of(Component.translatable("stint.begin.too_large", target.members().size(), MAX_MEMBERS));
        }
        if (target.identity().id() instanceof TargetId.Zone z) {
            final net.minecraft.world.level.levelgen.structure.BoundingBox box = Zones.watched(z, tf.watchAbove());
            if (dev.acemagex.stint.record.Expected.volume(box) > dev.acemagex.heddle.api.ZoneWatches.MAX_VOLUME
                    || box.minY() < player.serverLevel().getMinBuildHeight() || box.maxY() >= player.serverLevel().getMaxBuildHeight()) {
                return Optional.of(Component.translatable("stint.begin.zone_too_large"));
            }
            // a watch must never start over unloaded positions (it would take them as found when they load)
            if (!Zones.loaded(player.serverLevel(), box)) return Optional.of(Component.translatable("stint.begin.move_closer"));
        }
        final ResourceKey<Level> dim = target.identity().dimension().orElse(null);
        if (dim != null && overlaps(dim, target, released)) return Optional.of(Component.translatable("stint.begin.overlaps"));
        return Optional.empty();
    }

    /** True when a block or zone target would share a position with another record (a zone's own place would disturb a neighbour). */
    private boolean overlaps(final ResourceKey<Level> dim, final Target target, final Rec released) {
        if (target.identity().id() instanceof TargetId.AtBlock) {
            for (final BlockPos m : target.members()) {
                final Optional<Rec> other = file().at(dim, m);
                if (other.isPresent() && other.get() != released) return true;
            }
            return false;
        }
        if (target.identity().id() instanceof TargetId.Zone z) {
            final Rec probe = new Rec(target, ResourceLocation.withDefaultNamespace("probe"), 0);
            for (final ChunkPos c : RecordFile.chunksOf(probe)) {
                for (final Rec other : file().inChunk(dim, c)) {
                    if (other == released) continue;
                    if (other.identity().id() instanceof TargetId.Zone oz && intersects(z, oz)) return true;
                    for (final BlockPos m : other.liveMembers()) if (inside(z, m)) return true;
                }
            }
        }
        return false;
    }

    private static boolean inside(final TargetId.Zone z, final BlockPos p) {
        return p.getX() >= z.corner().getX() && p.getX() < z.corner().getX() + z.size().getX() && p.getY() >= z.corner().getY()
                && p.getY() < z.corner().getY() + z.size().getY() && p.getZ() >= z.corner().getZ() && p.getZ() < z.corner().getZ() + z.size().getZ();
    }

    private static boolean intersects(final TargetId.Zone a, final TargetId.Zone b) {
        return a.corner().getX() < b.corner().getX() + b.size().getX() && b.corner().getX() < a.corner().getX() + a.size().getX()
                && a.corner().getY() < b.corner().getY() + b.size().getY() && b.corner().getY() < a.corner().getY() + a.size().getY()
                && a.corner().getZ() < b.corner().getZ() + b.size().getZ() && b.corner().getZ() < a.corner().getZ() + a.size().getZ();
    }

    private StintStart start(final ServerPlayer player, final TargetFile tf, final Target target, final Rec released) {
        final Optional<Component> refused = refuseStart(player, tf, target, released);
        if (refused.isPresent()) return new StintStart.Refused(refused.get());
        final Optional<StintStart> again = goOn(player, tf, target);
        if (again.isPresent()) return again.get();
        final Optional<SequenceFile> seqOpt = data().sequence(tf.sequence());
        if (seqOpt.isEmpty()) return new StintStart.Refused(Component.translatable("stint.begin.sequence_gone", tf.sequence().toString()));
        final SequenceFile seq = seqOpt.get();
        final Rec r = released != null ? released : new Rec(target, tf.id(), now());
        // 0.21.0: drawn at the first touch, and the same ones wait when nothing comes of it
        if (released == null) {
            final Placed from = placed(r, player.serverLevel());
            final Map<String, Double> live = tf.numbers().isEmpty() ? Map.of() : tf.spec().numbers(new TargetQuery(server, target));
            final Found now = new Found(target, from.first().map(Placed.Like::of), Map.copyOf(live));
            r.numbers.putAll(drawn.of(waitsAt(tf.id(), target.identity()), tf, now, () -> draw(r, tf, player, live, from)));
        }
        // 0.21.0: its first steps are asked before anything begins: when all refuse, there is no stint, and a released record stays as it was
        final Rec probe = new Rec(target, tf.id(), now());
        probe.numbers.putAll(r.numbers);
        probe.carvedIdentity = r.carvedIdentity;
        probe.sequence = seq.id();
        for (final StepDef d : seq.steps()) probe.steps.add(new Rec.Step(d.id(), d.typeId()));
        final Map<Integer, Asked> asked = askOpen(probe, seq, player);
        final Optional<Component> no = refusal(asked);
        if (no.isPresent()) return new StintStart.Refused(no.get());
        r.released = false;
        r.plays++;
        r.begun = now();
        r.file = tf.id();
        r.sequence = seq.id();
        r.steps.clear();
        r.inputs.clear();
        r.props.clear();
        r.live = null;
        r.playing = null;
        stopClock(r);
        r.clockOut = false;
        // taken here, so that a stint a listener begins in this one's events is not the recording's
        r.played = begunFor;
        r.luck = begunFor != null ? begunLuck : dev.acemagex.stint.record.Luck.fresh();
        r.draws = 0;
        begunFor = null;
        for (final StepDef d : seq.steps()) r.steps.add(new Rec.Step(d.id(), d.typeId()));
        final Optional<Component> held = sessions.claim(player, r);
        if (held.isPresent()) {
            if (released != null) {
                // put it back as it was: released
                r.released = true;
                r.sequence = null;
                r.steps.clear();
            }
            return new StintStart.Refused(held.get());
        }
        drawn.begun(waitsAt(tf.id(), target.identity()));
        file().put(r);
        places.sync(r);
        final int failedIn = failures;
        if (r.identity().id() instanceof TargetId.Zone) zones.watch(r, tf);
        post.accept(new StintBegunEvent(view(r), Optional.of(player), released != null));
        final List<StepState> none = states(r);
        Optional<Component> why = Optional.empty();
        for (final int i : Progress.open(seq.optionals(), none)) {
            if (!alive(r)) break;
            openStep(r, seq, i, Optional.of(player));
            final Optional<Component> not = beginStep(r, seq, i, Optional.of(player), Begins.stands(r, asked, i));
            if (not.isPresent()) why = not;
        }
        if (letGo(r, why)) return new StintStart.Refused(why.get());
        if (alive(r) && !r.released) {
            listener.changed(r);
            return new StintStart.Begun(view(r));
        }
        // 0.9.0: a stint that failed while it began did not begin; one that completed at once did
        return failedIn == failures ? new StintStart.Begun(Views.of(r, seq, Set.of(), List.of(), i -> stroke(r, seq, i))) : new StintStart.Refused(lastFailure);
    }

    /** The numbers drawn once: each target file quantity, with the target (and the kind's live numbers) in the context. */
    private Map<String, Double> draw(final Rec r, final TargetFile tf, final ServerPlayer player, final Map<String, Double> live, final Placed from) {
        final Map<String, Double> out = new LinkedHashMap<>();
        for (final Map.Entry<String, dev.acemagex.heddle.api.Quantity> e : tf.numbers().entrySet()) {
            final RuleContext ctx = named(RuleContext.of(player.serverLevel()).actor(player).target(TargetView.of(r.identity(), live)), from).build();
            double v;
            try {
                v = e.getValue().value(ctx);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: number {} of {} failed: {}", e.getKey(), tf.id(), ex.toString());
                v = 0;
            }
            out.put(e.getKey(), Double.isFinite(v) ? v : 0);
        }
        return out;
    }

    // ---- steps -----------------------------------------------------------------------------------------------------

    List<StepState> states(final Rec r) {
        return r.steps.stream().map(s -> s.state).toList();
    }

    boolean alive(final Rec r) {
        return file().get(r.identity()).orElse(null) == r;
    }

    private void openStep(final Rec r, final SequenceFile seq, final int i, final Optional<ServerPlayer> player) {
        final Rec.Step s = r.steps.get(i);
        final StepDef d = seq.steps().get(i);
        if (s.opened.isPresent()) return;
        s.opened = OptionalLong.of(now());
        if (d.length().isPresent()) {
            long ticks = 1;
            final Optional<ServerLevel> level = level(r);
            if (level.isPresent()) {
                try {
                    final double v = d.length().get().value(context(r, level.get(), player).random(dev.acemagex.stint.record.Luck.of(r)).build());
                    ticks = Double.isFinite(v) ? Math.max(1, Math.round(v)) : 1;
                } catch (final RuntimeException ex) {
                    LOG.error("Stint: the length of step {} of {} threw: {}; 1 tick", d.id(), r.identity().asKey(), ex.toString());
                }
            }
            s.deadline = OptionalLong.of(now() + ticks);
            deadlines.add(new Due(s.deadline.getAsLong(), r.identity(), s.id));
        }
        if (seq.clock().isPresent() && seq.clock().get().from().equals(d.id())) startClock(r, seq.clock().get(), player);
        file().setDirty();
    }

    // ---- 0.8.0: the sequence's clock (docs/data-formats-veins-order.md) ---------------------------------------------

    /** The step a {@link Due} names when it is the sequence's clock that is due, not a step's deadline. */
    private static final String CLOCK = "";

    private void startClock(final Rec r, final dev.acemagex.stint.data.Defs.ClockDef c, final Optional<ServerPlayer> player) {
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return;
        long ticks = 1;
        try {
            final double v = c.length().value(context(r, level.get(), player).random(dev.acemagex.stint.record.Luck.of(r)).build());
            ticks = Double.isFinite(v) ? Math.max(1, Math.round(v)) : 1;
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the clock's length on {} threw: {}; 1 tick", r.identity().asKey(), ex.toString());
        }
        stopClock(r);
        r.clock = OptionalLong.of(now() + ticks);
        deadlines.add(new Due(r.clock.getAsLong(), r.identity(), CLOCK));
    }

    /** A step says the rest runs by itself: the clock stops, unless it had already run out (a tick that found it late). */
    void stopClockInTime(final Rec r) {
        if (r.clock.isPresent() && r.clock.getAsLong() <= now()) r.clockOut = true;
        stopClock(r);
    }

    /** The clock stops for good. */
    void stopClock(final Rec r) {
        if (r.clock.isEmpty()) return;
        r.clock = OptionalLong.empty();
        deadlines.removeIf(d -> d.key().equals(r.identity().asKey()) && d.step().equals(CLOCK));
        waiting.removeIf(d -> d.key().equals(r.identity().asKey()) && d.step().equals(CLOCK));
        file().setDirty();
    }

    /**
     * The clock ran out: the steps it costs count as 0 from now on ({@link #weighted}), each open step before the one it
     * runs through ends now, and that one stays open to be played.
     */
    private void clockDue(final Rec r, final SequenceFile seq) {
        if (r.clock.isEmpty() || r.clock.getAsLong() > now()) return;
        stopClock(r);
        if (seq.clock().isEmpty()) return;
        r.clockOut = true;
        file().setDirty();
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return;
        final Optional<ServerPlayer> holder = sessions.online(r).stream().filter(h -> h.level() == level.get()).findFirst();
        final int through = seq.index(seq.clock().get().through());
        for (int n = 0; n < r.steps.size() && alive(r); n++) {
            final OptionalInt cur = Progress.current(seq.optionals(), states(r));
            if (cur.isEmpty() || cur.getAsInt() >= through) break;
            endNow(r, seq, cur.getAsInt(), holder, StepReason.DEADLINE_PASSED);
            if (r.steps.get(cur.getAsInt()).state == StepState.PENDING) break;
        }
        if (!alive(r)) return;
        for (final ServerPlayer h : sessions.online(r)) h.displayClientMessage(Component.translatable("stint.clock.out"), true);
        listener.changed(r);
    }

    /** Ends an open step now, with what it has ({@code StepType.endNow}); a type that resolves nothing fails. */
    private void endNow(final Rec r, final SequenceFile seq, final int i, final Optional<ServerPlayer> player, final StepReason hint) {
        final StepDef d = seq.steps().get(i);
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return;
        if (!begun(r.steps.get(i))) setState(r, i, d, d.type().state().initial());
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), player);
        // 0.9.0: bracketed as every call is
        lives.enter(r);
        try {
            try {
                endNowRaw(d.type(), c);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: step {} of {} threw on being ended: {}", d.id(), r.identity().asKey(), ex.toString());
            } finally {
                c.close();
            }
            // ended from outside, a step that does not pass counts as missed, whatever its on_fail says: neither a first blow
            // nor a clock run out ever ends a stint
            if (c.kind == Ctx.Kind.PASS || c.kind == Ctx.Kind.SKIP) settle(r, seq, c, hint);
            else if (alive(r)) resolve(r, seq, i, StepState.FAILED, c.kind == Ctx.Kind.FAIL ? c.score : 0, hint != null ? hint : StepReason.FAILED, player);
        } finally {
            lives.exit(r);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void endNowRaw(final StepType type, final Ctx c) {
        type.endNow(c);
    }

    /** How long, in ticks, a second act still answers the first one's warning that it ends the open step. */
    private static final int AGAIN = 60;
    /** When each player last acted on a step that would end the open one: "<identity key> <step> <player>" to the game time. Not saved. */
    private final Map<String, Long> ending = new HashMap<>();

    /** Whether a step not yet open would begin for this player and take the act ({@code StepType.mayAct}), asked with a context that changes nothing; a throw refuses. */
    private Optional<Component> mayAct(final Rec r, final int i, final StepDef d, final ServerPlayer player, final Object act) {
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return Optional.of(Component.translatable("stint.act.not_open", d.id()));
        final Optional<Component> no = ask(r, i, d, level.get(), player).no();
        if (no.isPresent()) return no;
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), Optional.of(player));
        c.readOnly = true;
        try {
            return mayActRaw(d.type(), c, act);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: step {} of {} threw asking whether it may act: {}", d.id(), r.identity().asKey(), ex.toString());
            return Optional.of(Component.translatable("stint.act.not_open", d.id()));
        } finally {
            c.close();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Optional<Component> mayActRaw(final StepType type, final Ctx c, final Object act) {
        return type.mayAct(c, act);
    }

    /** {@code StepType.finished} of the open step, asked with a context that changes nothing; a throw is logged and answers no. */
    private boolean finished(final Rec r, final int i, final StepDef d, final ServerPlayer player) {
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty() || !begun(r.steps.get(i))) return false;
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), Optional.of(player));
        c.readOnly = true;
        try {
            return finishedRaw(d.type(), c);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: step {} of {} threw asking whether it is finished: {}", d.id(), r.identity().asKey(), ex.toString());
            return false;
        } finally {
            c.close();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean finishedRaw(final StepType type, final Ctx c) {
        return type.finished(c);
    }

    static boolean begun(final Rec.Step s) {
        return s.data != null || s.value != null;
    }

    /**
     * Begins an open step that has not begun: its needs, its inputs, its first state, then its type's begin. Answers why it
     * refused, once the player has read it; empty when it began or was not asked. {@code said} is what it answered a moment ago,
     * before the stint began (0.21.0, {@link #askOpen}): that stands, and it is not asked again, since needs and counts may be random.
     */
    private Optional<Component> beginStep(final Rec r, final SequenceFile seq, final int i, final Optional<ServerPlayer> player, final Optional<Asked> said) {
        final Rec.Step s = r.steps.get(i);
        final StepDef d = seq.steps().get(i);
        if (s.state != StepState.PENDING || begun(s)) return Optional.empty();
        // a step begins once, when it is open and a player is there (the next touch begins it otherwise; begun is stored as its state)
        if (player.isEmpty()) return Optional.empty();
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return Optional.empty();
        final Asked a = said.isPresent() ? said.get() : ask(r, i, d, level.get(), player.get());
        Optional<Component> no = a.no();
        // it may no longer be ready, or the input gone, once the begin was told (a listener's doing)
        if (no.isEmpty() && said.isPresent()) no = ready(r, i, d, level.get(), player);
        if (no.isEmpty() && a.wants().length > 0) no = drawAll(r, d, player.get(), a.wants(), true);
        if (no.isPresent()) {
            player.get().displayClientMessage(no.get(), true);
            return no;
        }
        setState(r, i, d, d.type().state().initial());
        call(r, seq, i, player, c -> beginRaw(d.type(), c));
        return Optional.empty();
    }

    /** Whether a step would begin for this player now: its needs, its type's readiness, its inputs; nothing is drawn. */
    private Asked ask(final Rec r, final int i, final StepDef d, final ServerLevel level, final ServerPlayer player) {
        final Optional<ServerPlayer> p = Optional.of(player);
        if (d.needs().isPresent()) {
            final Verdict v = d.needs().get().test(context(r, level, p).build());
            if (!v.passed()) return new Asked(Optional.of(v.reason().orElse(Component.translatable("stint.step.needs"))), NONE);
        }
        // 0.2.0: the type's own readiness, before any input is drawn (a vein too buried for its spikes)
        final Optional<Component> notReady = ready(r, i, d, level, p);
        if (notReady.isPresent()) return new Asked(notReady, NONE);
        if (d.inputs().isEmpty() || Readers.drawsItself(d)) return new Asked(Optional.empty(), NONE);
        final int[] wants = d.inputs().stream().mapToInt(in -> inputsWanted(r, d, in, level, p)).toArray();
        return new Asked(drawAll(r, d, player, wants, false), wants);
    }

    /**
     * 0.14.0: all of a step's inputs drawn at once into the record, or none and why not. Without {@code take} it only asks.
     * One stack never counts for two inputs ({@link Inputs#allot}). {@code wants}: how many each input asks for.
     */
    private Optional<Component> drawAll(final Rec r, final StepDef d, final ServerPlayer p, final int[] wants, final boolean take) {
        final List<InputDef> ins = d.inputs();
        final List<ItemStack> from = stacks(p);
        final int[] held = from.stream().mapToInt(ItemStack::getCount).toArray();
        final Inputs.Allotted a = Inputs.allot(wants, k -> ins.get(k).item().isPresent(), held, (k, slot) -> matches(ins.get(k), from.get(slot)));
        if (a.lacking() >= 0) {
            final int k = a.lacking();
            return Optional.of(ins.size() == 1 ? Component.translatable("stint.step.inputs_lacking", a.have(), wants[k])
                    : Component.translatable("stint.step.input_lacking", a.have(), wants[k], named(ins.get(k))));
        }
        if (!take) return Optional.empty();
        final int before = r.inputs.size();
        for (int k = 0; k < ins.size(); k++) {
            for (int slot = 0; slot < held.length; slot++) {
                final int n = a.taken()[k][slot];
                if (n > 0) r.inputs.add(new Rec.Input(from.get(slot).split(n), d.id(), ins.get(k).returns(), ins.get(k).name()));
            }
        }
        p.getInventory().setChanged();
        file().setDirty();
        drew(r, before);
        return Optional.empty();
    }

    /** 0.25.0: tells of the inputs drawn since the record held so many. */
    private void drew(final Rec r, final int before) {
        if (r.inputs.size() == before) return;
        try {
            notice.drew(r, r.inputs.subList(before, r.inputs.size()).stream().map(Rec.Input::stack).toList());
        } catch (final RuntimeException ex) {
            LOG.error("Stint: who hears of the inputs of {} threw: {}", r.identity().asKey(), ex.toString(), ex);
        }
    }

    /** What an input asks for, in the player's language: the item's name, or the tag's where some mod names it. */
    private static Component named(final InputDef in) {
        if (in.tag().isPresent()) return Component.translatableWithFallback(net.neoforged.neoforge.common.Tags.getTagTranslationKey(in.tag().get()), "#" + in.tag().get().location());
        return BuiltInRegistries.ITEM.getOptional(in.item().orElseThrow()).map(net.minecraft.world.item.Item::getDescription).orElse(Component.literal(in.item().get().toString()));
    }

    /** {@code StepType.ready}, asked with a context whose resolutions are ignored (a step not begun cannot resolve); a throw is logged and refuses. */
    private Optional<Component> ready(final Rec r, final int i, final StepDef d, final ServerLevel level, final Optional<ServerPlayer> player) {
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level, player);
        c.readOnly = true;
        try {
            return readyRaw(d.type(), c);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: step {} ({}) of {} threw asking whether it is ready: {}", d.id(), d.typeId(), r.identity().asKey(), ex.toString());
            return Optional.of(Component.translatable("stint.step.not_ready"));
        } finally {
            c.close();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Optional<Component> readyRaw(final StepType type, final Ctx c) {
        return type.ready(c);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void beginRaw(final StepType type, final Ctx c) {
        type.begin(c);
    }

    /** 0.9.0: a pending step's deadline set anew, {@code ticks} from now (a live mechanic's own length; 0.16.0 any step's). */
    void deadlineIn(final Rec r, final int i, final long ticks) {
        final Rec.Step s = r.steps.get(i);
        final String key = r.identity().asKey();
        deadlines.removeIf(d -> d.key().equals(key) && d.step().equals(s.id));
        waiting.removeIf(d -> d.key().equals(key) && d.step().equals(s.id));
        s.deadline = OptionalLong.of(now() + ticks);
        deadlines.add(new Due(s.deadline.getAsLong(), r.identity(), s.id));
        file().setDirty();
        listener.changed(r);
    }

    /** Calls a step type with a fresh context, then applies what it resolved. */
    void call(final Rec r, final SequenceFile seq, final int i, final Optional<ServerPlayer> player, final Consumer<Ctx<?, ?>> what) {
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) return;
        final Ctx<?, ?> c = new Ctx<>(this, r, i, seq.steps().get(i), level.get(), player);
        // 0.9.0: what disturbs the zone inside the call waits until it returns and what it resolved is applied
        lives.enter(r);
        try {
            try {
                what.accept(c);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: step {} ({}) of {} threw: {}", c.def.id(), c.def.typeId(), r.identity().asKey(), ex.toString(), ex);
            } finally {
                c.close();
            }
            settle(r, seq, c, null);
        } finally {
            lives.exit(r);
        }
    }

    /** Applies what a call resolved. {@code hint} overrides the reason (LEFT, DEADLINE_PASSED, COMPLETED_BY_COMMAND). */
    void settle(final Rec r, final SequenceFile seq, final Ctx<?, ?> c, final StepReason hint) {
        if (!alive(r)) return;
        // 0.9.0: a live session resolving with nobody acting (on its tick), or as somebody leaves, is finished by its first
        // holder still there
        final Optional<ServerPlayer> who = c.quiet && c.player.filter(p -> sessions.holds(p, r)).isEmpty() ? finisher(r, c.level).or(() -> c.player) : c.player;
        switch (c.kind) {
            case NONE -> {
                if (c.quiet) return;
                file().setDirty();
                listener.changed(r);
            }
            case PASS -> resolve(r, seq, c.index, StepState.PASSED, c.score, hint != null ? hint : StepReason.PASSED, who);
            case SKIP -> resolve(r, seq, c.index, StepState.SKIPPED, Double.NaN, StepReason.SKIPPED, c.player);
            case FAIL -> {
                final StepReason reason = hint != null ? hint : StepReason.FAILED;
                switch (c.def.onFail()) {
                    case COUNT_AS_MISSED -> resolve(r, seq, c.index, StepState.FAILED, c.score, reason, who);
                    case END_WITH_SCORE -> resolve(r, seq, c.index, StepState.PASSED, c.score, reason, who);
                    case FAIL_STINT -> {
                        if (ore(r)) {
                            LOG.error("Stint: step {} of {} asked to fail a stint on ore: refused (the builder's floor); counted as missed", c.def.id(), r.identity().asKey());
                            resolve(r, seq, c.index, StepState.FAILED, c.score, reason, c.player);
                        } else {
                            LOG.debug("Stint: {} fails at its step {} ({})", r.identity().asKey(), c.def.id(), reason);
                            end(r, StintEndReason.FAILED, Optional.of(FailWords.of(c.def, reason)), c.player);
                        }
                    }
                }
            }
            case FAIL_STINT -> end(r, StintEndReason.FAILED, Optional.ofNullable(c.failReason), c.player);
        }
    }

    /** The first holder online in the target's level who may finish a stint (in survival, alive). */
    Optional<ServerPlayer> finisher(final Rec r, final ServerLevel level) {
        return sessions.online(r).stream().filter(h -> h.level() == level && h.isAlive() && !h.isCreative() && !h.isSpectator()).findFirst();
    }

    boolean ore(final Rec r) {
        return data().target(r.file).map(TargetFile::ore).orElse(false);
    }

    boolean mayFailStint(final Rec r, final StepDef d) {
        if (ore(r)) {
            LOG.error("Stint: step {} of {} asked to fail a stint on ore: refused (the builder's floor)", d.id(), r.identity().asKey());
            return false;
        }
        if (!d.type().offers().contains(OnFail.FAIL_STINT)) {
            LOG.error("Stint: step {} of {} asked to fail its stint, and its type {} does not offer fail_stint: refused", d.id(), r.identity().asKey(), d.typeId());
            return false;
        }
        return true;
    }

    private void resolve(final Rec r, final SequenceFile seq, final int i, final StepState to, final double score, final StepReason reason,
                         final Optional<ServerPlayer> player) {
        final double given = r.played == null || to == StepState.SKIPPED ? score : r.played.score(seq.steps().get(i).id(), to == StepState.PASSED, score);
        final List<Boolean> opt = seq.optionals();
        final List<StepState> before = states(r);
        final List<StepState> after;
        try {
            after = Progress.resolve(opt, before, i, to);
        } catch (final IllegalArgumentException ex) {
            LOG.warn("Stint: step {} of {} could not resolve to {}: {}", seq.steps().get(i).id(), r.identity().asKey(), to, ex.getMessage());
            return;
        }
        final List<Integer> changed = new ArrayList<>();
        for (int j = 0; j < after.size(); j++) {
            if (after.get(j) != before.get(j)) {
                final Rec.Step s = r.steps.get(j);
                s.state = after.get(j);
                s.reason = Optional.of(j == i ? reason : StepReason.SKIPPED);
                if (j == i && !Double.isNaN(given)) s.score = OptionalDouble.of(given);
                if (seq.clock().isPresent() && seq.clock().get().through().equals(s.id)) stopClock(r);
                s.deadline.ifPresent(dl -> deadlines.removeIf(d -> d.key().equals(r.identity().asKey()) && d.step().equals(s.id)));
                changed.add(j);
            }
        }
        file().setDirty();
        for (final int j : changed) {
            final Rec.Step s = r.steps.get(j);
            post.accept(new StepResolvedEvent(view(r), player, view(r).steps().get(j), s.reason.orElse(StepReason.PASSED)));
        }
        if (Progress.complete(opt, after)) {
            complete(r, player);
            return;
        }
        for (final int j : Progress.opened(opt, before, after)) {
            if (!alive(r)) return;
            openStep(r, seq, j, player);
            beginStep(r, seq, j, player, Optional.empty());
        }
        if (alive(r)) listener.changed(r);
    }

    // ---- acts ------------------------------------------------------------------------------------------------------

    @Override
    public ActResult act(final ServerPlayer player, final TargetIdentity target, final String step, final Object act) {
        return act(player, target, step, act, ActSource.SERVER);
    }

    @Override
    public ActResult trace(final ServerPlayer player, final TargetIdentity target, final String step, final int stroke, final net.minecraft.world.phys.Vec3 at) {
        return act(player, target, step, new dev.acemagex.stint.step.TraceStep.Sample(stroke, at));
    }

    @Override
    public void recheck(final TargetIdentity target) {
        file().get(target).ifPresent(r -> recheck.put(r.identity().asKey(), r.identity()));
    }

    @Override
    public void unpaid(final TargetIdentity target) {
        file().get(target).filter(r -> r.paying).ifPresent(r -> r.unpaid = true);
    }

    @Override
    public ActResult strike(final ServerPlayer player, final TargetIdentity target, final String step, final String prop) {
        return act(player, target, step, new dev.acemagex.stint.step.HammerStep.Blow(prop));
    }

    public ActResult act(final ServerPlayer player, final TargetIdentity target, final String step, final Object act, final ActSource source) {
        return act(player, target, step, act, source, false);
    }

    /** {@code checkedClient}: the caller already refused a client act its step type does not take (before decoding it). */
    public ActResult act(final ServerPlayer player, final TargetIdentity target, final String step, final Object act, final ActSource source, final boolean checkedClient) {
        return act(Optional.of(player), target, step, act, source, checkedClient);
    }

    @Override
    public ActResult worldAct(final TargetIdentity target, final String step, final Object act) {
        return act(Optional.empty(), target, step, act, ActSource.WORLD, true);
    }

    /** With no player only an act of a live mechanic's own world side ({@code WORLD}). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private ActResult act(final Optional<ServerPlayer> player, final TargetIdentity target, final String step, final Object act, final ActSource source, final boolean checkedClient) {
        final Optional<Rec> ro = file().get(target);
        if (ro.isEmpty() || ro.get().released) return new ActResult.Refused(Component.translatable("stint.act.no_stint"));
        final Rec r = ro.get();
        if (player.isPresent() && !sessions.holds(player.get(), r)) return new ActResult.Refused(Component.translatable("stint.act.not_holder"));
        final SequenceFile seq = sequenceOf(r);
        if (seq == null) return new ActResult.Refused(Component.translatable("stint.begin.sequence_gone", String.valueOf(r.sequence)));
        final int i = seq.index(step);
        // 0.8.0: an act on the step that ends the open one ("ended_by"): asked first, then the open step ends with what it
        // has, which opens this one, and the act goes on to it
        final OptionalInt cur = Progress.current(seq.optionals(), states(r));
        // (0.9.0: never by an act with no player, which is for a live step already open)
        if (player.isPresent() && i >= 0 && cur.isPresent() && cur.getAsInt() < i && seq.steps().get(cur.getAsInt()).endedBy().filter(step::equals).isPresent()) {
            final StepDef later = seq.steps().get(i);
            final StepType next = later.type();
            if (source == ActSource.CLIENT && !checkedClient && !next.clientActs(later.settings())) return new ActResult.Refused(Component.translatable("stint.act.server_only", step));
            if (!next.actType(later.settings()).isInstance(act)) return new ActResult.Refused(Component.translatable("stint.act.wrong_type", step));
            final Optional<Component> no = mayAct(r, i, later, player.get(), act);
            if (no.isPresent()) return new ActResult.Refused(no.get());
            sessions.touch(player.get(), r);
            // ending a step cannot be taken back, and one click may be a slip: the first only says so, the next one means it;
            // but one that has all it asks for has nothing to lose (0.13.0)
            final String asked = r.identity().asKey() + " " + step + " " + player.get().getUUID();
            final Long at = ending.put(asked, now());
            if ((at == null || now() - at > AGAIN) && !finished(r, cur.getAsInt(), seq.steps().get(cur.getAsInt()), player.get())) return new ActResult.Refused(Component.translatable("stint.ended_by.again"));
            ending.remove(asked);
            endNow(r, seq, cur.getAsInt(), player, null);
            // the later step did not begin (its needs or inputs; the player was told why), or the stint ended: the act did its part
            if (!alive(r) || !begun(r.steps.get(i)) || r.steps.get(i).state != StepState.PENDING) return new ActResult.Taken();
        }
        if (i < 0 || !Progress.open(seq.optionals(), states(r)).contains(i) || !begun(r.steps.get(i))) {
            return new ActResult.Refused(Component.translatable("stint.act.not_open", step));
        }
        final StepDef d = seq.steps().get(i);
        final StepType type = d.type();
        if (source == ActSource.CLIENT && !checkedClient && !type.clientActs(d.settings())) return new ActResult.Refused(Component.translatable("stint.act.server_only", step));
        if (!type.actType(d.settings()).isInstance(act)) return new ActResult.Refused(Component.translatable("stint.act.wrong_type", step));
        if (type instanceof dev.acemagex.stint.step.LiveSession) {
            final Optional<Component> no = lives.refusesAct(r, source);
            if (no.isPresent()) return new ActResult.Refused(no.get());
        } else if (player.isEmpty()) {
            return new ActResult.Refused(Component.translatable("stint.act.wrong_type", step));
        }
        // 0.24.0: before the step hears of the act, so nothing is cut, counted or failed by it
        final Optional<Component> lacks = player.flatMap(p -> lacks(d, p));
        if (lacks.isPresent()) return new ActResult.Refused(lacks.get());
        player.ifPresent(p -> sessions.touch(p, r));
        // 0.25.0: somebody else had a hand in it: from here on it is theirs, and comes out as they do it
        if (r.played != null && player.filter(p -> p.getUUID().equals(r.played.worker)).isEmpty()) r.played = null;
        try {
            notice.taken(r, d, player, act);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: who hears of the acts on {} threw: {}", r.identity().asKey(), ex.toString(), ex);
        }
        call(r, seq, i, player, c -> actRaw(type, c, act, source));
        return new ActResult.Taken();
    }

    /**
     * 0.32.0: whether the work is ready for a worker's recorded act ({@link StepType#moment}). Not yet, while a step that runs by itself comes
     * before the act's own. Now, where the act would be refused: then the act says why. A step that throws is never ready.
     */
    public Moment moment(final ServerPlayer worker, final TargetIdentity target, final String step, final Object act) {
        final Rec r = file().get(target).filter(x -> !x.released && sessions.holds(worker, x)).orElse(null);
        final SequenceFile seq = r == null ? null : sequenceOf(r);
        final int i = seq == null ? -1 : seq.index(step);
        if (i < 0) return Moment.NOW;
        if (!Progress.open(seq.optionals(), states(r)).contains(i) || !begun(r.steps.get(i))) {
            final OptionalInt cur = Progress.current(seq.optionals(), states(r));
            return cur.isPresent() && cur.getAsInt() < i && begun(r.steps.get(cur.getAsInt())) && !ActForms.has(seq.steps().get(cur.getAsInt()).typeId()) ? Moment.NOT_YET : Moment.NOW;
        }
        final StepDef d = seq.steps().get(i);
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty() || !d.type().actType().isInstance(act)) return Moment.NOW;
        final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), Optional.of(worker));
        c.readOnly = true;
        try {
            final Moment m = momentRaw(d.type(), c, act);
            // who waits for the work is not idle
            if (m instanceof Moment.NotYet) sessions.touch(worker, r);
            return m;
        } catch (final RuntimeException ex) {
            LOG.error("Stint: step {} of {} threw asking whether it is the moment: {}", d.id(), r.identity().asKey(), ex.toString(), ex);
            return Moment.never(Component.literal("its step threw " + ex));
        } finally {
            c.close();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Moment momentRaw(final StepType type, final Ctx c, final Object act) {
        return type.moment(c, act);
    }

    /** 0.32.0: the ticks a step still has, by its own time or the sequence's clock; empty for one with no limit. */
    public OptionalLong left(final TargetIdentity target, final String step) {
        final Rec r = file().get(target).filter(x -> !x.released).orElse(null);
        final SequenceFile seq = r == null ? null : sequenceOf(r);
        final int i = seq == null ? -1 : seq.index(step);
        final OptionalLong at = i < 0 ? OptionalLong.empty() : deadline(r, i);
        return at.isEmpty() ? at : OptionalLong.of(at.getAsLong() - now());
    }

    /**
     * 0.24.0: why this player's act on a step that asks again at each ({@link StepType#handAtEveryAct}) is refused: what the
     * step's needs say of the stack in their hand. Empty when it will do, or when what they held a moment ago did ({@link Hands}).
     */
    private Optional<Component> lacks(final StepDef d, final ServerPlayer p) {
        if (!d.type().handAtEveryAct() || d.hand().parts().isEmpty()) return Optional.empty();
        final Optional<Component> no = lacks(d, p, p.getMainHandItem());
        return no.isPresent() && hands.lately(p.getUUID(), server.getTickCount(), Hands.late(p.connection.latency())).stream().anyMatch(s -> lacks(d, p, s).isEmpty()) ? Optional.empty() : no;
    }

    private static Optional<Component> lacks(final StepDef d, final ServerPlayer p, final ItemStack held) {
        return d.hand().lacks(RuleContext.of(p.serverLevel()).actor(p).item(held).build());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void actRaw(final StepType type, final Ctx c, final Object act, final ActSource source) {
        type.act(new StepAct(c, act, source));
    }

    /** The session on {@code r} ended: each begun open step hears it. */
    void left(final Rec r, final ServerPlayer player) {
        if (!alive(r) || r.released) return;
        finishes.left(r, player);
        final SequenceFile seq = sequenceOf(r);
        if (seq == null) return;
        for (final int i : Progress.open(seq.optionals(), states(r))) {
            if (!alive(r)) return;
            if (!begun(r.steps.get(i)) || r.steps.get(i).state != StepState.PENDING) continue;
            final StepDef d = seq.steps().get(i);
            final Optional<ServerLevel> level = level(r);
            if (level.isEmpty()) return;
            final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), Optional.of(player));
            try {
                leftRaw(d.type(), c);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: step {} of {} threw on leaving: {}", d.id(), r.identity().asKey(), ex.toString());
            } finally {
                c.close();
            }
            settle(r, seq, c, StepReason.LEFT);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void leftRaw(final StepType type, final Ctx c) {
        type.left(c);
    }

    // ---- the clock -------------------------------------------------------------------------------------------------

    /** Each server tick: deadlines that passed, the waiting ones once a second, targets to check again, zones to watch again. */
    public void tick() {
        final long now = now();
        while (!deadlines.isEmpty() && deadlines.peek().at() <= now) waiting.add(deadlines.poll());
        if (!waiting.isEmpty() && (server.getTickCount() % 20 == 0 || waiting.size() < 8)) {
            final List<Due> due = new ArrayList<>(waiting);
            waiting.clear();
            for (final Due d : due) {
                final Optional<Rec> r = file().get(d.id());
                if (r.isEmpty()) continue;
                if (!loaded(r.get())) {
                    waiting.add(d);
                    continue;
                }
                resolveDue(r.get());
            }
        }
        recheckAll();
        zones.tick();
        lives.tick();
        if (!playing.isEmpty()) endChoreographies(now);
        final int tick = server.getTickCount();
        hands.forget(tick);
        sessions.each(p -> hands.see(p.getUUID(), p.getMainHandItem(), tick));
        // 0.11.0: last, and each caught by itself: it breaks blocks, which other mods hear
        finishes.tick();
    }

    /**
     * 0.2.0: a choreography whose start plus ticks has passed, on a loaded target, is cleared from its record and told to
     * the record's open, begun steps ({@code StepType.choreographyEnded}); one on an unloaded target waits. The holder
     * online in the target's level is the call's player, so a step that passes then can complete the stint.
     */
    private void endChoreographies(final long now) {
        for (final TargetIdentity id : List.copyOf(playing.values())) {
            final Optional<Rec> ro = file().get(id);
            if (ro.isEmpty() || ro.get().released || ro.get().playing == null) {
                playing.remove(id.asKey());
                continue;
            }
            final Rec r = ro.get();
            if (now < r.playing.start() + r.playing.ticks() || !loaded(r)) continue;
            final ResourceLocation ended = r.playing.id();
            r.playing = null;
            playing.remove(id.asKey());
            file().setDirty();
            final SequenceFile seq = sequenceOf(r);
            final Optional<ServerLevel> level = level(r);
            if (seq == null || level.isEmpty()) continue;
            final Optional<ServerPlayer> holder = sessions.online(r).stream().filter(h -> h.level() == level.get()).findFirst();
            for (final int i : Progress.open(seq.optionals(), states(r))) {
                if (!alive(r)) break;
                if (!begun(r.steps.get(i)) || r.steps.get(i).state != StepState.PENDING) continue;
                final StepDef d = seq.steps().get(i);
                call(r, seq, i, holder, c -> endedRaw(d.type(), c, ended));
            }
            if (alive(r)) listener.changed(r);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void resumedRaw(final StepType type, final Ctx c) {
        type.resumed(c);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void endedRaw(final StepType type, final Ctx c, final ResourceLocation id) {
        type.choreographyEnded(c, id);
    }

    /** After a /reload, once the new data is in place: what was sent of the old is sent again. */
    public void afterReload() {
        lives.afterReload();
        // 0.24.0: a step's needs may name another tool now, and a client asks what it was last sent
        for (final Rec r : List.copyOf(file().all())) {
            final SequenceFile seq = r.released ? null : sequenceOf(r);
            if (seq != null && Progress.open(seq.optionals(), states(r)).stream().anyMatch(i -> seq.steps().get(i).type().handAtEveryAct())) listener.changed(r);
        }
    }

    /** 0.2.0: a step changed the record's props: saved, and sent with the tick's summaries. */
    void propsChanged(final Rec r) {
        file().setDirty();
        listener.changed(r);
    }

    /** Resolves every time-gated step of {@code r} whose deadline has passed (at a tick, a touch or a chunk load). */
    void resolveDue(final Rec r) {
        if (!alive(r) || r.released) return;
        final SequenceFile seq = sequenceOf(r);
        if (seq == null) return;
        // 0.9.0: a live session's deadline waits for its whole zone (any one chunk of it loading comes here too), so its
        // mechanic can put every block of the place in order; tick() keeps it waiting, and Zones.tick asks here again once
        // the zone is whole and compared
        if (lives.live(r) && !zones.watched(r)) return;
        // 0.8.0: the sequence's clock first (it may end a step whose own deadline passed too)
        clockDue(r, seq);
        final long now = now();
        for (int i = 0; i < r.steps.size(); i++) {
            if (!alive(r)) return;
            final Rec.Step s = r.steps.get(i);
            if (s.state != StepState.PENDING || s.deadline.isEmpty() || s.deadline.getAsLong() > now) continue;
            final StepDef d = seq.steps().get(i);
            if (!begun(s)) setState(r, i, d, d.type().state().initial());
            final Optional<ServerLevel> level = level(r);
            if (level.isEmpty()) return;
            // the holder, when one is online and in the target's level, is the deadline's player (so the next step can begin)
            final Optional<ServerPlayer> holder = sessions.online(r).stream().filter(h -> h.level() == level.get()).findFirst();
            final Ctx<?, ?> c = new Ctx<>(this, r, i, d, level.get(), holder);
            // 0.9.0: bracketed as every call is: what disturbs the zone inside it waits until it is settled
            lives.enter(r);
            try {
                try {
                    deadlineRaw(d.type(), c);
                } catch (final RuntimeException ex) {
                    LOG.error("Stint: step {} of {} threw at its deadline: {}", d.id(), r.identity().asKey(), ex.toString());
                } finally {
                    c.close();
                }
                if (c.kind == Ctx.Kind.NONE) {
                    // a deadline always resolves its step: what its type left unresolved fails
                    c.kind = Ctx.Kind.FAIL;
                }
                settle(r, seq, c, StepReason.DEADLINE_PASSED);
            } finally {
                lives.exit(r);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void deadlineRaw(final StepType type, final Ctx c) {
        type.deadline(c);
    }

    /** A chunk loaded: its records' passed deadlines and the still-there check, at the next tick. */
    public void chunkLoaded(final ServerLevel level, final ChunkPos pos) {
        for (final Rec r : file().inChunk(level.dimension(), pos)) recheck.put(r.identity().asKey(), r.identity());
    }

    /** An entity joined a level (entities load after their chunk): its record's passed deadlines, at the next tick. */
    public void entityJoined(final Entity entity) {
        file().of(entity.getUUID()).ifPresent(r -> {
            recheck.put(r.identity().asKey(), r.identity());
            places.sync(r);
        });
    }

    /** A chunk unloaded: a held zone touching it stops being watched, and is compared and watched again when all of it is back. */
    public void chunkUnloaded(final ServerLevel level, final ChunkPos pos) {
        for (final Rec r : file().inChunk(level.dimension(), pos)) {
            // asked what it gives, but it stands: unloading removes its block entity too, and that is no going
            if (!wentAlong(r)) r.carried = null;
            if (r.released || r.expected == null) continue;
            // 0.9.0: at the first of its chunks a live session's mechanic is told, and its state written
            lives.unloading(r);
            zones.unloaded(r);
        }
    }

    /** Whether a stint is under way on the block there: a record, and not one a reset released. */
    public boolean underWay(final ServerLevel level, final BlockPos pos) {
        return file().at(level.dimension(), pos).filter(r -> !r.released).isPresent();
    }

    // ---- 0.14.0: a workpiece lifted off with its stint, and put down again -------------------------------------------

    /** The piece the break event is being asked about for a lifting, so that Stint's own guard lets it go; null otherwise. */
    private dev.acemagex.stint.work.Workpiece.Entity lifting;

    public void lifting(final dev.acemagex.stint.work.Workpiece.Entity piece) {
        lifting = piece;
    }

    private Optional<Rec> inPlay(final ServerLevel level, final BlockPos pos) {
        return file().at(level.dimension(), pos).filter(r -> !r.released);
    }

    /**
     * Whether a stint can go with its piece: only what is in its steps and inputs does. Props, a live mechanic, a
     * choreography, a watch and a harvest under way belong to the place, and so does a begun step whose type cannot move its
     * state ({@link StepType#moved}).
     */
    private boolean carries(final Rec r) {
        if (!r.props.isEmpty() || r.live != null || r.playing != null || r.expected != null || r.finish != null || r.paying) return false;
        final SequenceFile seq = sequenceOf(r);
        // its file gone or changed: no step of it plays until it is reset, here or elsewhere
        if (seq == null) return true;
        for (int i = 0; i < r.steps.size(); i++) {
            final Rec.Step s = r.steps.get(i);
            if (s.state == StepState.PENDING && begun(s) && moved(r, i, seq.steps().get(i), net.minecraft.core.Vec3i.ZERO).isEmpty()) return false;
        }
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Optional<Object> moved(final Rec r, final int i, final StepDef d, final net.minecraft.core.Vec3i by) {
        try {
            return ((StepType) d.type()).moved(d.settings(), state(r, i, d), by);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: moving the state of step {} of {} threw: {}", d.id(), r.identity().asKey(), ex.toString());
            return Optional.empty();
        }
    }

    /** The target file a half-worked piece's stint began under, while nobody has taken it up again; empty for any other, or when that file is gone. */
    private Optional<TargetFile> workFile(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) return Optional.empty();
        return dev.acemagex.stint.work.Workpiece.at(level, pos).flatMap(this::workFile);
    }

    private Optional<TargetFile> workFile(final dev.acemagex.stint.work.Workpiece.Entity piece) {
        return piece.work().map(t -> ResourceLocation.tryParse(t.getString("file"))).flatMap(id -> data().target(id));
    }

    /** The target files of one data load that start from a workpiece. */
    private record Takers(StintData of, List<TargetFile> files) { }

    private volatile Takers takers = new Takers(null, List.of());

    /**
     * Whether some target file would take this workpiece (0.22.0): the one its stint began under, else any that is for it.
     * The files that start from a workpiece at all are found once for each data load, since a kind looks through every block.
     * Asked of the piece alone, never of the world: it is asked while a chunk is made ready to send.
     */
    public boolean takes(final dev.acemagex.stint.work.Workpiece.Entity piece) {
        return workFile(piece).isPresent() || takers().stream().anyMatch(tf -> Placed.fits(tf.pieces(), piece));
    }

    private List<TargetFile> takers() {
        final StintData now = data();
        Takers t = takers;
        if (t.of() != now) {
            t = new Takers(now, now.asked().stream().filter(Engine::forPieces).toList());
            takers = t;
        }
        return t.files();
    }

    /**
     * 0.24.0: what a right-click on this piece, with no stint on it, asks of the hand at every act that follows: of the step it
     * begins, or of the one its stint stands at. As texts for a client ({@link HandRule#sent}); empty for nothing, and when
     * files that ask as much of the piece differ in it.
     */
    public List<String> tool(final dev.acemagex.stint.work.Workpiece.Entity piece) {
        final Optional<TargetFile> own = workFile(piece);
        if (own.isPresent()) return tool(own.get(), piece.work().map(Engine::standsAt));
        final List<TargetFile> fit = takers().stream().filter(tf -> Placed.fits(tf.pieces(), piece)).toList();
        // which of equal files takes it, their kinds say from the world, which is not asked here
        return HandRule.agreed(fit.stream().filter(tf -> tf.pieces().asks() == fit.getFirst().pieces().asks()).map(tf -> tool(tf, Optional.empty())).toList());
    }

    private List<String> tool(final TargetFile tf, final Optional<String> at) {
        final SequenceFile seq = data().sequence(tf.sequence()).orElse(null);
        final int i = seq == null ? -1 : at.map(seq::index).orElse(0);
        return i >= 0 && seq.steps().get(i).type().handAtEveryAct() ? seq.steps().get(i).hand().sent() : List.of();
    }

    /** The first step of a saved record that is not done. */
    private static String standsAt(final CompoundTag work) {
        for (final net.minecraft.nbt.Tag t : work.getList("steps", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (((CompoundTag) t).getString("state").equals("pending")) return ((CompoundTag) t).getString("id");
        }
        return "";
    }

    private static boolean forPieces(final TargetFile tf) {
        try {
            return tf.spec().claimBlocks().stream().anyMatch(b -> dev.acemagex.stint.work.Workpiece.is(b.defaultBlockState()));
        } catch (final RuntimeException ex) {
            LOG.error("Stint: target file {} failed naming the blocks it starts from: {}", tf.id(), ex.toString());
            return false;
        }
    }

    /** Whether a record went with its piece: given back with it, and that piece stands there no more. */
    private boolean wentAlong(final Rec r) {
        return r.carried != null && r.carried.isRemoved();
    }

    /** Before a piece is set where none stands: a record left there this tick, its target gone, ends now and not on the new piece. */
    public void settleAt(final ServerLevel level, final BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        file().at(level.dimension(), pos).filter(r -> r.identity().id() instanceof TargetId.AtBlock).ifPresent(this::checkThere);
    }

    /** Whether somebody else is working on what stands there. */
    public boolean heldByOther(final ServerLevel level, final BlockPos pos, final ServerPlayer player) {
        return inPlay(level, pos).filter(r -> !sessions.holders(r).isEmpty() && !sessions.holds(player, r)).isPresent();
    }

    /** Whether the stint on a piece, if there is one, lets this player lift it: their own, or one nobody is at. */
    public boolean mayLift(final ServerLevel level, final BlockPos pos, final ServerPlayer player) {
        return inPlay(level, pos).filter(r -> !carries(r)).isEmpty() && !heldByOther(level, pos, player);
    }

    /** Whether Stint's guard lets a player break a piece in work: one being lifted, or one nobody is at that gives itself back. */
    boolean mayBreakPiece(final Rec r, final ServerLevel level, final BlockPos pos) {
        final dev.acemagex.stint.work.Workpiece.Entity e = dev.acemagex.stint.work.Workpiece.at(level, pos).orElse(null);
        return e != null && (e == lifting || sessions.holders(r).isEmpty() && carries(r) && e.liftable());
    }

    /** The stint under way on a piece that is going, as the item carries it; empty when there is none, or it cannot go along. */
    public Optional<CompoundTag> carry(final ServerLevel level, final dev.acemagex.stint.work.Workpiece.Entity piece) {
        final Rec r = inPlay(level, piece.getBlockPos()).filter(this::carries).orElse(null);
        if (r == null) return Optional.empty();
        final CompoundTag t = r.save(ops());
        // marked only once it is saved; and whatever breaks the piece may ask no guard, so the check is asked for here
        // the piece that stands there, should a copy of it be asked
        r.carried = dev.acemagex.stint.work.Workpiece.at(level, piece.getBlockPos()).orElse(piece);
        recheck.put(r.identity().asKey(), r.identity());
        return Optional.of(t);
    }

    /** A piece was lifted off: its record ends in the same tick. {@code player} is null when nobody lifted it. */
    public void lifted(final ServerLevel level, final BlockPos pos, final ServerPlayer player) {
        file().at(level.dimension(), pos).ifPresent(r -> end(r, StintEndReason.TARGET_GONE, Optional.empty(), Optional.ofNullable(player)));
    }

    /**
     * A touch on a piece that was put down with its stint: the record again, on the new place, and taken up as any other.
     * Empty when the piece has none, or its target file is gone: nothing could go on, so what it had drawn is dropped and a
     * new stint may begin. Another target file than the one it began under does not get it.
     */
    private Optional<StintStart> goOn(final ServerPlayer player, final TargetFile tf, final Target target) {
        if (!(target.identity().id() instanceof TargetId.AtBlock)) return Optional.empty();
        final dev.acemagex.stint.work.Workpiece.Entity e = dev.acemagex.stint.work.Workpiece.whole(player.serverLevel(), target.members()).orElse(null);
        final CompoundTag t = e == null ? null : e.work().orElse(null);
        if (t == null) return Optional.empty();
        final ResourceLocation file = ResourceLocation.tryParse(t.getString("file"));
        final boolean gone = file == null || data().target(file).isEmpty();
        if (!gone && !tf.id().equals(file)) return Optional.of(new StintStart.NotThis());
        final Rec r;
        final net.minecraft.core.Vec3i by;
        try {
            final Target was = Target.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t.get("target")).getOrThrow();
            by = ((TargetId.AtBlock) target.identity().id()).pos().subtract(((TargetId.AtBlock) was.identity().id()).pos());
            t.put("target", Target.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, target).getOrThrow());
            r = Rec.load(t, ops());
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the stint on a half-worked piece at {} did not read: {}", target.identity().asKey(), ex.toString());
            return Optional.of(new StintStart.Refused(Component.translatable("stint.piece.unreadable")));
        }
        if (gone) {
            LOG.warn("Stint: the stint on a half-worked piece at {} began under {}, which is gone: it is dropped", target.identity().asKey(), file);
            dropInputs(r);
            e.takenUp();
            return Optional.empty();
        }
        // with its sequence gone or changed nothing can be moved; it goes on all the same, as only a record can be reset
        final SequenceFile seq = sequenceOf(r);
        for (int i = 0; seq != null && i < r.steps.size(); i++) {
            if (r.steps.get(i).data == null) continue;
            final int at = i;
            moved(r, i, seq.steps().get(i), by).ifPresent(v -> setState(r, at, seq.steps().get(at), v));
        }
        file().put(r);
        places.sync(r);
        for (final Rec.Step s : r.steps) {
            if (s.state == StepState.PENDING && s.deadline.isPresent()) deadlines.add(new Due(s.deadline.getAsLong(), r.identity(), s.id));
        }
        r.clock.ifPresent(at -> deadlines.add(new Due(at, r.identity(), CLOCK)));
        e.takenUp();
        return Optional.of(takeUp(player, r));
    }

    /** The records whose members may have been broken, checked now: each tick, and before the server stops. */
    public void recheckAll() {
        if (recheck.isEmpty()) return;
        final List<TargetIdentity> ids = new ArrayList<>(recheck.values());
        recheck.clear();
        for (final TargetIdentity k : ids) file().get(k).ifPresent(this::checkThere);
    }

    /** A member may have been broken: check the record at the end of the tick. */
    public void recheckAt(final ServerLevel level, final BlockPos pos) {
        file().at(level.dimension(), pos).ifPresent(r -> recheck.put(r.identity().asKey(), r.identity()));
    }

    StillThere stillThere(final Rec r) {
        final Optional<TargetSpec> spec = spec(r);
        if (spec.isEmpty()) return StillThere.UNKNOWN;
        // 0.7.0: its identity block was carved away by its own step: the other members answer (each loaded and standing)
        if (r.finish == null && r.carvedIdentity && r.identity().id() instanceof TargetId.AtBlock) {
            final Optional<ServerLevel> level = level(r);
            if (level.isEmpty()) return StillThere.UNKNOWN;
            final BlockPos id = ((TargetId.AtBlock) r.identity().id()).pos();
            for (final BlockPos m : r.target.members()) {
                if (m.equals(id)) continue;
                if (!level.get().isLoaded(m)) return StillThere.UNKNOWN;
                if (level.get().getBlockState(m).isAir()) return StillThere.GONE;
            }
            return StillThere.THERE;
        }
        // 0.11.0: a finish's target is what it has left
        final Target asked = r.finish == null ? r.target : harvestTarget(r);
        if (asked == null) return StillThere.GONE;
        try {
            return spec.get().stillThere(new TargetQuery(server, asked));
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the still-there check of {} threw: {}", r.identity().asKey(), ex.toString());
            return StillThere.UNKNOWN;
        }
    }

    private void checkThere(final Rec r) {
        if (!finishes.settle(r)) return;
        if (wentAlong(r)) {
            end(r, StintEndReason.TARGET_GONE, Optional.empty(), Optional.empty());
            return;
        }
        // asked for, but it stands
        r.carried = null;
        final boolean zoneInPlay = !r.released && r.identity().id() instanceof TargetId.Zone;
        if (!zoneInPlay && stillThere(r) == StillThere.GONE) {
            end(r, StintEndReason.TARGET_GONE, Optional.empty(), Optional.empty());
            return;
        }
        resolveDue(r);
    }

    // ---- completing and ending -------------------------------------------------------------------------------------

    /**
     * The last required step resolved. The harvest needs a player in the target's dimension (Heddle's
     * {@code HarvestContext}); with none, the record waits, complete, for the next touch. A sequence's {@code finish}
     * answers in its place, over the ticks to come (0.11.0, {@link Finishes}).
     */
    void complete(final Rec r, final Optional<ServerPlayer> player) {
        if (!alive(r)) return;
        useWorkpieces(r);
        if (finishes.complete(r, player)) return;
        completeNow(r, player);
    }

    /** 0.14.0: a stint that completed or failed on a workpiece used it up: neither its harvest nor a break gives back what it was placed from. */
    private void useWorkpieces(final Rec r) {
        if (!(r.identity().id() instanceof TargetId.AtBlock)) return;
        level(r).ifPresent(l -> dev.acemagex.stint.work.Workpiece.use(l, r.target.members().stream().filter(l::isLoaded).toList()));
    }

    /** Whether a player may harvest in a level: there, and neither in creative (whose breaks drop nothing) nor a spectator. */
    static boolean mayHarvest(final ServerPlayer p, final ServerLevel level) {
        return p.level() == level && !p.isCreative() && !p.isSpectator();
    }

    /** The whole target harvested, paid and ended at once; never from inside its own paying (0.14.0). */
    private void completeNow(final Rec r, final Optional<ServerPlayer> player) {
        if (r.paying) return;
        r.paying = true;
        r.payee = player.map(ServerPlayer::getUUID).orElse(null);
        try {
            pay(r, player);
        } finally {
            r.paying = false;
            r.payee = null;
        }
    }

    /**
     * 0.23.0: whether this player may take the target now because their stint on it pays with it: a sequence that harvests
     * nothing leaves the target to its own yield (a tree that falls), and that is asked for while the record still stands.
     */
    boolean mayTakeAsPay(final Rec r, final ServerPlayer p) {
        if (!r.paying || !p.getUUID().equals(r.payee)) return false;
        final SequenceFile seq = sequenceOf(r);
        return seq != null && !seq.harvest();
    }

    private void pay(final Rec r, final Optional<ServerPlayer> player) {
        final SequenceFile seq = sequenceOf(r);
        final Optional<ServerLevel> level = level(r);
        // the harvest needs the whole target loaded and a survival-like player there (a creative break drops nothing);
        // otherwise the record waits, every required step resolved, for the next touch (that state is in its steps)
        final boolean harvester = player.isPresent() && level.isPresent() && mayHarvest(player.get(), level.get());
        final boolean zone = r.identity().id() instanceof TargetId.Zone;
        if (seq == null || !harvester || (seq.harvest() && !zone && stillThere(r) != StillThere.THERE)) {
            file().setDirty();
            listener.changed(r);
            return;
        }
        final ServerPlayer p = player.get();
        // 0.19.0: read before the harvest takes the piece
        final Placed placed = placed(r, level.get());
        Harvest h = Harvest.NOTHING;
        final int play = r.plays;
        boolean whole = !seq.harvest();
        if (seq.harvest()) {
            final Optional<TargetSpec> spec = spec(r);
            if (spec.isPresent()) {
                try {
                    final Target ht = harvestTarget(r);
                    if (ht != null) {
                        h = spec.get().harvest(new HarvestContext(p, ht, HARVEST));
                        whole = h.refused() == 0;
                    }
                } catch (final RuntimeException ex) {
                    LOG.error("Stint: the harvest of {} threw: {}", r.identity().asKey(), ex.toString());
                }
            }
        }
        // 0.14.0: the results are made only of a target taken whole (what stands could be worked again), and of a stint that
        // nothing ended inside the harvest
        final List<BlockPos> remaining = r.identity().id() instanceof TargetId.AtBlock ? standing(r, level.get()) : List.of();
        // a member can go with its neighbour, as a tall workpiece's upper block does (B-197): refused, and yet nothing stands
        if (r.identity().id() instanceof TargetId.AtBlock && remaining.isEmpty()) whole = true;
        final boolean made = whole && alive(r) && !r.released && r.plays == play;
        final boolean allBack = !made && !seq.results().isEmpty();
        final RuleContext ctx = context(r, level.get(), player, placed).random(dev.acemagex.stint.record.Luck.of(r)).build();
        // off the record before anything of another mod's runs: a reset from inside it finds none to drop
        final List<Rec.Input> used = List.copyOf(r.inputs);
        r.inputs.clear();
        final Outputs.Builder ob = Outputs.builder();
        for (final ItemStack st : h.drops()) ob.item(st);
        for (final ResultDef rd : seq.results()) {
            final ItemStack st = new ItemStack(BuiltInRegistries.ITEM.get(rd.item()), rd.count());
            if (rd.name().isPresent()) ob.item(rd.name().get(), st);
            else ob.item(st);
        }
        // 0.31.0: what lies on a tracing table is worked on where it lies: outcomes change a copy of it, or a result of its name takes its place
        final Optional<TracingTableEntity> table = table(r, level.get());
        final ItemStack lay = table.map(TracingTableEntity::held).orElse(ItemStack.EMPTY);
        final boolean remade = seq.results().stream().anyMatch(rd -> rd.name().filter(ON_TABLE::equals).isPresent());
        if (table.isPresent() && !remade) ob.item(ON_TABLE, lay.copy());
        final Outputs outputs = ob.build();
        r.unpaid = false;
        // a craft that made nothing runs none: its inputs go back, so an outcome that acts on the world could be had for free
        for (final YieldDef y : allBack ? List.<YieldDef>of() : seq.yields()) {
            final RuleContext.Builder b = ctx.toBuilder();
            final double s = weighted(r, seq, y.score());
            if (!Double.isNaN(s)) b.score(s);
            try {
                y.run().apply(b.build(), outputs);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a yield outcome of {} threw: {}", r.identity().asKey(), ex.toString());
            }
            if (r.unpaid && !seq.harvest()) break;
        }
        final boolean unpaid = r.unpaid && !seq.harvest();
        // 0.23.0: as with nobody there to harvest, the record waits, every required step resolved, for the next touch
        if (unpaid && alive(r) && !r.released && r.plays == play) {
            r.inputs.addAll(used);
            file().setDirty();
            listener.changed(r);
            return;
        }
        // an outcome that said so and ended the stint in one go: nothing is made of it, and all that was put in goes back
        final boolean gives = made && !unpaid;
        if (gives && !seq.results().isEmpty()) {
            final List<ItemStack> spent = new ArrayList<>(placed.spent());
            used.stream().filter(in -> in.returns() == InputReturn.NEVER).map(Rec.Input::stack).forEach(spent::add);
            if (remade && !lay.isEmpty()) spent.add(lay.copy());
            try {
                MadeEvent.post(seq.id(), spent, List.of(), outputs, ctx);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a listener of what {} made threw: {}", r.identity().asKey(), ex.toString());
            }
        }
        final List<ItemStack> give = new ArrayList<>(outputs.items().subList(0, h.drops().size()));
        if (gives) {
            for (final ItemStack st : outputs.items().subList(h.drops().size(), outputs.items().size())) give.addAll(stacks(st));
            for (final String n : outputs.names()) {
                final ItemStack st = outputs.item(n).orElse(ItemStack.EMPTY);
                if (table.isPresent() && n.equals(ON_TABLE)) TracingTables.done(table.get(), lay, r.file, seq, st.split(1));
                give.addAll(stacks(st));
            }
        } else if (allBack) {
            LOG.warn("Stint: {} was not taken whole, or was ended meanwhile, so {} gives no result, and its inputs go back", r.identity().asKey(), seq.id());
        }
        for (final Rec.Input in : used) if (allBack || unpaid || in.returns() == InputReturn.ON_COMPLETE) give.add(in.stack().copy());
        for (final ItemStack st : give) giveTo(p, st);
        if (h.experience() > 0) ExperienceOrb.award(p.serverLevel(), p.position(), h.experience());
        if (seq.handOff().isPresent()) for (final Target t : h.handedOff()) handOff(level.get(), t, seq.handOff().get());
        else if (!h.handedOff().isEmpty()) LOG.warn("Stint: the harvest of {} handed off {} target(s), and its sequence names no hand_off: not recorded", r.identity().asKey(), h.handedOff().size());
        // the harvest was given the live members only (harvestTarget), so every refusal is a real one
        final boolean partly = h.refused() > 0;
        // reset and begun again from inside a listener: the new stint is not this one's to end
        if (r.plays != play) return;
        end(r, StintEndReason.COMPLETED, Optional.empty(), player);
        if (partly) {
            // members the harvest could not take keep a released record with the same numbers: never a new fill or draw
            if (!(r.identity().id() instanceof TargetId.AtBlock)) {
                LOG.warn("Stint: the harvest of {} refused {} member(s); only a blob's members keep a record", r.identity().asKey(), h.refused());
            } else if (remaining.isEmpty()) {
                // as a tall workpiece's upper block, gone with its lower (B-197)
                LOG.debug("Stint: the harvest of {} refused {} member(s), and none is left to keep a record", r.identity().asKey(), h.refused());
            } else {
                keepReleased(r, level.get(), remaining, true);
            }
        }
    }

    /** The members a harvest left: air, or only the fluid a harvested waterlogged member leaves, is not a member left. */
    private static List<BlockPos> standing(final Rec r, final ServerLevel level) {
        final List<BlockPos> out = new ArrayList<>();
        for (final BlockPos m : r.liveMembers()) {
            if (!level.isLoaded(m)) continue;
            final net.minecraft.world.level.block.state.BlockState st = level.getBlockState(m);
            if (!st.isAir() && !(st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) out.add(m);
        }
        return out;
    }

    /** The inputs to be returned at completion, given; the rest are spent. */
    void giveInputs(final Rec r, final ServerPlayer p) {
        final List<ItemStack> give = new ArrayList<>();
        for (final Rec.Input in : r.inputs) if (in.returns() == InputReturn.ON_COMPLETE) give.add(in.stack().copy());
        r.inputs.clear();
        for (final ItemStack st : give) giveTo(p, st);
    }

    /** Members left of an ended stint keep a released record with its numbers: never a new fill or draw. {@code refused}: a harvest could not take them. */
    void keepReleased(final Rec r, final ServerLevel level, final List<BlockPos> remaining, final boolean refused) {
        // the record was removed before its event, so a handler may have begun a new stint on these members
        if (remaining.stream().anyMatch(m -> file().at(level.dimension(), m).isPresent())) {
            LOG.warn("Stint: {} left {} member(s), and a stint begun on them during its end keeps them", r.identity().asKey(), remaining.size());
            return;
        }
        if (refused) LOG.warn("Stint: the harvest of {} left {} member(s); they keep a released record", r.identity().asKey(), remaining.size());
        else LOG.info("Stint: {} reset halfway through its finish: the {} member(s) that stand keep a released record", r.identity().asKey(), remaining.size());
        // a target of the members left, its identity their lowest (Heddle's rule: the first member is the identity)
        final Target rest = new Target(TargetIdentity.of(r.identity().kind(), r.identity().dimension().orElseThrow(), new TargetId.AtBlock(remaining.get(0))),
                remaining, r.target.data());
        final Rec left = new Rec(rest, r.file, now());
        left.released = true;
        left.numbers.putAll(r.numbers);
        file().put(left);
        places.sync(left);
        listener.changed(left);
    }

    /** 0.11.0: a block gone from a released record made while it was breaking: the rest keep one without it. */
    void releasedWithout(final ServerLevel level, final BlockPos m) {
        final Optional<Rec> of = file().at(level.dimension(), m).filter(x -> x.released && x.identity().id() instanceof TargetId.AtBlock);
        if (of.isEmpty()) return;
        final List<BlockPos> rest = of.get().liveMembers().stream().filter(x -> !x.equals(m)).toList();
        prune(of.get());
        if (!rest.isEmpty()) keepReleased(of.get(), level, rest, false);
    }

    /**
     * The weighted mean of the named steps' scores; not a number when there is none. A step with no score counts 0, but
     * one passed without a score (0.8.0) is left out, weight and all; and once the sequence's clock ran out, each step it
     * costs counts 0 with its weight, whatever it scored.
     */
    static double weighted(final Rec r, final SequenceFile seq, final Map<String, Double> weights) {
        if (weights.isEmpty()) return Double.NaN;
        final Set<String> zero = r.clockOut ? seq.clock().map(dev.acemagex.stint.data.Defs.ClockDef::zero).orElse(Set.of()) : Set.of();
        double sum = 0;
        double total = 0;
        for (final Map.Entry<String, Double> w : weights.entrySet()) {
            for (final Rec.Step s : r.steps) {
                if (s.id.equals(w.getKey())) {
                    final boolean costs = zero.contains(s.id);
                    if (!costs && s.state == StepState.PASSED && s.score.isEmpty()) continue;
                    sum += costs ? 0 : w.getValue() * s.score.orElse(0);
                    total += w.getValue();
                }
            }
        }
        return total > 0 ? sum / total : Double.NaN;
    }

    /** A result as stacks a slot may hold (three swords are three). */
    private static List<ItemStack> stacks(final ItemStack result) {
        final ItemStack left = result.copy();
        final List<ItemStack> out = new ArrayList<>();
        while (!left.isEmpty()) out.add(left.split(left.getMaxStackSize()));
        return out;
    }

    public static void giveTo(final ServerPlayer p, final ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!p.getInventory().add(stack) && !stack.isEmpty()) {
            final ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack);
            e.setNoPickUpDelay();
            p.level().addFreshEntity(e);
        }
    }

    /** Ends a record for good: its watch stopped, its sessions ended, removed from the file, the event posted, watchers told. */
    public void end(final Rec r, final StintEndReason reason, final Optional<Component> detail, final Optional<ServerPlayer> player) {
        if (!alive(r)) return;
        // 0.9.0: a live session's mechanic is told first, the record and its watch still standing; never twice
        if (!lives.ending(r, reason, detail, player)) return;
        if (reason == StintEndReason.FAILED) {
            failures++;
            useWorkpieces(r);
            lastFailure = Component.translatable("stint.failed", detail.orElse(Component.translatable("stint.failed.no_detail")));
        }
        // 0.19.0: read before a listener of the event can take the piece
        final Placed placed = reason == StintEndReason.FAILED ? level(r).map(l -> placed(r, l)).orElse(Placed.NONE) : Placed.NONE;
        final RecordView last = view(r);
        LOG.info("Stint: {} ended {}{}", r.identity().asKey(), reason, detail.map(d -> ": " + d.getString()).orElse(""));
        zones.stop(r);
        lives.forget(r);
        final Set<ServerPlayer> holders = sessions.online(r);
        sessions.release(r);
        final String key = r.identity().asKey();
        deadlines.removeIf(d -> d.key().equals(key));
        waiting.removeIf(d -> d.key().equals(key));
        ending.keySet().removeIf(k -> k.startsWith(key + " "));
        if ((reason == StintEndReason.RESET_BY_COMMAND || reason == StintEndReason.TARGET_GONE) && !r.inputs.isEmpty() && !wentAlong(r)) dropInputs(r);
        // the record changes first, then the event (sketch 4.10: after the record changes, before the change is sent)
        // 0.11.0: one reset halfway through its finish is no longer the target it was: what stands gets a record of its own
        final List<BlockPos> standing = reason == StintEndReason.RESET_BY_COMMAND && r.finish != null ? r.liveMembers() : List.of();
        final boolean reset = reason == StintEndReason.RESET_BY_COMMAND && r.finish == null;
        if (reset) {
            r.released = true;
            r.sequence = null;
            r.steps.clear();
            r.inputs.clear();
            r.props.clear();
            r.live = null;
            r.playing = null;
            r.clock = OptionalLong.empty();
            r.clockOut = false;
            r.expected = null;
            file().put(r);
            places.sync(r);
        } else {
            file().remove(r);
            places.stop(r);
        }
        post.accept(new StintEndedEvent(last, player, reason, detail));
        if (!standing.isEmpty()) level(r).ifPresent(l -> keepReleased(r, l, standing, false));
        if (reset) {
            listener.changed(r);
        } else if (file().get(r.identity()).isEmpty()) {
            listener.ended(r);
        }
        // else a handler began a new stint on the target during the event: its own summary replaces this one's

        // 0.7.0: what a failed stint leaves (remains), after the event, so a listener still sees the target in place
        if (reason == StintEndReason.FAILED) {
            try {
                leaveRemains(r, player, placed);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: the remains of {} threw: {}", r.identity().asKey(), ex.toString(), ex);
            }
        }

        if (reason == StintEndReason.FAILED) {
            final Component why = Component.translatable("stint.failed", detail.orElse(Component.translatable("stint.failed.no_detail")));
            for (final ServerPlayer h : holders) h.displayClientMessage(why, true);
            player.filter(p -> !holders.contains(p)).ifPresent(p -> p.displayClientMessage(why, true));
        }
    }

    /**
     * 0.7.0 (docs/data-formats-carving-and-patterns.md): a failed stint's remains. The sequence's stacks, after its outcomes ran
     * over them, go to the player whose act failed it (what does not fit at their feet) or, with no player, are dropped
     * at the target; then the target is consumed when the sequence says so (members destroyed with no drops, an entity
     * discarded; never a zone, refused at load).
     */
    private void leaveRemains(final Rec r, final Optional<ServerPlayer> player, final Placed placed) {
        final SequenceFile seq = sequenceOf(r);
        if (seq == null || seq.remains().isEmpty()) return;
        final dev.acemagex.stint.data.Defs.RemainsDef rd = seq.remains().get();
        final Optional<ServerLevel> level = level(r);
        if (level.isEmpty()) {
            LOG.warn("Stint: {} failed with its target's level gone: its remains are not left", r.identity().asKey());
            return;
        }
        final List<ItemStack> stacks = new ArrayList<>();
        for (final dev.acemagex.stint.data.Defs.RemainsItem it : rd.items()) {
            final Optional<net.minecraft.world.item.Item> item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(it.item());
            if (item.isEmpty()) {
                LOG.warn("Stint: {}'s remains name {}, which is no item: left out", r.identity().asKey(), it.item());
                continue;
            }
            stacks.add(new ItemStack(item.get(), it.count()));
        }
        final Outputs outputs = Outputs.ofItems(stacks);
        for (final YieldDef y : rd.run()) {
            final RuleContext.Builder b = context(r, level.get(), player, placed).random(dev.acemagex.stint.record.Luck.of(r));
            final double s = weighted(r, seq, y.score());
            if (!Double.isNaN(s)) b.score(s);
            try {
                y.run().apply(b.build(), outputs);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a remains outcome of {} threw: {}", r.identity().asKey(), ex.toString());
            }
        }
        final Vec3 at = targetPosition(r, level.get());
        final Optional<ServerPlayer> taker = player.filter(p -> p.level() == level.get() && p.isAlive());
        for (final ItemStack st : outputs.items()) {
            if (st.isEmpty()) continue;
            if (taker.isPresent()) {
                giveTo(taker.get(), st.copy());
            } else if (at != null && level.get().isLoaded(BlockPos.containing(at))) {
                final ItemEntity e = new ItemEntity(level.get(), at.x, at.y, at.z, st.copy());
                level.get().addFreshEntity(e);
            } else {
                LOG.warn("Stint: {}'s remains could not be left: no player and its target not loaded", r.identity().asKey());
            }
        }
        if (TEST_REMAINS) LOG.info("Stint: {} left remains: {} stack(s){}", r.identity().asKey(), outputs.items().size(), rd.consume() ? ", consumed" : "");
        if (!rd.consume()) return;
        // a handler of the failed event began a new stint on the target: it keeps it (the analyst's check, 8)
        if (file().get(r.identity()).isPresent()) {
            LOG.info("Stint: {} began again during its failed end: its target is not consumed", r.identity().asKey());
            return;
        }
        switch (r.identity().id()) {
            case TargetId.OfEntity e -> HeddleApi.targets().entity(server, e.uuid()).ifPresent(Entity::discard);
            case TargetId.Zone z -> LOG.warn("Stint: {} would consume a zone: refused (a zone's blocks are a player's)", r.identity().asKey());
            case TargetId.AtBlock b -> {
                for (final BlockPos m : r.target.members()) {
                    if (r.carvedIdentity && b.pos().equals(m)) continue;
                    if (level.get().isLoaded(m)) level.get().destroyBlock(m, false);
                }
            }
        }
    }

    /**
     * 0.7.0: members a step took away (a carving's chipped blocks) leave the record's target, so its still-there check
     * and its harvest see only what is left; the identity stays. The last member is never dropped.
     */
    void dropMembers(final Rec r, final java.util.Collection<BlockPos> gone) {
        final List<BlockPos> keep = new ArrayList<>();
        final BlockPos identity = r.identity().id() instanceof TargetId.AtBlock b ? b.pos() : null;
        boolean flagged = false;
        for (final BlockPos m : r.target.members()) {
            // a blob's first member is its identity (Heddle's rule), so it stays listed; the record notes that a step
            // took it (Rec.carvedIdentity, saved), and nothing else counts the place: the index, the guard, the input claim,
            // the summary, the still-there check, the harvest (given the live members only), consume and a released copy
            if (m.equals(identity) && gone.contains(m)) {
                if (!r.carvedIdentity) {
                    r.carvedIdentity = true;
                    flagged = true;
                }
                keep.add(m);
            } else if (!gone.contains(m)) {
                keep.add(m);
            }
        }
        if (keep.size() == r.target.members().size()) {
            if (flagged) {
                // the identity alone was carved: the index and the input claim both leave its place out now
                file().reindex(r);
                places.sync(r);
            }
            return;
        }
        if (keep.isEmpty()) {
            LOG.warn("Stint: a step of {} asked to drop every member of its target: refused", r.identity().asKey());
            return;
        }
        r.target = new Target(r.target.identity(), keep, r.target.data());
        // the member index too, so a carved-away place is no member (the guard, touches and at() all read it)
        file().reindex(r);
        places.sync(r);
    }

    /**
     * What the harvest is given: the target, or, when its identity block was carved away, a target of the live members
     * alone (its identity their first, Heddle's rule), so the harvest never takes a block standing in that place and
     * never counts it as refused; null when no live member is left (nothing is harvested).
     */
    static Target harvestTarget(final Rec r) {
        if (!r.carvedIdentity && r.finish == null) return r.target;
        final List<BlockPos> live = r.liveMembers();
        // nothing of the target is left standing: nothing to harvest (null: the harvest is skipped)
        if (live.isEmpty()) return null;
        return new Target(TargetIdentity.of(r.identity().kind(), r.identity().dimension().orElseThrow(), new TargetId.AtBlock(live.get(0))), live, r.target.data());
    }

    /** Logs each remains left, for the test rows (under the test switch). */
    private static final boolean TEST_REMAINS = Boolean.getBoolean("stint.test");

    /** Where a target is, for something dropped there: a block's centre top, a zone's corner, an entity's position; null when unknown. */
    private Vec3 targetPosition(final Rec r, final ServerLevel level) {
        return switch (r.identity().id()) {
            case TargetId.AtBlock b -> Vec3.atBottomCenterOf(b.pos()).add(0, 1, 0);
            case TargetId.Zone z -> Vec3.atBottomCenterOf(z.corner()).add(0, 1, 0);
            case TargetId.OfEntity e -> HeddleApi.targets().entity(server, e.uuid()).map(Entity::position).orElse(null);
        };
    }

    /**
     * Inputs a record held when it was reset or its target went: dropped as items at the target (lost if none of it is
     * loaded). 0.11.0: at its identity's place, or, with that chunk away, at the first of its places that is loaded.
     */
    private void dropInputs(final Rec r) {
        final Optional<ServerLevel> level = level(r);
        final BlockPos at = switch (r.identity().id()) {
            case TargetId.AtBlock b -> level.isEmpty() || level.get().isLoaded(b.pos()) ? b.pos()
                    : r.target.members().stream().filter(level.get()::isLoaded).findFirst().orElse(b.pos());
            case TargetId.Zone z -> z.corner();
            case TargetId.OfEntity e -> HeddleApi.targets().entity(server, e.uuid()).map(Entity::blockPosition).orElse(null);
        };
        if (level.isPresent() && at != null && level.get().isLoaded(at)) {
            for (final Rec.Input in : r.inputs) {
                final ItemEntity e = new ItemEntity(level.get(), at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, in.stack().copy());
                level.get().addFreshEntity(e);
            }
        } else {
            LOG.warn("Stint: {} ended with {} input stack(s) and its target not loaded: they are lost", r.identity().asKey(), r.inputs.size());
        }
        r.inputs.clear();
    }

    // ---- what a context does ---------------------------------------------------------------------------------------

    /** A rule context over the record as it stands: the level, the player as actor with their main-hand stack as the item, the target with drawn and live numbers. */
    RuleContext.Builder context(final Rec r, final ServerLevel level, final Optional<ServerPlayer> player) {
        return context(r, level, player, placed(r, level));
    }

    /** 0.19.0: what the target's workpieces were placed from, read now. */
    private static Placed placed(final Rec r, final ServerLevel level) {
        return r.identity().id() instanceof TargetId.AtBlock ? Placed.of(level, r.liveMembers()) : Placed.NONE;
    }

    /** 0.31.0: what lies on a tracing table, by the name rules and outcomes know it by: the slot's. */
    private static final String ON_TABLE = "workpiece";

    /** The tracing table a record is on, with a piece on it. */
    private static Optional<TracingTableEntity> table(final Rec r, final ServerLevel level) {
        return r.identity().id() instanceof TargetId.AtBlock at && level.isLoaded(at.pos()) ? TracingTables.at(level, at.pos()) : Optional.empty();
    }

    private static RuleContext.Builder named(final RuleContext.Builder b, final Placed placed) {
        placed.first().ifPresent(s -> b.itemSubject(Workpieces.PLACED_FROM, s));
        return b;
    }

    /** The same, with what the workpieces were placed from as it was read before they went. */
    RuleContext.Builder context(final Rec r, final ServerLevel level, final Optional<ServerPlayer> player, final Placed placed) {
        final Map<String, Double> numbers = new HashMap<>(spec(r).map(s -> s.numbers(new TargetQuery(server, r.target))).orElse(Map.of()));
        final Optional<TracingTableEntity> table = table(r, level);
        table.ifPresent(t -> numbers.put("side", (double) t.side()));
        numbers.putAll(r.numbers);
        final RuleContext.Builder b = named(RuleContext.of(level).target(TargetView.of(r.identity(), numbers)), placed);
        table.ifPresent(t -> b.itemSubject(ON_TABLE, t.held()));
        player.ifPresent(p -> b.actor(p).item(p.getMainHandItem()));
        // 0.14.0: what was drawn, by its input's name; of several stacks the first
        final Set<String> named = new java.util.HashSet<>();
        for (final Rec.Input in : r.inputs) if (in.name().isPresent() && named.add(in.name().get())) b.itemSubject(in.name().get(), in.stack());
        return b;
    }

    Object state(final Rec r, final int i, final StepDef d) {
        final Rec.Step s = r.steps.get(i);
        if (s.value != null) return s.value;
        if (s.data == null) {
            s.value = d.type().state().initial();
            return s.value;
        }
        s.value = decode(d.type().state(), s.data);
        return s.value;
    }

    static <T> T decode(final StepFormat<T> f, final CompoundTag data) {
        int format = data.getInt("format");
        if (format > f.format()) throw new IllegalStateException("a step state of format " + format + " (this version reads " + f.format() + ")");
        Dynamic<?> value = new Dynamic<>(NbtOps.INSTANCE, data.get("value") == null ? new CompoundTag() : data.get("value"));
        while (format < f.format()) {
            final java.util.function.UnaryOperator<Dynamic<?>> m = f.migration(format);
            if (m == null) throw new IllegalStateException("no migration of a step state from format " + format);
            value = m.apply(value);
            format++;
        }
        return f.codec().parse(value).getOrThrow(IllegalStateException::new);
    }

    @SuppressWarnings("unchecked")
    void setState(final Rec r, final int i, final StepDef d, final Object next) {
        final Rec.Step s = r.steps.get(i);
        final StepFormat<Object> f = (StepFormat<Object>) d.type().state();
        final CompoundTag t = new CompoundTag();
        t.putInt("format", f.format());
        final Tag v = f.codec().encodeStart(NbtOps.INSTANCE, next).getOrThrow(IllegalStateException::new);
        t.put("value", v);
        s.data = t;
        s.value = next;
        file().setDirty();
    }

    int inputsWanted(final Rec r, final StepDef d, final ServerLevel level, final Optional<ServerPlayer> player) {
        return d.input().isEmpty() || player.isEmpty() ? 0 : inputsWanted(r, d, d.input().get(), level, player);
    }

    private int inputsWanted(final Rec r, final StepDef d, final InputDef in, final ServerLevel level, final Optional<ServerPlayer> player) {
        try {
            final double v = in.count().value(context(r, level, player).build());
            return Double.isFinite(v) ? Math.max(0, (int) Math.round(v)) : 0;
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the input count of step {} threw: {}", d.id(), ex.toString());
            return 0;
        }
    }

    static boolean matches(final InputDef in, final ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (in.tag().isPresent()) return stack.is(in.tag().get());
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(in.item().orElseThrow());
    }

    /** 0.21.0: a player's stacks in the order a step draws from them, the held one first. */
    private static List<ItemStack> stacks(final ServerPlayer p) {
        return Inputs.heldFirst(p.getInventory().items, p.getInventory().selected, p.getInventory().offhand);
    }

    static int count(final ServerPlayer p, final InputDef in) {
        int n = 0;
        for (final ItemStack st : p.getInventory().items) if (matches(in, st)) n += st.getCount();
        for (final ItemStack st : p.getInventory().offhand) if (matches(in, st)) n += st.getCount();
        return n;
    }

    private List<ItemStack> take(final Rec r, final StepDef d, final ServerPlayer p, final int want) {
        final InputDef in = d.input().orElseThrow();
        final List<ItemStack> taken = new ArrayList<>();
        int left = want;
        for (final ItemStack st : stacks(p)) {
            if (left <= 0) break;
            if (!matches(in, st)) continue;
            final ItemStack split = st.split(Math.min(left, st.getCount()));
            left -= split.getCount();
            taken.add(split.copy());
            r.inputs.add(new Rec.Input(split, d.id(), in.returns(), in.name()));
        }
        p.getInventory().setChanged();
        file().setDirty();
        return taken;
    }

    DrawResult draw(final Rec r, final StepDef d, final Optional<ServerPlayer> player, final int count) {
        if (d.input().isEmpty() || player.isEmpty() || count <= 0) return new DrawResult.Lacking(0, count);
        final int have = count(player.get(), d.input().get());
        if (have < count) return new DrawResult.Lacking(have, count);
        return new DrawResult.Drawn(take(r, d, player.get(), count));
    }

    void choreograph(final Rec r, final ResourceLocation id, final int ticks, final CompoundTag params) {
        final int bytes = nbtBytes(params);
        if (bytes > dev.acemagex.stint.net.Summary.MAX_PARAMS) {
            LOG.error("Stint: a choreography {} on {} with {} bytes of params, past {}: refused", id, r.identity().asKey(), bytes, dev.acemagex.stint.net.Summary.MAX_PARAMS);
            return;
        }
        r.playing = new Rec.Playing(id, now(), Math.max(0, ticks), params.copy());
        playing.put(r.identity().asKey(), r.identity());
        file().setDirty();
        // 0.2.0: the record counts as changed, so its summary (the step that started the choreography, begun, with its
        // shown data) goes before the start message, whatever else the step changed
        listener.changed(r);
        listener.choreography(r, r.playing);
    }

    void handOff(final ServerLevel level, final Target target, final ResourceLocation file) {
        if (file().get(target.identity()).isPresent()) {
            LOG.warn("Stint: a hand-off to {} already has a record: kept as it is", target.identity().asKey());
            return;
        }
        final Rec r = new Rec(target, file, now());
        r.released = true;
        final Optional<TargetFile> tf = data().target(file);
        if (tf.isPresent()) {
            final Map<String, Double> live = tf.get().spec().numbers(new TargetQuery(server, target));
            for (final Map.Entry<String, dev.acemagex.heddle.api.Quantity> e : tf.get().numbers().entrySet()) {
                try {
                    r.numbers.put(e.getKey(), e.getValue().value(named(RuleContext.of(level).target(TargetView.of(target.identity(), live)), placed(r, level)).build()));
                } catch (final RuntimeException ex) {
                    r.numbers.put(e.getKey(), 0.0);
                }
            }
        }
        file().put(r);
        places.sync(r);
        listener.changed(r);
    }

    // ---- commands --------------------------------------------------------------------------------------------------

    /** Failed ends so far, so a begin can tell whether its own stint failed inside it. */
    private int failures;

    /** 0.9.0: a live record an operator may not reset or complete yet: its mechanic could not be told (its zone is not wholly loaded). Prune always may. */
    public boolean unreachable(final Rec r) {
        return lives.live(r) && !zones.watched(r);
    }

    /** {@code /stint prune}: removes a record outright, in any state; no end is posted (it is not one of the end reasons). */
    public void prune(final Rec r) {
        if (!alive(r)) return;
        if (lives.live(r)) LOG.warn("Stint: {} pruned: its live mechanic is not told, and its blocks stay as they are", r.identity().asKey());
        lives.forget(r);
        zones.stop(r);
        sessions.release(r);
        final String key = r.identity().asKey();
        deadlines.removeIf(d -> d.key().equals(key));
        waiting.removeIf(d -> d.key().equals(key));
        ending.keySet().removeIf(k -> k.startsWith(key + " "));
        file().remove(r);
        places.stop(r);
        listener.ended(r);
    }

    /** {@code /stint complete}: every pending step resolved by command (required ones scored 1, optional skipped). */
    public void completeByCommand(final Rec r, final Optional<ServerPlayer> player) {
        final SequenceFile seq = sequenceOf(r);
        if (seq == null || r.released) return;
        for (int i = 0; i < r.steps.size(); i++) {
            final Rec.Step s = r.steps.get(i);
            if (s.state != StepState.PENDING) continue;
            final boolean opt = seq.steps().get(i).optional();
            s.state = opt ? StepState.SKIPPED : StepState.PASSED;
            s.reason = Optional.of(opt ? StepReason.SKIPPED : StepReason.COMPLETED_BY_COMMAND);
            if (!opt) s.score = OptionalDouble.of(1);
        }
        stopClock(r);
        file().setDirty();
        // 0.11.0: at once, a finish under way included: what it has left is harvested together (nothing left: it ends here)
        useWorkpieces(r);
        if (finishes.settle(r)) completeNow(r, player);
    }
}
