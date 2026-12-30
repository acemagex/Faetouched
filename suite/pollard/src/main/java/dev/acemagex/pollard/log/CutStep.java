package dev.acemagex.pollard.log;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Cutting;
import dev.acemagex.pollard.rules.Keys;
import dev.acemagex.pollard.rules.Split;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tool;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * {@code pollard:limb} and {@code pollard:buck}: a lying log's limbs are cut off, its stem is cut into lengths. A cut is made
 * while a button is held on its place, and may be let be and gone on with; once it is through, the wood comes apart there and
 * then. The step is done when there is nowhere left to cut. The server does nothing between the press and the end of a cut.
 * Where a file says into what, a hold with a wedge in the other hand splits the whole stem along its grain.
 */
public final class CutStep implements StepType<CutStep.Settings, Cutting, CutStep.Hold> {

    public static final ResourceLocation LIMB = ResourceLocation.fromNamespaceAndPath("pollard", "limb");
    public static final ResourceLocation BUCK = ResourceLocation.fromNamespaceAndPath("pollard", "buck");
    /** The one figure it tells of itself: the place that is being cut, 0 for none. */
    public static final String AT = "at";

    private static final ResourceLocation THROUGH = ResourceLocation.fromNamespaceAndPath("pollard", "cut/through");
    /** Told to a client besides how far the cuts are: what the other hand holds to split the stem. */
    private static final String WEDGE = "wedge";

