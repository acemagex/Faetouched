package dev.acemagex.pollard.fell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Keys;
import dev.acemagex.pollard.rules.Saw;
import dev.acemagex.pollard.rules.Tool;
import dev.acemagex.pollard.rules.Worked;
import dev.acemagex.pollard.tree.Felling;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * {@code pollard:saw}: the back cut, made from the side opposite the notch while a button is held. Let go too early the tree
 * stands and may be sawn on; let go while the trunk creaks and the cut is made, a hinge left to steer the fall; hold on and
 * the hinge is gone. All of it follows from when the hold began ({@link Saw}): the server does nothing between the press, the
 * creak and the letting go.
 */
public final class SawStep implements StepType<SawStep.Settings, SawStep.State, SawStep.Hold> {

    public static final ResourceLocation ID = Worked.SAW;

    static final String DONE = "done";
    static final String WHOLE = "whole";
    static final String START = "start";
    static final String SIDE = "side";
    private static final String FORTUNE = "fortune";

    private static final long STILL = -1;
    private static final int UNCUT = -1;
    private static final ResourceLocation CREAKS = ResourceLocation.fromNamespaceAndPath("pollard", "saw/creaks");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("pollard", "saw/gone");
    private static final Set<String> KEYS = Set.of("tool");

    /** What the sawing hand must hold; any hand when nothing is named. */
    public record Settings(Optional<Tool> tool) {
        private static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(Tool.CODEC.optionalFieldOf("tool").forGetter(Settings::tool)).apply(i, Settings::new));
    }

    /**
     * @param done    the ticks sawn before the hold there is now, or in all when nobody saws
     * @param whole   the ticks it takes to saw right through; 0 before the step has begun
     * @param start   when the hold began, {@link #STILL} when nobody saws
     * @param side    the side it is sawn from
     * @param fortune the level of Fortune on the tool that made the cut, {@link #UNCUT} until it is made
     */
    public record State(int done, int whole, long start, Direction side, int fortune) {
        private static final State NONE = begun(0, Direction.NORTH);
        private static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf(DONE).forGetter(State::done),
                Codec.INT.fieldOf(WHOLE).forGetter(State::whole),
                Codec.LONG.fieldOf(START).forGetter(State::start),
                Direction.CODEC.fieldOf(SIDE).forGetter(State::side),
                Codec.INT.optionalFieldOf(FORTUNE, UNCUT).forGetter(State::fortune)).apply(i, State::new));

        static State begun(final int whole, final Direction side) {
            return new State(0, whole, STILL, side, UNCUT);
        }

        boolean sawing() {
            return start != STILL;
        }

        Saw saw() {
            return new Saw(done, whole, start);
        }

        State from(final long now) {
            return new State(done, whole, now, side, fortune);
        }

        State still(final int ticks) {
            return new State(ticks, whole, STILL, side, fortune);
        }

        State cut(final int with) {
            return new State(done, whole, start, side, with);
        }
    }

    /** The button went down on the cut, or up again; or the hold was broken off, by a menu or by leaving. The server's own, from {@link SawPicks}. */
    public enum Hold { PRESSED, LET_GO, BROKEN_OFF }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> State.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Hold> NO_WIRE = StreamCodec.of(
            (buf, hold) -> { throw new UnsupportedOperationException("a hold of the saw is never sent"); },
            buf -> { throw new UnsupportedOperationException("a hold of the saw is never read from a client"); });

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        return Keys.read(in.json(), KEYS, Settings.CODEC);
    }

    @Override
    public StepFormat<State> state() {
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

    /** Only a tree can be sawn. */
    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        return Trunk.missing(ctx.level(), ctx.record());
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final Optional<Trunk> tree = Trunk.of(ctx.level(), ctx.record());
        if (tree.isEmpty()) return;
        // with no notch cut, from where the player stands
        final Direction side = Worked.of(ctx.record()).notch().map(Direction::getOpposite)
                .orElseGet(() -> ctx.player().map(p -> tree.get().bark().before(p.position())).orElse(Direction.NORTH));
        ctx.state(State.begun(Saw.whole(tree.get().radius()), side));
        ctx.touch();
        ctx.player().ifPresent(p -> p.displayClientMessage(Component.translatable("pollard.saw.begin"), true));
    }

    @Override
    public void act(final StepAct<Settings, State, Hold> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        if (ctx.state().whole() == 0) begin(ctx);
        final State state = ctx.state();
        if (state.whole() == 0) return;
        if (act.act() == Hold.PRESSED) press(ctx, state);
        else if (act.act() == Hold.BROKEN_OFF || !armed(ctx)) left(ctx);
        else if (state.sawing()) letGo(ctx, state);
    }

    /** Whether the sawing hand holds what it must: at the press, and still when the cut is made. */
    private static boolean armed(final StepContext<Settings, State> ctx) {
        final Optional<Tool> tool = ctx.settings().tool();
        return tool.isEmpty() || ctx.player().filter(p -> tool.get().is(p.getMainHandItem())).isPresent();
    }

    private static void press(final StepContext<Settings, State> ctx, final State state) {
        if (state.sawing()) return;
        if (!armed(ctx)) {
            ctx.refuse(Component.translatable("pollard.saw.tool"));
            return;
        }
        final Optional<Component> no = refusal(ctx);
        if (no.isPresent()) {
            ctx.refuse(no.get());
            return;
        }
        final State next = state.from(ctx.now());
        ctx.state(next);
        ctx.touch();
        ctx.choreograph(CREAKS, (int) (next.saw().creaks() - ctx.now()), new CompoundTag());
    }

    /** Whoever takes the work up from another was never asked whether they may break this tree: asked before they cut it, and not only when it is to fall. */
    private static Optional<Component> refusal(final StepContext<Settings, State> ctx) {
        return ctx.player().flatMap(p -> Trunk.of(ctx.level(), ctx.record())
                .flatMap(tree -> HeddleApi.actions().mayTouch(new TouchActor.Player(p), ctx.level(), tree.base(), TouchKind.BREAK, GameCauses.BREAK).reason()));
    }

    private static void letGo(final StepContext<Settings, State> ctx, final State state) {
        final Saw saw = state.saw();
        ctx.state(state.still(saw.done(ctx.now())));
        ctx.touch();
        switch (saw.wood(ctx.now())) {
            case HOLDS -> { }
            case CREAKS -> through(ctx, 1);
            case GONE -> through(ctx, 0);
        }
    }

    /**
     * The back cut is made: it wears the tool as much as Dynamic Trees has chopping wear an axe by a trunk's thickness. Its
     * Fortune is noted first, as chopping looks at it before the wear: this may be the last the tool can do, and wedges may
     * be driven with another.
     */
    private static void through(final StepContext<Settings, State> ctx, final double score) {
        ctx.player().ifPresent(p -> Trunk.of(ctx.level(), ctx.record()).ifPresent(tree -> {
            final ItemStack tool = p.getMainHandItem();
            ctx.state(ctx.state().cut(Felling.fortune(ctx.level(), tool)));
            tool.hurtAndBreak(Math.max(1, tree.radius() / 2), p, EquipmentSlot.MAINHAND);
        }));
        ctx.pass(score);
    }

    @Override
    public void choreographyEnded(final StepContext<Settings, State> ctx, final ResourceLocation moment) {
        final State state = ctx.state();
        if (!state.sawing()) return;
        if (ctx.player().isEmpty()) {
            // whoever goes is heard to go, so this hold outlived its server, and nobody knows how long it lasted
            ctx.state(state.still(state.done()));
        } else if (!armed(ctx)) {
            left(ctx);
        } else if (moment.equals(CREAKS)) {
            creak(ctx, state);
            ctx.choreograph(GONE, (int) Math.max(0, state.saw().gone() - ctx.now()), new CompoundTag());
        } else if (moment.equals(GONE)) {
            ctx.state(state.still(state.whole()));
            through(ctx, 0);
        }
    }

    private static void creak(final StepContext<Settings, State> ctx, final State state) {
        Trunk.of(ctx.level(), ctx.record()).ifPresent(tree -> {
            final Vec3 at = tree.bark().at(state.side(), 0, Bark.BACK, 0);
            ctx.level().playSound(null, at.x, at.y, at.z, PollardSounds.CREAK.get(), SoundSource.BLOCKS, 1.5F, 1F);
            ctx.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, tree.state()), at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.05);
        });
    }

    /** Whoever saws goes: what they sawed stays, up to where the trunk creaks. So a tree never falls with nobody at it, and whoever goes on has all of the creak to let go in. */
    @Override
    public void left(final StepContext<Settings, State> ctx) {
        final State state = ctx.state();
        if (state.sawing()) ctx.state(state.still(Math.min(state.whole() - Saw.CREAKS, state.saw().done(ctx.now()))));
    }

    /** A hold nobody ended, as when the server stopped in the middle of it, counts for nothing. */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        final State state = ctx.state();
        if (state.whole() == 0) begin(ctx);
        else if (state.sawing()) ctx.state(state.still(state.done()));
    }

    @Override
    public Map<String, Double> numbers(final Settings settings, final State state) {
        if (state.whole() == 0) return Map.of();
        final double hinge = 1 - state.done() / (double) state.whole();
        return state.fortune() == UNCUT ? Map.of(Worked.HINGE, hinge) : Map.of(Worked.HINGE, hinge, Worked.FORTUNE, (double) state.fortune());
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final State state = ctx.state();
        if (state.whole() == 0) return Optional.empty();
        final CompoundTag out = new CompoundTag();
        out.putInt(DONE, state.done());
        out.putInt(WHOLE, state.whole());
        out.putLong(START, state.start());
        out.putInt(SIDE, state.side().get3DDataValue());
        return Optional.of(out);
    }

    /** What a client holds of a back cut, read back. */
    public record Shown(Saw saw, boolean sawing, Direction side) {

        public static Optional<Shown> read(final Optional<CompoundTag> shown) {
            return shown.filter(t -> t.getInt(WHOLE) > 0).map(t -> new Shown(new Saw(t.getInt(DONE), t.getInt(WHOLE), t.getLong(START)), t.getLong(START) != STILL,
                    Direction.from3DDataValue(t.getInt(SIDE))));
        }

        /** How much of the hinge is left at this moment. */
        public double hinge(final double now) {
            return sawing ? saw.hinge(now) : 1 - saw.done() / (double) saw.whole();
        }
    }
}
