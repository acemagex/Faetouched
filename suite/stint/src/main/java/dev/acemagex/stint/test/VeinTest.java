package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.SetPropsPicks;
import dev.acemagex.stint.step.Web;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/**
 * Module V's helpers (B-149; docs/testing.md), for the test world's rows under {@code -Dstint.test=true}: each answers
 * nothing (null, empty, -1) without the switch. They exist so a row never carries a value through script numbers (a
 * long loses bits there) and builds what it sends with the mods' own code: a pick report as Stint's client half builds
 * it, sent through Heddle's own wire codec.
 */
public final class VeinTest {

    private VeinTest() {
    }

    /**
     * A click on a member's face, as {@code SetPropsClient} builds it for Heddle's picker (the volume key
     * {@code f.<member>.<face>}, the point on the face, the use button), encoded and decoded with Heddle's
     * {@link PickReport#STREAM_CODEC}, so the row hands the server what crossed the wire. Null without the switch.
     */
    public static PickReport click(final TargetIdentity target, final int member, final BlockPos pos, final Direction face, final float u, final float v, final int stroke) {
        if (!Stint.TEST) return null;
        final PickReport r = new PickReport(SetPropsPicks.SCENE, target, SetPropsPicks.key(member, face), PickButton.USE, PickPhase.CLICK, stroke,
                List.of(PickSample.hit(new Anchor.Face(pos, face, u, v), face, 0, 0)));
        final ByteBuf b = Unpooled.buffer();
        try {
            PickReport.STREAM_CODEC.encode(b, r);
            return PickReport.STREAM_CODEC.decode(b);
        } finally {
            b.release();
        }
    }

    /**
     * 0.3.0: a click at a face point (its member found among {@code members}), on either button, as Stint's client builds
     * it for the scene {@code scene}, through Heddle's wire codec. Null without the switch or for a point off the members.
     */
    public static PickReport clickAt(final net.minecraft.resources.ResourceLocation scene, final TargetIdentity target, final List<BlockPos> members,
                                     final Anchor.Face at, final boolean use, final int stroke) {
        final int m = members.indexOf(at.pos());
        if (!Stint.TEST || m < 0) return null;
        final PickReport r = new PickReport(scene, target, SetPropsPicks.key(m, at.face()), use ? PickButton.USE : PickButton.ATTACK, PickPhase.CLICK, stroke,
                List.of(PickSample.hit(at, at.face(), 0, 0)));
        final ByteBuf b = Unpooled.buffer();
        try {
            PickReport.STREAM_CODEC.encode(b, r);
            return PickReport.STREAM_CODEC.decode(b);
        } finally {
            b.release();
        }
    }

    /** A face point moved {@code du} along its face's u (clamped to the face), for a click just off a notch. */
    public static Anchor.Face offset(final Anchor.Face at, final double du) {
        return new Anchor.Face(at.pos(), at.face(), (float) Math.max(0, Math.min(1, at.u() + du)), at.v());
    }

    /** 0.3.0: flash {@code k} of a recall step, or null. */
    public static Anchor.Face flash(final String key, final String step, final int k) {
        final CompoundTag t = state(key, step);
        if (t == null) return null;
        final List<Anchor.Face> seq = dev.acemagex.stint.step.RecallState.of(t).seq();
        return k >= 0 && k < seq.size() ? seq.get(k) : null;
    }

    /** 0.3.0: a recall step's sequence length, or -1. */
    public static int flashes(final String key, final String step) {
        final CompoundTag t = state(key, step);
        return t == null ? -1 : dev.acemagex.stint.step.RecallState.of(t).seq().size();
    }

    /** 0.3.0: the game time a recall step takes answers from, as a string (a long), or "-1". */
    public static String showEnd(final String key, final String step) {
        final CompoundTag t = state(key, step);
        return t == null ? "-1" : Long.toString(dev.acemagex.stint.step.RecallState.of(t).showEnd());
    }

