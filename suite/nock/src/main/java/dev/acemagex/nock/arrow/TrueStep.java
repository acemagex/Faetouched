package dev.acemagex.nock.arrow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Flight;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.nock.rules.Truing.Off;
import dev.acemagex.nock.rules.Truing.Part;
import dev.acemagex.nock.stick.NockSounds;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * {@code nock:true}: the one act of making arrows. One arrow for the sheaf turns on two rests over the target, its three parts each off its line, and
 * the player taps them true. It passes when all three are, or when the glue gives no more, with how true it is as its score. Nothing ticks: the
 * turning is the world's clock. Whoever comes to the table may go on with it.
 */
public final class TrueStep implements StepType<TrueStep.Settings, TrueStep.State, TrueStep.Act> {

    public static final ResourceLocation ID = Nock.id("true");

    /** It has none yet: every number is {@link Truing}'s. */
    public record Settings() { }

    /**
     * The arrow as it stands; empty until the step begins.
     *
     * @param yaw the way the maker's face is seen from the table, in degrees: the arrow lies across their view
     */
    public record State(Optional<Truing> truing, float yaw) {

        private static final Codec<Off> OFF = checked(RecordCodecBuilder.<double[]>create(i -> i.group(
                Codec.DOUBLE.fieldOf("up").forGetter(o -> o[0]),
                Codec.DOUBLE.fieldOf("side").forGetter(o -> o[1])).apply(i, (up, side) -> new double[] {up, side})), o -> new Off(o[0], o[1]), o -> new double[] {o.up(), o.side()});

        private record Raw(List<Off> parts, int taps) { }

