package dev.acemagex.stint.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.LiveAct;
import dev.acemagex.stint.api.LiveBegin;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.stint.api.LiveEnd;
import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.Party;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.run.Engine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/**
 * {@code stint:test_live} (Stint 0.9.0, docs/api-sketch-live-sessions.md, 7.1), registered only under the test switch: a
 * toy live mechanic that plays every part of a live session on a small plot. It counts its ticks, places a block now and
 * then, adds up what its holders' acts give, and passes on a total or on a tick. What its hooks heard is kept in
 * {@link #LOG}, which the rows read ({@link LiveRows}). Internal: test only.
 */
public final class TestLive implements LiveMechanic<TestLive.Settings, TestLive.Counter, TestLive.Act, TestLive.View> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "test_live");
    public static final TestLive INSTANCE = new TestLive();

    /** What each record's hooks heard, by identity key, in order. */
    static final Map<String, List<String>> LOG = new ConcurrentHashMap<>();

    public record Settings(int party) { }

    /**
     * How a row begins it: the session's length (0: the data's), a block every {@code every} ticks, the total that passes,
     * the tick that passes (0: never), and what {@code begun} does besides: nothing, {@code replace} both layers of the
     * plot through the context, or {@code broke}, throw half way.
     */
    public record Begin(int length, int every, int goal, int tickGoal, String how) {
        static Begin of(final int length) {
            return new Begin(length, 20, 1000, 0, "");
        }
    }

    static final String REFUSED = "refused";

    /** Its state: mutable, kept by reference. */
    public static final class Counter {
        static final Codec<Counter> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("ticks").forGetter(c -> c.ticks),
                Codec.INT.fieldOf("total").forGetter(c -> c.total),
                Codec.INT.fieldOf("placed").forGetter(c -> c.placed),
                Codec.INT.fieldOf("every").forGetter(c -> c.every),
                Codec.INT.fieldOf("goal").forGetter(c -> c.goal),
                Codec.INT.fieldOf("tick_goal").forGetter(c -> c.tickGoal),
                Codec.STRING.listOf().fieldOf("order").forGetter(c -> c.order),
                // a state its codec refuses, for a row: a pad that says so
                Codec.STRING.validate(p -> p.equals(REFUSED) ? DataResult.error(() -> "a toy's state that does not encode") : DataResult.success(p))
                        .fieldOf("pad").forGetter(c -> c.pad)).apply(i, Counter::new));

        long ticks;
        int total;
        int placed;
        int every = 20;
        int goal = 1000;
        int tickGoal;
        final List<String> order;
        /** Weight for the save row. */
        String pad = "";
        /** When the stint ends, also change a block of the plot by hand (a disturbance inside the end). Never saved. */
        boolean rough;
        /** Pass as a holder leaves. Never saved. */
        boolean passOnLeaving;
        /** What a row does inside the next tick, and inside the deadline. Never saved. */
        java.util.function.Consumer<LiveContext<Settings, Counter, View>> nextTick;
        java.util.function.Consumer<LiveContext<Settings, Counter, View>> atDeadline;

        Counter() {
            this.order = new ArrayList<>();
        }

        private Counter(final long ticks, final int total, final int placed, final int every, final int goal, final int tickGoal, final List<String> order, final String pad) {
            this.ticks = ticks;
            this.total = total;
            this.placed = placed;
            this.every = every;
            this.goal = goal;
            this.tickGoal = tickGoal;
            this.order = new ArrayList<>(order);
            this.pad = pad;
        }
    }

    /** {@code n} added to the total (1 to 5). */
    public record Act(int n) { }

    public record View(long ticks, int total, int holders) { }

    private static final StepFormat<Counter> CHECKPOINT = StepFormat.of(Counter.CODEC, Counter::new);
    private static final StreamCodec<RegistryFriendlyByteBuf, Act> ACTS = ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(Act::new, Act::n);
    private static final StreamCodec<RegistryFriendlyByteBuf, View> CHANGES = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, View::ticks, ByteBufCodecs.VAR_INT, View::total, ByteBufCodecs.VAR_INT, View::holders, View::new);

    private TestLive() {
    }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        final JsonObject json = in.json();
        for (final String k : json.keySet()) if (!k.equals("party")) return DataResult.error(() -> "stint:test_live has no setting " + k);
        final int party = json.has("party") ? json.get("party").getAsInt() : 2;
        return party < 1 || party > 8 ? DataResult.error(() -> "a party is 1 to 8, not " + party) : DataResult.success(new Settings(party));
    }

    @Override
    public StepFormat<Counter> checkpoint() {
        return CHECKPOINT;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Act> acts() {
        return ACTS;
    }

    @Override
    public Class<Act> actType() {
        return Act.class;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, View> changes() {
        return CHANGES;
    }

    @Override
    public Party party(final Settings settings) {
        return Party.upTo(settings.party());
    }

    @Override
    public Class<?> beginArgs() {
        return Begin.class;
    }

    @Override
    public java.util.Optional<View> view(final LiveContext<Settings, Counter, View> ctx) {
        log(ctx, "asked for a view");
        return java.util.Optional.of(view(ctx, ctx.state()));
    }

    static void log(final LiveContext<?, ?, ?> ctx, final String what) {
        LOG.computeIfAbsent(ctx.record().identity().asKey(), k -> java.util.Collections.synchronizedList(new ArrayList<>())).add(what);
    }

    static TargetId.Zone zone(final LiveContext<?, ?, ?> ctx) {
        return (TargetId.Zone) ctx.record().identity().id();
    }

    private static View view(final LiveContext<Settings, Counter, View> ctx, final Counter c) {
        return new View(c.ticks, c.total, ctx.holders().size());
    }

    @Override
    public void begun(final LiveBegin<Settings, Counter, View> begin) {
        final LiveContext<Settings, Counter, View> ctx = begin.ctx();
        final Counter c = ctx.state();
        final Begin b = begin.args(Begin.class).orElse(Begin.of(0));
        log(ctx, "begun by " + ctx.player().map(ServerPlayer::getScoreboardName).orElse("nobody") + " ticks=" + c.ticks + (begin.args().isEmpty() ? " no args" : ""));
        if (ctx.player().map(p -> p.getOffhandItem().is(net.minecraft.world.item.Items.BARRIER)).orElse(false)) throw new IllegalStateException("a toy breaking for a barrier");
        c.every = b.every();
        c.goal = b.goal();
        c.tickGoal = b.tickGoal();
        if (b.length() > 0) ctx.setLength(b.length());
        final TargetId.Zone z = zone(ctx);
        ctx.place(z.corner(), Blocks.LAPIS_BLOCK.defaultBlockState());
        if (b.how().equals("broke")) throw new IllegalStateException("a toy breaking as it begins");
        if (b.how().equals("replace")) {
            // the ground first, so a plant still stands on a block it cannot stand on
            for (int y = 0; y < z.size().getY(); y++) {
                for (final BlockPos p : BlockPos.betweenClosed(z.corner().offset(0, y, 0), z.corner().offset(z.size().getX() - 1, y, z.size().getZ() - 1))) {
                    ctx.place(p.immutable(), y == 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    @Override
    public void tick(final LiveContext<Settings, Counter, View> ctx) {
        final Counter c = ctx.state();
        c.ticks++;
        if (c.ticks <= 2) log(ctx, "tick " + c.ticks + ", player=" + ctx.player().isPresent() + " last=" + (ctx.lastTick().isPresent() ? ctx.now() - ctx.lastTick().getAsLong() : "none"));
        if (c.ticks % c.every == 0) {
            final TargetId.Zone z = zone(ctx);
            c.placed++;
            final int i = c.placed % (z.size().getX() * z.size().getZ() - 1);
            ctx.place(z.corner().offset(i % z.size().getX(), 0, i / z.size().getX()), Blocks.COBBLESTONE.defaultBlockState());
            ctx.send(view(ctx, c));
        }
        if (c.nextTick != null) {
            final var what = c.nextTick;
            c.nextTick = null;
            what.accept(ctx);
        }
        if (c.tickGoal > 0 && c.ticks >= c.tickGoal) {
            log(ctx, "pass from a tick, player=" + ctx.player().isPresent());
            ctx.pass(1);
        }
    }

    @Override
    public void act(final LiveAct<Settings, Counter, Act, View> act) {
        final LiveContext<Settings, Counter, View> ctx = act.ctx();
        final int n = act.act().n();
        if (n < 1 || n > 5) {
            ctx.refuse(Component.literal("a toy's act is 1 to 5"));
            return;
        }
        final Counter c = ctx.state();
        c.total += n;
        c.order.add(ctx.player().map(ServerPlayer::getScoreboardName).orElse("world"));
        ctx.send(view(ctx, c));
        if (c.total >= c.goal) ctx.pass(1);
    }

    /** Anyone but a player with a barrier block in hand. */
    @Override
    public boolean mayJoin(final LiveContext<Settings, Counter, View> ctx) {
        return !ctx.player().orElseThrow().getMainHandItem().is(net.minecraft.world.item.Items.BARRIER);
    }

    @Override
    public void holders(final dev.acemagex.stint.api.LiveHolder<Settings, Counter, View> change) {
        final LiveContext<Settings, Counter, View> ctx = change.ctx();
        log(ctx, change.change() + " " + change.player().getScoreboardName() + change.why().map(w -> " " + w).orElse("") + " holders=" + ctx.holders().size());
        ctx.send(view(ctx, ctx.state()));
        if (ctx.state().passOnLeaving && change.change() == dev.acemagex.stint.api.HolderChange.LEFT) ctx.pass(1);
    }

    @Override
    public void loaded(final LiveContext<Settings, Counter, View> ctx) {
        log(ctx, "loaded ticks=" + ctx.state().ticks + " held=" + !ctx.holders().isEmpty());
    }

    @Override
    public void unloading(final LiveContext<Settings, Counter, View> ctx) {
        log(ctx, "unloading ticks=" + ctx.state().ticks);
        // refused: the chunk is already marked not loaded
        final TargetId.Zone z = zone(ctx);
        ctx.place(z.corner(), Blocks.DIAMOND_BLOCK.defaultBlockState());
    }

    @Override
    public void ended(final LiveEnd<Settings, Counter, View> end) {
        final LiveContext<Settings, Counter, View> ctx = end.ctx();
        final Engine en = dev.acemagex.stint.Stint.engine();
        final boolean alive = en.get(ctx.record().identity()).isPresent();
        log(ctx, "ended " + end.reason() + " alive=" + alive + " watched=" + ctx.loaded() + " ticks=" + ctx.state().ticks);
        final TargetId.Zone z = zone(ctx);
        ctx.place(far(z), Blocks.GOLD_BLOCK.defaultBlockState());
        // an undeclared change inside the end, and an end asked for again: neither may end the stint a second time
        if (ctx.state().rough) ctx.level().setBlock(z.corner().offset(1, 0, 0), Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        ctx.failStint(Component.literal("a toy asking to fail as it ends"));
    }

    @Override
    public void deadline(final LiveContext<Settings, Counter, View> ctx) {
        if (ctx.state().atDeadline != null) ctx.state().atDeadline.accept(ctx);
        LiveMechanic.super.deadline(ctx);
    }

    /** The plot's farthest position: in another chunk than its corner, on the rows' plots. */
    static BlockPos far(final TargetId.Zone z) {
        return z.corner().offset(z.size().getX() - 1, z.size().getY() - 1, z.size().getZ() - 1);
    }
}