    /** 0.3.0: how many answers a recall step holds, and how many right, as "answers/right", or "-". */
    public static String answers(final String key, final String step) {
        final CompoundTag t = state(key, step);
        if (t == null) return "-";
        final var s = dev.acemagex.stint.step.RecallState.of(t);
        return s.answers().size() + "/" + s.rights().stream().filter(Boolean::booleanValue).count();
    }

    /** 0.3.0: set_props' ideal place {@code i} (accuracy scoring), or null. */
    public static Anchor.Face ideal(final String key, final String step, final int i) {
        final CompoundTag t = state(key, step);
        if (t == null) return null;
        final var st = new dev.acemagex.stint.step.SetProps().state().codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, t).result();
        return st.isPresent() && i >= 0 && i < st.get().ideals().size() ? st.get().ideals().get(i) : null;
    }

    /** 0.17.0: a sound step's hidden flaw, or null. */
    public static Anchor.Face flaw(final String key, final String step) {
        final CompoundTag t = state(key, step);
        return t == null ? null : new dev.acemagex.stint.step.SoundStep().state().codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, t).result().flatMap(dev.acemagex.stint.step.SoundStep.State::flaw).orElse(null);
    }

    /** 0.3.0: set_props' accuracies so far, as text, or "-". */
    public static String accuracy(final String key, final String step) {
        final CompoundTag t = state(key, step);
        if (t == null) return "-";
        final var st = new dev.acemagex.stint.step.SetProps().state().codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, t).result();
        return st.map(s -> s.accuracy().toString()).orElse("-");
    }

    private static Optional<Rec> rec(final String key) {
        final Engine en = Stint.engine();
        if (!Stint.TEST || en == null) return Optional.empty();
        for (final Rec r : en.file().all()) if (r.identity().asKey().equals(key)) return Optional.of(r);
        return Optional.empty();
    }

    /** A step's state as stored (its value), or null. */
    public static CompoundTag state(final String key, final String step) {
        return rec(key).flatMap(r -> r.steps.stream().filter(s -> s.id.equals(step) && s.data != null).findFirst())
                .map(s -> s.data.getCompound("value").copy()).orElse(null);
    }

    /** The beat's web, read back from its stored state, or null. */
    public static Web web(final String key, final String step) {
        final CompoundTag t = state(key, step);
        return t == null ? null : Web.read(t).orElse(null);
    }

    /** The block under the web's notch for beat {@code beat}, or null. */
    public static BlockPos notchBlock(final String key, final String step, final int beat) {
        final Web w = web(key, step);
        return w == null || beat < 0 || beat >= w.notches().size() ? null : w.notchBlock(beat);
    }

    /** How many beats the step's tally holds as hit, or -1. */
    public static int hits(final String key, final String step) {
        final CompoundTag t = state(key, step);
        if (t == null) return -1;
        int n = 0;
        for (final byte b : t.getByteArray("hits")) if (b == 1) n++;
        return n;
    }

    /** The props of a step, each "key state start", in order; empty without the switch. */
    public static List<String> props(final String key, final String step) {
        final Engine en = Stint.engine();
        return rec(key).map(r -> dev.acemagex.stint.record.PropStore.of(r, step, en.ops()).stream()
                .map(l -> l.key() + " " + l.state() + " " + l.move().map(m -> Long.toString(m.startTick())).orElse("-")).toList()).orElse(List.of());
    }

    /**
     * 0.11.0: clicks along a chisel step's whole line, two a piece, until it is cut, through the engine's act (the act
     * {@code ChiselPicks} makes of each click). Answers the clicks that cut, -1 without the switch or the step.
     */
    public static int chisel(final net.minecraft.server.level.ServerPlayer player, final String key, final String step) {
        final CompoundTag t = state(key, step);
        final Optional<Rec> r = rec(key);
        if (t == null || r.isEmpty()) return -1;
        final var format = new dev.acemagex.stint.step.ChiselStep(id -> Optional.empty()).state().codec();
        final var line = format.parse(net.minecraft.nbt.NbtOps.INSTANCE, t).getOrThrow();
        int point = 0;
        for (final List<net.minecraft.world.phys.Vec3> path : line.paths()) {
            for (int i = 0; i < path.size(); i++, point++) {
                final Direction face = Direction.from3DDataValue(Math.min(5, line.faces().get(point)));
                for (final double back : i == 0 ? new double[] {0} : new double[] {0.5, 0}) {
                    Stint.engine().act(player, r.get().identity(), step, new dev.acemagex.stint.step.ChiselStep.Cut(back == 0 ? path.get(i) : path.get(i - 1).lerp(path.get(i), back), face));
                }
            }
        }
        return state(key, step) == null ? -1 : format.parse(net.minecraft.nbt.NbtOps.INSTANCE, state(key, step)).getOrThrow().clicks();
    }

    // ---- 0.8.0: the trace over the web, and the hammer --------------------------------------------------------------

    /** How many paths a trace step follows (a leg between two spikes each, unless one was cut), or -1. */
    public static int legs(final String key, final String step) {
        final CompoundTag t = state(key, step);
        return t == null ? -1 : t.getIntArray("counts").length;
    }

    /**
     * One leg traced end to end by a player in one stroke, a sample every twentieth of a block, through the engine's act
     * (the act {@code TracePicks} makes of each sample). Answers the samples sent, -1 without the switch or the leg.
     */
    public static int traceLeg(final net.minecraft.server.level.ServerPlayer player, final String key, final String step, final int leg) {
        final CompoundTag t = state(key, step);
        final Optional<Rec> r = rec(key);
        if (t == null || r.isEmpty()) return -1;
        final List<net.minecraft.world.phys.Vec3> path = new dev.acemagex.stint.step.TraceStep(id -> Optional.empty()).state().codec()
                .parse(net.minecraft.nbt.NbtOps.INSTANCE, t).getOrThrow().paths().get(leg);
        int n = 0;
        for (int i = 1; i < path.size(); i++) {
            final int cut = Math.max(1, (int) Math.ceil(path.get(i).distanceTo(path.get(i - 1)) / 0.05));
            for (int k = 0; k <= cut; k++) {
                Stint.engine().act(player, r.get().identity(), step, new dev.acemagex.stint.step.TraceStep.Sample(100 + leg, path.get(i - 1).lerp(path.get(i), k / (double) cut)));
                n++;
            }
        }
        return n;
    }

    /** A strike on a spike, as {@code HammerClient}'s volume sends it, through Heddle's wire codec; null without the switch or the spike. */
    public static PickReport strike(final String key, final String step, final String prop, final int stroke) {
        final Engine en = Stint.engine();
        final Optional<Rec> r = rec(key);
        if (r.isEmpty()) return null;
        for (final dev.acemagex.heddle.api.PropLine l : dev.acemagex.stint.record.PropStore.of(r.get(), step, en.ops())) {
            if (!l.key().equals(prop) || !(l.at() instanceof Anchor.Face f)) continue;
            final PickReport p = new PickReport(dev.acemagex.stint.step.HammerPicks.SCENE, r.get().identity(), prop, PickButton.ATTACK, PickPhase.CLICK, stroke,
                    List.of(PickSample.hit(f, f.face(), 0, 0)));
            final ByteBuf b = Unpooled.buffer();
            try {
                PickReport.STREAM_CODEC.encode(b, p);
                return PickReport.STREAM_CODEC.decode(b);
            } finally {
                b.release();
            }
        }
        return null;
    }

    /** Where a spike stands, or null. */
    public static BlockPos propBlock(final String key, final String step, final String prop) {
        final Engine en = Stint.engine();
        return rec(key).flatMap(r -> dev.acemagex.stint.record.PropStore.of(r, step, en.ops()).stream().filter(l -> l.key().equals(prop)).findFirst())
                .map(l -> l.at() instanceof Anchor.Face f ? f.pos() : null).orElse(null);
    }

    /** The world's game time, as a string (a long). */
    public static String now() {
        final Engine en = Stint.engine();
        return en == null ? "-1" : Long.toString(en.now());
    }

    /** The effect calls the drive made for a record, since the run began. */
    public static long effects(final String key) {
        return dev.acemagex.stint.step.Drive.TEST_EFFECTS.stream().filter(s -> s.startsWith(key + " ")).count();
    }
}
