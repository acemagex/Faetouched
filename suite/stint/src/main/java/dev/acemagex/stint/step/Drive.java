package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.stint.api.Acts;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:drive} (docs/api-sketch-0.2.md, section 4.3): drives a {@code set_props} step's props in, staggered,
 * from one start message (their moves are in the record, so every watcher draws them from their stored start times),
 * then, when the choreography ends, plays the split effect through Heddle's effect slot and passes; the sequence then
 * completes and the target kind's harvest takes the vein. Takes no acts.
 */
public final class Drive implements StepType<Drive.Settings, Unit, Unit> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "drive");
    /** Test only (module V): the effect calls made, "<identity key> <effect>"; filled only under the test switch. */
    public static final List<String> TEST_EFFECTS = java.util.Collections.synchronizedList(new ArrayList<>());

    /** The choreography's ID. */
    public static final ResourceLocation CHOREOGRAPHY = ID;

    private static final Set<String> KEYS = Set.of("props", "effect", "stagger", "drive_ticks", "depth", "sound", "effect_at");
    private static final StepFormat<Unit> STATE = StepFormat.of(Codec.unit(Unit.INSTANCE), () -> Unit.INSTANCE);

    public record Settings(String props, Optional<ResourceLocation> effect, int stagger, int driveTicks, double depth, Optional<ResourceLocation> sound,
                           boolean effectAtCentre) { }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:drive", in.json(), in.rules());
            j.only(KEYS);
            return DataResult.success(new Settings(j.stepId("props"), j.id("effect"), j.integer("stagger", 4, 0, 20), j.integer("drive_ticks", 8, 1, 40),
                    j.number("depth", 0.35, 0, 1), j.id("sound"), j.oneOf("effect_at", "props", Set.of("props", "centre")).equals("centre")));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    @Override
    public StepFormat<Unit> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Unit> acts() {
        return Acts.none();
    }

    @Override
    public Class<Unit> actType() {
        return Unit.class;
    }

    /** When prop {@code i} starts in. */
    public static long startOf(final long now, final int i, final int stagger) {
        return now + (long) i * stagger;
    }

    /** The choreography's length for {@code k} props. */
    public static int length(final int k, final int stagger, final int driveTicks) {
        return k <= 0 ? 0 : (k - 1) * stagger + driveTicks;
    }

    /** A prop's pose once driven: sunk {@code depth} along its face's normal (the frame's y). */
    static PropPose sunk(final PropPose p, final double depth) {
        return p.withOffset(p.offset().add(0, -depth, 0));
    }

    @Override
    public void begin(final StepContext<Settings, Unit> ctx) {
        final Settings s = ctx.settings();
        final List<PropLine> props = ctx.props(s.props());
        final long now = ctx.now();
        final ListTag keys = new ListTag();
        for (int i = 0; i < props.size(); i++) {
            final PropLine l = props.get(i);
            final long start = startOf(now, i, s.stagger());
            ctx.changeProp(s.props(), l.key(), x -> x.changeTo("driven", sunk(x.pose(), s.depth()), start, s.driveTicks(), Ease.IN_CUBIC));
            keys.add(StringTag.valueOf(l.key()));
        }
        final CompoundTag params = new CompoundTag();
        params.putString("step", s.props());
        params.putInt("stagger", s.stagger());
        params.putInt("drive_ticks", s.driveTicks());
        params.put("keys", keys);
        s.sound().ifPresent(snd -> params.putString("sound", snd.toString()));
        ctx.choreograph(CHOREOGRAPHY, length(props.size(), s.stagger(), s.driveTicks()), params);
        ctx.touch();
    }

    @Override
    public void choreographyEnded(final StepContext<Settings, Unit> ctx, final ResourceLocation choreography) {
        if (!CHOREOGRAPHY.equals(choreography)) return;
        final Settings s = ctx.settings();
        final List<PropLine> props = ctx.props(s.props());
        split(ctx, s.props(), props, s.effect(), effectAnchors(ctx, props, s.effectAtCentre()));
        ctx.pass(1);
    }

    /** The split, shared with {@code stint:hammer} (0.8.0): every prop's state "split", and the effect at each place. */
    static void split(final StepContext<?, ?> ctx, final String step, final List<PropLine> props, final Optional<ResourceLocation> effect, final List<Anchor> places) {
        final long now = ctx.now();
        for (final PropLine l : props) ctx.changeProp(step, l.key(), x -> x.changeTo("split", x.pose(), now, 0, Ease.LINEAR));
        if (effect.isEmpty()) return;
        for (final Anchor at : places) {
            HeddleApi.effects().play(ctx.level(), new EffectCall(effect.get(), ctx.record().identity(), at, 0, 1F));
            if (dev.acemagex.stint.Stint.TEST) TEST_EFFECTS.add(ctx.record().identity().asKey() + " " + effect.get());
        }
    }

    /**
     * What a client needs to play the drive's sounds (its client half hears the choreography only on a step that shows
     * something): the props' step, the stagger, the drive's ticks and the sound.
     */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, Unit> ctx) {
        final Settings s = ctx.settings();
        final CompoundTag t = new CompoundTag();
        t.putString("props", s.props());
        t.putInt("stagger", s.stagger());
        t.putInt("drive_ticks", s.driveTicks());
        s.sound().ifPresent(snd -> t.putString("sound", snd.toString()));
        return Optional.of(t);
    }

    /** Where the split plays: at every prop, or once at the exposed face nearest the members' centre. */
    static List<Anchor> effectAnchors(final StepContext<?, ?> ctx, final List<PropLine> props, final boolean atCentre) {
        final List<Anchor> out = new ArrayList<>();
        if (!atCentre) {
            for (final PropLine l : props) out.add(l.at());
            return out;
        }
        final List<BlockPos> members = VeinFaces.members(ctx);
        if (members.isEmpty()) return out;
        double x = 0, y = 0, z = 0;
        for (final BlockPos m : members) {
            x += m.getX() + 0.5;
            y += m.getY() + 0.5;
            z += m.getZ() + 0.5;
        }
        final Vec3 c = new Vec3(x / members.size(), y / members.size(), z / members.size());
        Anchor.Face best = null;
        double bestD = Double.MAX_VALUE;
        for (final VeinFaces.FaceRef f : VeinFaces.exposed(members, VeinFaces.full(ctx.level()))) {
            final Anchor.Face a = new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F);
            final double d = a.world().distanceToSqr(c);
            if (d < bestD) {
                bestD = d;
                best = a;
            }
        }
        if (best != null) out.add(best);
        return out;
    }
}
