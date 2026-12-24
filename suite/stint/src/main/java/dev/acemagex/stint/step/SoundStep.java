package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:sound} (0.17.0, docs/data-formats-veins-ear.md): the target hides one flaw on an open face. Taps answer with
 * how near it is ({@link Sounding}, the rule the spikes share), and one blow ends the step, scored by how near the flaw it
 * fell. A blow is taken only once a tap has been answered since the target was taken up, so the click that took it up cannot
 * run on into it.
 */
public final class SoundStep implements StepType<SoundStep.Settings, SoundStep.State, SetProps.Place> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "sound");
    private static final Set<String> KEYS = Set.of("grid", "radius", "sound", "sounding");

    /** {@code radius}: how far from the flaw a blow scores 0. */
    public record Settings(int grid, double radius, Optional<ResourceLocation> sound, Sounding.Settings sounding) { }

    /** The hidden flaw (none before the step begins), and whether a tap has been answered since the target was taken up. */
    public record State(Optional<Anchor.Face> flaw, boolean heard) {
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                SetProps.State.FACE.optionalFieldOf("flaw").forGetter(State::flaw),
                Codec.BOOL.optionalFieldOf("heard", false).forGetter(State::heard)).apply(i, State::new));
    }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> new State(Optional.empty(), false));

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:sound", in.json(), in.rules());
            j.only(KEYS);
            return DataResult.success(new Settings(j.integer("grid", 3, 1, 4), j.number("radius", 1, 0.05, 8), j.id("sound"),
                    Sounding.of(in).orElse(Sounding.DEFAULT)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public StreamCodec<RegistryFriendlyByteBuf, SetProps.Place> acts() {
        return (StreamCodec<RegistryFriendlyByteBuf, SetProps.Place>) (StreamCodec<?, SetProps.Place>) SetProps.Place.CODEC;
    }

    @Override
    public Class<SetProps.Place> actType() {
        return SetProps.Place.class;
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        ctx.state(new State(hidden(VeinFaces.members(ctx), VeinFaces.full(ctx.level()), ctx.settings().grid(), ctx.level().random::nextDouble), false));
    }

    /** Taken up again, by anyone: the flaw stays where it is, and that click cannot run on into the blow either. */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        ctx.state(new State(ctx.state().flaw(), false));
    }

    /** One cell of the open faces, each as likely as the next; of the whole shell where every face is covered. */
    static Optional<Anchor.Face> hidden(final List<BlockPos> members, final Predicate<BlockPos> full, final int grid, final DoubleSupplier random) {
        List<VeinFaces.FaceRef> faces = VeinFaces.exposed(members, full);
        if (faces.isEmpty()) faces = Shell.of(members).faces();
        final List<Anchor.Face> cells = new ArrayList<>();
        for (final VeinFaces.FaceRef f : faces) {
            for (int cv = 0; cv < grid; cv++) for (int cu = 0; cu < grid; cu++) cells.add(VeinFaces.cell(f.pos(), f.face(), grid, cu, cv));
        }
        return cells.isEmpty() ? Optional.empty() : Optional.of(cells.get(Math.min(cells.size() - 1, (int) (random.getAsDouble() * cells.size()))));
    }

    @Override
    public void act(final StepAct<Settings, State, SetProps.Place> a) {
        final StepContext<Settings, State> ctx = a.ctx();
        final Settings s = ctx.settings();
        final State st = ctx.state();
        final SetProps.Place p = a.act();
        if (p.tap()) {
            if (Sounding.tap(ctx, s.sounding(), s.grid(), st.flaw().map(List::of).orElse(List.of()), List.of(), p)) ctx.state(new State(st.flaw(), true));
            return;
        }
        final Set<BlockPos> members = Set.copyOf(VeinFaces.members(ctx));
        if (!(p.u() >= 0 && p.u() <= 1 && p.v() >= 0 && p.v() <= 1) || !members.contains(p.pos())
                || !VeinFaces.exposed(members, VeinFaces.full(ctx.level()), p.pos(), p.face())) {
            ctx.refuse(Component.translatable("stint.set_props.buried"));
            return;
        }
        if (!st.heard()) {
            ctx.refuse(Component.translatable("stint.sound.tap_first"));
            return;
        }
        final Vec3 at = Sounding.judged(p.pos(), p.face(), p.u(), p.v(), s.grid());
        ctx.touch();
        s.sound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd -> ctx.level().playSound(null, at.x, at.y, at.z, snd, SoundSource.BLOCKS, 1F, 1F));
        ctx.pass(score(st.flaw(), at, s.radius()));
    }

    /** 1 at the flaw, falling to 0 at {@code radius} blocks from it. */
    static double score(final Optional<Anchor.Face> flaw, final Vec3 at, final double radius) {
        return flaw.map(f -> Ideals.accuracy(f.world().distanceTo(at), radius)).orElse(0.0);
    }

    /** The grid alone: nothing says where the flaw is. */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final CompoundTag t = new CompoundTag();
        t.putInt("grid", ctx.settings().grid());
        return Optional.of(t);
    }
}