    /**
     * @param tool  what the cutting hand must hold; any hand when nothing is named
     * @param split what a stem is split into, for lengths only; without it a stem is only cut in two
     */
    public record Settings(Optional<Tool> tool, Optional<Split> split) {
        private static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(Tool.CODEC.optionalFieldOf("tool").forGetter(Settings::tool),
                Split.CODEC.optionalFieldOf("split").forGetter(Settings::split)).apply(i, Settings::new));
    }

    /** The button is held on this place, or on none when that is 0. The server's own, from {@link CutPicks}. */
    public record Hold(int place) {
    }

    private static final StepFormat<Cutting> STATE = StepFormat.of(Cutting.CODEC, () -> Cutting.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Hold> NO_WIRE = StreamCodec.of(
            (buf, hold) -> { throw new UnsupportedOperationException("a cut is never sent"); },
            buf -> { throw new UnsupportedOperationException("a cut is never read from a client"); });

    private final Cuts cuts;

    public CutStep(final Cuts cuts) {
        this.cuts = cuts;
    }

    /** The step type that makes these cuts. */
    public static ResourceLocation type(final Cuts cuts) {
        return cuts == Cuts.LIMBS ? LIMB : BUCK;
    }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        final DataResult<Settings> read = Keys.read(in.json(), cuts == Cuts.LIMBS ? Set.of("tool") : Set.of("tool", "split"), Settings.CODEC);
        return read.flatMap(s -> s.split().filter(split -> !BuiltInRegistries.ITEM.containsKey(split.into())).isEmpty() ? read
                : DataResult.error(() -> "\"split\" makes " + s.split().get().into() + ", which is no item"));
    }

    @Override
    public StepFormat<Cutting> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Hold> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Hold> actType() {
        return Hold.class;
    }

    @Override
    public void begin(final StepContext<Settings, Cutting> ctx) {
        if (done(ctx)) return;
        final Component now = Component.translatable(cuts == Cuts.LIMBS ? "pollard.limb.begin" : ctx.settings().split().isEmpty() ? "pollard.buck.begin" : "pollard.split.begin");
        ctx.player().ifPresent(p -> p.displayClientMessage(now, true));
    }

    private static Optional<FelledLog> log(final StepContext<Settings, Cutting> ctx) {
        return LogKind.log(ctx.level().getServer(), ctx.record().identity());
    }

    /** With nowhere to cut, or nowhere any more, the step is done, and says nothing of how well. */
    private boolean done(final StepContext<Settings, Cutting> ctx) {
        final boolean done = log(ctx).flatMap(FelledLog::timber).filter(timber -> cuts.places(timber).isEmpty()).isPresent();
        if (done) ctx.passUnscored();
        return done;
    }

    @Override
    public void act(final StepAct<Settings, Cutting, Hold> act) {
        final StepContext<Settings, Cutting> ctx = act.ctx();
        final int place = act.act().place() > 0 && wedge(ctx) ? Cuts.ALONG : act.act().place();
        final Optional<Timber> log = log(ctx).flatMap(FelledLog::timber);
        if (log.isEmpty() || done(ctx) || place == ctx.state().at()) return;
        left(ctx);
        cuts.cut(log.get(), place).ifPresent(cut -> {
            final Optional<Component> no = armed(ctx) ? refusal(ctx).or(() -> thin(ctx, log.get(), place)) : Optional.of(Component.translatable("pollard.log.tool"));
            if (no.isPresent()) {
                ctx.refuse(no.get());
                return;
            }
            final Cutting next = ctx.state().on(place, ctx.now());
            ctx.state(next);
            ctx.choreograph(THROUGH, cut.ticks() - (int) next.done(place, ctx.now()), new CompoundTag());
        });
        ctx.touch();
    }

    /** Whoever takes the work up from another was never asked whether they may take this log: asked before each cut. */
    private static Optional<Component> refusal(final StepContext<Settings, Cutting> ctx) {
        return ctx.player().flatMap(p -> log(ctx).flatMap(log -> Handling.refusal(log, p)));
    }

    /** Whether the other hand holds what a stem is split with. */
    private static boolean wedge(final StepContext<Settings, Cutting> ctx) {
        return ctx.settings().split().flatMap(split -> ctx.player().filter(p -> split.wedge().is(p.getOffhandItem()))).isPresent();
    }

    private static Optional<Component> thin(final StepContext<Settings, Cutting> ctx, final Timber timber, final int place) {
        final ItemStack tool = ctx.player().map(ServerPlayer::getMainHandItem).orElse(ItemStack.EMPTY);
        return ctx.settings().split().filter(split -> place == Cuts.ALONG && Logs.riven(ctx.level(), timber, split, tool).pieces() == 0).map(split -> Component.translatable("pollard.split.thin"));
    }

    /** Whether the cutting hand holds what it must: at the press, and still when the cut is through. */
    private static boolean armed(final StepContext<Settings, Cutting> ctx) {
        final Optional<Tool> tool = ctx.settings().tool();
        return tool.isEmpty() || ctx.player().filter(p -> tool.get().is(p.getMainHandItem())).isPresent();
    }

    /** Each hold brings its own end; one that comes when another hold is on, or none, was let go before it. */
    @Override
    public void choreographyEnded(final StepContext<Settings, Cutting> ctx, final ResourceLocation moment) {
        final Cutting state = ctx.state();
        if (!moment.equals(THROUGH) || !state.goes()) return;
        final Optional<FelledLog> log = log(ctx);
        final Optional<Timber.Cut> cut = log.flatMap(FelledLog::timber).flatMap(timber -> cuts.cut(timber, state.at()));
        if (ctx.player().isEmpty() || cut.isEmpty()) {
            // whoever goes is heard to go, so this hold outlived its server, and nobody knows how long it lasted
            ctx.state(state.unheld());
        } else if (!armed(ctx) || log.get().held() || state.at() == Cuts.ALONG && !wedge(ctx)) {
            left(ctx);
        } else if (state.done(state.at(), ctx.now()) >= cut.get().ticks()) {
            through(ctx, log.get(), cut.get(), state.at());
        }
    }

    /** The wood comes apart, and it wears the tool as much as Dynamic Trees has chopping wear an axe by a trunk's thickness. */
    private void through(final StepContext<Settings, Cutting> ctx, final FelledLog log, final Timber.Cut cut, final int place) {
        ctx.player().ifPresent(p -> {
            final ItemStack tool = p.getMainHandItem();
            if (cuts == Cuts.LIMBS) log.limb(cut, place, tool);
            else if (place == Cuts.ALONG) ctx.settings().split().ifPresent(into -> log.split(cut, into, tool));
            else log.buck(cut, place);
            tool.hurtAndBreak(Math.max(1, cut.radius() / 2), p, EquipmentSlot.MAINHAND);
        });
        // with the log the work on it is over
        if (log.isRemoved()) return;
        ctx.state(ctx.state().without(cuts == Cuts.LIMBS ? p -> p == place : p -> p >= place));
        ctx.touch();
        done(ctx);
    }

    /** Whoever cuts goes, or lets go: what they cut stays. */
    @Override
    public void left(final StepContext<Settings, Cutting> ctx) {
        final Cutting state = ctx.state();
        if (!state.goes()) return;
        final int whole = log(ctx).flatMap(FelledLog::timber).flatMap(timber -> cuts.cut(timber, state.at())).map(Timber.Cut::ticks).orElse(1);
        ctx.state(state.still(ctx.now(), whole));
    }

    /** A hold nobody ended, as when the server stopped in the middle of it, counts for nothing. */
    @Override
    public void resumed(final StepContext<Settings, Cutting> ctx) {
        if (ctx.state().goes()) ctx.state(ctx.state().unheld());
        done(ctx);
    }

    @Override
    public Map<String, Double> numbers(final Settings settings, final Cutting state) {
        return Map.of(AT, (double) state.at());
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, Cutting> ctx) {
        final Optional<Split> split = ctx.settings().split();
        if (split.isEmpty() && ctx.state().equals(Cutting.NONE)) return Optional.empty();
        final CompoundTag out = ctx.state().write();
        split.ifPresent(s -> out.putString(WEDGE, s.wedge().toString()));
        return Optional.of(out);
    }

    /** What a client's other hand holds to split the stem, as this step told it; none when a stem is not split. */
    public static Optional<Tool> wedge(final CompoundTag shown) {
        return Optional.ofNullable(shown.get(WEDGE)).flatMap(wedge -> Tool.CODEC.parse(NbtOps.INSTANCE, wedge).result());
    }
}