        private static final Codec<Truing> TRUING = checked(RecordCodecBuilder.<Raw>create(i -> i.group(
                OFF.listOf().fieldOf("parts").forGetter(Raw::parts),
                Codec.INT.fieldOf("taps").forGetter(Raw::taps)).apply(i, Raw::new)), r -> new Truing(r.parts(), r.taps()), t -> new Raw(t.parts(), t.taps()));

        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                TRUING.optionalFieldOf("arrow").forGetter(State::truing),
                Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(State::yaw)).apply(i, State::new));

        /** A codec for a value whose maker refuses what is impossible. */
        private static <R, T> Codec<T> checked(final Codec<R> raw, final java.util.function.Function<R, T> make, final java.util.function.Function<T, R> back) {
            return raw.comapFlatMap(r -> {
                try {
                    return DataResult.success(make.apply(r));
                } catch (final IllegalArgumentException e) {
                    return DataResult.error(e::getMessage);
                }
            }, back);
        }
    }

    /** The server's own, never sent by a client. */
    public sealed interface Act {

        /**
         * A tap on a part, from {@link ArrowPicks}.
         *
         * @param angle how far the arrow was turned as the player saw it
         */
        record Tap(Part part, double angle) implements Act { }

        /** The arrow stands as given from now on: for tests and pictures only. */
        record Stand(Truing arrow) implements Act { }
    }

    private static final Codec<Act> TAPS = RecordCodecBuilder.<Act.Tap>create(i -> i.group(
            Codec.intRange(0, Part.values().length - 1).fieldOf("part").forGetter(t -> t.part().ordinal()),
            Codec.DOUBLE.fieldOf("angle").forGetter(Act.Tap::angle)).apply(i, (part, angle) -> new Act.Tap(Part.values()[part], angle)))
            .flatComapMap(t -> t, a -> a instanceof Act.Tap t ? DataResult.success(t) : DataResult.error(() -> "only a tap is kept, not " + a));

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> new State(Optional.empty(), 0));
    private static final StreamCodec<RegistryFriendlyByteBuf, Act> NO_WIRE = StreamCodec.of(
            (buf, a) -> { throw new UnsupportedOperationException("nock:true's acts are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("nock:true takes no act from a client"); });

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        for (final String key : in.json().keySet()) return DataResult.error(() -> "nock:true: unknown setting \"" + key + "\" (it has none)");
        return DataResult.success(new Settings());
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Act> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Act> actType() {
        return Act.class;
    }

    /** How true the arrow is by now, from 0 to 1, and the taps it has had. */
    @Override
    public Map<String, Double> numbers(final Settings settings, final State state) {
        return state.truing().map(t -> Map.of("true", t.score(), "taps", (double) t.taps())).orElse(Map.of());
    }

    /** A tap says itself how far the arrow was turned, so it is judged the same wherever the table stands and whenever the arrow began to turn. */
    @Override
    public Optional<ActForm<Settings, Act>> recorded() {
        return Optional.of(ActForm.of(TAPS));
    }

    /** The arrow needs the block over the table: asked before the parts are taken. */
    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        final BlockPos over = table(ctx).above();
        if (ctx.level().getBlockState(over).getCollisionShape(ctx.level(), over).isEmpty()) return Optional.empty();
        return Optional.of(Component.translatable("nock.arrow.no_room"));
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        ctx.state(new State(Optional.of(Truing.glued(new Random(ctx.random().nextLong()))), yaw(ctx, 0)));
        play(ctx, NockSounds.LAID, 1.3F);
    }

    /** Taken up again, or by somebody else: the arrow lies across the view of whoever is there. */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        ctx.state(new State(ctx.state().truing(), yaw(ctx, ctx.state().yaw())));
    }

    @Override
    public void act(final StepAct<Settings, State, Act> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final Truing before = ctx.state().truing().orElse(null);
        if (before == null) return;
        ctx.touch();
        if (act.act() instanceof Act.Stand stand) {
            ctx.state(new State(Optional.of(stand.arrow()), ctx.state().yaw()));
            return;
        }
        if (!(act.act() instanceof Act.Tap tap)) return;
        final Part part = tap.part();
        final Truing after = before.tapped(part, tap.angle());
        if (after != before) {
            ctx.state(new State(Optional.of(after), ctx.state().yaw()));
            final double nearer = before.off(part).size() - after.off(part).size();
            if (after.off(part).isTrue()) play(ctx, NockSounds.ARROW_SETTLES, 1 + 0.15F * part.ordinal());
            else play(ctx, NockSounds.ARROW_TAP, (float) (1 + 0.3 * nearer));
        }
        if (!after.over()) return;
        final int made = Flight.grade(after.score());
        ctx.player().ifPresent(p -> p.displayClientMessage(Component.translatable(switch (made) {
            case Flight.TRUE -> "nock.arrow.done_true";
            case 1 -> "nock.arrow.done_nearly";
            default -> "nock.arrow.done_crooked";
        }), true));
        ctx.pass(after.score());
    }

    /** What the client draws: the arrow as it stands, and what it is made of. */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        if (ctx.state().truing().isEmpty()) return Optional.empty();
        return State.CODEC.encodeStart(NbtOps.INSTANCE, ctx.state()).result().map(t -> {
            final CompoundTag out = (CompoundTag) t;
            final List<ItemStack> inputs = ctx.record().inputs();
            put(out, "head", inputs, Fittings.ARE_HEADS);
            put(out, "wood", inputs, Fittings.ARE_WOODS);
            put(out, "feathers", inputs, Fittings.ARE_FEATHERS);
            return out;
        });
    }

    private static void put(final CompoundTag out, final String key, final List<ItemStack> inputs, final TagKey<Item> tag) {
        inputs.stream().filter(s -> s.is(tag)).findFirst().ifPresent(s -> out.putString(key, BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
    }

    /** The table; a target of several blocks is worked at its first. */
    private static BlockPos table(final StepContext<?, ?> ctx) {
        if (ctx.record().identity().id() instanceof TargetId.AtBlock at) return at.pos();
        throw new IllegalStateException("nock:true is made at a block, not at " + ctx.record().identity().asKey());
    }

    private static float yaw(final StepContext<?, ?> ctx, final float otherwise) {
        final Vec3 table = Vec3.atCenterOf(table(ctx));
        return ctx.player().map(p -> (float) Math.toDegrees(Math.atan2(p.getX() - table.x, p.getZ() - table.z))).orElse(otherwise);
    }

    private static void play(final StepContext<?, ?> ctx, final Supplier<SoundEvent> sound, final float pitch) {
        NockSounds.play(ctx.level(), table(ctx).above(), sound, 0.7F, pitch);
    }
}
