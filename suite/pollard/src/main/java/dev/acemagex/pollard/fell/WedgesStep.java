package dev.acemagex.pollard.fell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickSpec;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Keys;
import dev.acemagex.pollard.rules.Worked;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.DrawResult;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code pollard:wedges}: a tree that leans away from its notch will not tip by itself, so wedges go into the back cut, as many
 * as its lean asks for, one to a click, each drawn from the step's {@code input}. They are props of the stint, for a
 * {@code stint:hammer} step after this one to drive. A tree that tips by itself takes none and the step passes at once.
 */
public final class WedgesStep implements StepType<WedgesStep.Settings, WedgesStep.State, WedgesStep.Place> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "wedges");

    static final String PLACES = "places";
    static final String SIDE = "side";

    private static final PropModel WEDGE = new PropModel.Model(ResourceLocation.fromNamespaceAndPath("pollard", PropModel.FOLDER + "/wedge"));
    private static final double AROUND = 0.12;
    private static final double LONG = 0.45;

    /** Nothing to say yet: how many wedges it takes is the tree's to say. */
    public record Settings() { }

    /** @param places how many wedges it takes; 0 before the step has begun */
    public record State(int places, Direction side) {
        private static final State NONE = new State(0, Direction.NORTH);
        private static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf(PLACES).forGetter(State::places), Direction.CODEC.fieldOf(SIDE).forGetter(State::side)).apply(i, State::new));
    }

    /** A click on the n-th place, from {@link WedgesPicks}. */
    public record Place(int n) { }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> State.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Place> NO_WIRE = StreamCodec.of(
            (buf, place) -> { throw new UnsupportedOperationException("a wedge's place is never sent"); },
            buf -> { throw new UnsupportedOperationException("a wedge's place is never read from a client"); });

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        return Keys.read(in.json(), Set.of(), Codec.unit(new Settings()));
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Place> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Place> actType() {
        return Place.class;
    }

    @Override
    public boolean drawsInputsItself() {
        return true;
    }

    /** Only a tree is wedged over. */
    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        return Trunk.missing(ctx.level(), ctx.record());
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final Optional<Trunk> tree = Trunk.of(ctx.level(), ctx.record());
        if (tree.isEmpty()) return;
        final Worked worked = Worked.of(ctx.record());
        final int places = worked.wedges(tree.get().lean());
        if (places == 0) {
            ctx.passUnscored();
            return;
        }
        ctx.state(new State(places, worked.notch().orElseThrow().getOpposite()));
        ctx.touch();
        ctx.player().ifPresent(p -> p.displayClientMessage(Component.translatable("pollard.wedges.begin", places), true));
    }

    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        if (ctx.state().places() == 0) begin(ctx);
    }

    @Override
    public void act(final StepAct<Settings, State, Place> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final State state = ctx.state();
        final int n = act.act().n();
        final Optional<Trunk> tree = Trunk.of(ctx.level(), ctx.record());
        if (tree.isEmpty() || n < 0 || n >= state.places() || ctx.props(ctx.step()).stream().anyMatch(w -> w.key().equals(key(n)))) return;
        // a sequence that asks for no item gives its wedges for nothing
        if (ctx.inputsWanted() > 0 && ctx.draw(1) instanceof DrawResult.Lacking) {
            ctx.refuse(Component.translatable("pollard.wedges.none"));
            return;
        }
        final Bark bark = tree.get().bark();
        ctx.setProp(wedge(bark, state.side(), n, state.places()).withPick(new PickSpec(around(bark, state.places()), PickInput.click(PickButton.ATTACK))));
        ctx.touch();
        final Vec3 at = bark.at(state.side(), right(bark, n, state.places()), Bark.BACK, 0);
        ctx.level().playSound(null, at.x, at.y, at.z, PollardSounds.WEDGE.get(), SoundSource.BLOCKS, 1F, 0.6F);
        if (ctx.props(ctx.step()).size() >= state.places()) ctx.pass(1);
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        if (ctx.state().places() == 0) return Optional.empty();
        final CompoundTag out = new CompoundTag();
        out.putInt(PLACES, ctx.state().places());
        out.putInt(SIDE, ctx.state().side().get3DDataValue());
        return Optional.of(out);
    }

    // ---- the places, the same on both sides ---------------------------------------------------------------------------

    /** The n-th wedge's key as a prop, and its place's as something to click. */
    public static String key(final int n) {
        return "wedge." + n;
    }

    /** Which place a key names; -1 for any other key. */
    static int place(final String key) {
        for (int n = 0; n < 8; n++) if (key.equals(key(n))) return n;
        return -1;
    }

    /** How far to the right of the middle: the places share the cut evenly. */
    private static double right(final Bark bark, final int n, final int of) {
        return bark.wide() * ((n + 1.0) / (of + 1) - 0.5);
    }

    private static Bark.Place at(final Bark bark, final Direction side, final int n, final int of) {
        return bark.place(side, right(bark, n, of), Bark.BACK);
    }

    /** The n-th wedge as it stands in the cut before the first blow. */
    public static PropLine wedge(final Bark bark, final Direction side, final int n, final int of) {
        final Bark.Place at = at(bark, side, n, of);
        return PropLine.of(key(n), WEDGE, at.on(), pose(at), "set");
    }

    /** The n-th place, to click a wedge into. */
    public static PickVolume place(final Bark bark, final Direction side, final int n, final int of) {
        final Bark.Place at = at(bark, side, n, of);
        return new PickVolume(key(n), at.on(), pose(at), around(bark, of), PickInput.click(PickButton.USE));
    }

    /** On the bark, which lies behind the face it is anchored on. */
    private static PropPose pose(final Bark.Place at) {
        return PropPose.DEFAULT.withOffset(new Vec3(0, -at.behind(), 0));
    }

    /** The room round a wedge or its place, as it is posed: x and z across the bark from 0 to 1, y out of it. */
    private static PickShape around(final Bark bark, final int of) {
        final double wide = Math.min(AROUND, bark.wide() / (of + 1) / 2);
        return new PickShape.Box(new AABB(0.5 - wide, 0, 0.5 - AROUND, 0.5 + wide, LONG, 0.5 + AROUND));
    }

    /** What a client holds of a tree's wedges, read back. */
    public record Shown(int places, Direction side) {

        public static Optional<Shown> read(final Optional<CompoundTag> shown) {
            return shown.filter(t -> t.getInt(PLACES) > 0).map(t -> new Shown(t.getInt(PLACES), Direction.from3DDataValue(t.getInt(SIDE))));
        }
    }
}
