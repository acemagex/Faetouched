package dev.acemagex.stint.step;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:hammer} (0.8.0, docs/api-sketch-0.8.md, section 4): the player strikes an earlier {@code set_props} step's
 * props in by hand, one at a time, in any order. Each blow sinks its prop by its share of the depth; the last one starts
 * a choreography of its own sinking, and when that ends the split plays, the pop sounds and the step passes, so the
 * sequence completes and the target kind's harvest takes the vein. Blows come from {@link HammerPicks} on the server,
 * never from a client's act.
 */
public final class HammerStep implements StepType<HammerStep.Settings, HammerStep.State, HammerStep.Blow> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "hammer");
    /** The last blow's choreography. */
    public static final ResourceLocation CHOREOGRAPHY = ID;
    /** The state a prop is in once its last blow landed. */
    public static final String HOME = "driven";

    private static final Set<String> KEYS = Set.of("props", "tool", "blows", "depth", "drive_ticks", "blow_sound", "pop_sound", "effect", "effect_at", "wedge");

    /** {@code mines}: the block the striking hand's tool must be the right one for; empty: any hand. */
    public record Settings(String props, Optional<ResourceLocation> mines, int blows, double depth, int driveTicks, Optional<ResourceLocation> blowSound,
                           Optional<ResourceLocation> popSound, Optional<ResourceLocation> effect, boolean effectAtCentre, Optional<Wedges.Settings> wedge) {
        /** 0.8.0's settings: every prop alike, home by its blows. */
        public Settings(final String props, final Optional<ResourceLocation> mines, final int blows, final double depth, final int driveTicks, final Optional<ResourceLocation> blowSound,
                        final Optional<ResourceLocation> popSound, final Optional<ResourceLocation> effect, final boolean effectAtCentre) {
            this(props, mines, blows, depth, driveTicks, blowSound, popSound, effect, effectAtCentre, Optional.empty());
        }
    }

    /**
     * How many blows each prop has taken, by its key; and with a {@code wedge} (0.15.0, format 2) how the rock grips each,
     * how tight each is, how many of the blows were good, and which props the rock strained at.
     */
    public record State(Map<String, Integer> blows, Map<String, Double> grips, Map<String, Double> tight, int good, List<String> strained) {
        public State {
            blows = Map.copyOf(blows);
            grips = Map.copyOf(grips);
            tight = Map.copyOf(tight);
            strained = List.copyOf(strained);
        }

        public State(final Map<String, Integer> blows) {
            this(blows, Map.of(), Map.of(), 0, List.of());
        }

        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("blows", Map.of()).forGetter(State::blows),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("grips", Map.of()).forGetter(State::grips),
                Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("tight", Map.of()).forGetter(State::tight),
                Codec.INT.optionalFieldOf("good", 0).forGetter(State::good),
                Codec.STRING.listOf().optionalFieldOf("strained", List.of()).forGetter(State::strained)).apply(i, State::new));

        int of(final String prop) {
            return blows.getOrDefault(prop, 0);
        }

        State struck(final String prop) {
            final Map<String, Integer> next = new TreeMap<>(blows);
            next.merge(prop, 1, Integer::sum);
            return new State(next, grips, tight, good, strained);
        }

        double tightness(final String prop) {
            return tight.getOrDefault(prop, 0.0);
        }

        public int struck() {
            return blows.values().stream().mapToInt(Integer::intValue).sum();
        }

        /** A blow on a wedge, its grip drawn at the first and kept from then on. */
        State blow(final Wedges.Settings w, final String prop, final java.util.function.DoubleSupplier random, final java.util.Collection<String> props) {
            return driven(w, prop, grips.containsKey(prop) ? grips.get(prop) : Wedges.grip(w, random.getAsDouble()), props);
        }

        /** A blow on a wedge: tighter by its grip, and good or a strain by how tight it was beside {@code props}. */
        State driven(final Wedges.Settings w, final String prop, final double grip, final java.util.Collection<String> props) {
            final boolean ok = Wedges.good(w, tightness(prop), props.stream().map(this::tightness).toList());
            final Map<String, Double> g = new TreeMap<>(grips);
            g.put(prop, grip);
            final Map<String, Double> t = new TreeMap<>(tight);
            t.put(prop, tightness(prop) + grip);
            final List<String> s = new java.util.ArrayList<>(strained);
            if (!ok && !s.contains(prop)) s.add(prop);
            return new State(struck(prop).blows, g, t, good + (ok ? 1 : 0), s);
        }
    }

    /** One strike on a prop, by its key, or a tap that only rings it (0.15.0): server-only, from {@link HammerPicks}. */
    public record Blow(String prop, boolean tap) {
        public Blow(final String prop) {
            this(prop, false);
        }
    }

    // format 2 (0.15.0) adds optional fields: a format-1 state reads as it is
    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> new State(Map.of())).format(2).migrate(1, d -> d);
    private static final StreamCodec<RegistryFriendlyByteBuf, Blow> NO_WIRE = StreamCodec.of(
            (buf, c) -> { throw new UnsupportedOperationException("stint:hammer's blows are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("stint:hammer takes no act from a client"); });

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:hammer", in.json(), in.rules());
            j.only(KEYS);
            if (j.has("wedge") && j.has("blows")) throw new IllegalArgumentException("stint:hammer: \"wedge\" says when a prop is home, so \"blows\" has no meaning beside it");
            return DataResult.success(new Settings(j.stepId("props"), tool("stint:hammer", in), j.integer("blows", 1, 1, 8), j.number("depth", 0.35, 0, 1), j.integer("drive_ticks", 8, 1, 40),
                    j.id("blow_sound"), j.id("pop_sound"), j.id("effect"), j.oneOf("effect_at", "props", Set.of("props", "centre")).equals("centre"), Wedges.of(in)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    /** A step's {@code "tool": { "mines": <a block> }}, shared with {@code stint:chisel} (0.11.0); empty when left out. */
    static Optional<ResourceLocation> tool(final String type, final StepSettings in) {
        if (!in.json().has("tool")) return Optional.empty();
        if (!in.json().get("tool").isJsonObject()) throw new IllegalArgumentException(type + ": \"tool\" is { \"mines\": <a block> }");
        final JsonObject t = in.json().getAsJsonObject("tool");
        final Json tool = new Json(type + " tool", t, in.rules());
        tool.only(Set.of("mines"));
        final ResourceLocation mines = tool.id("mines").orElseThrow(() -> new IllegalArgumentException(type + ": \"tool\" names the block it \"mines\""));
        // a block that is not there would leave no tool able to strike, and the vein stuck
        if (!BuiltInRegistries.BLOCK.containsKey(mines)) throw new IllegalArgumentException(type + ": \"tool\" mines " + mines + ", which is no block");
        return Optional.of(mines);
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Blow> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Blow> actType() {
        return Blow.class;
    }

    /** Whether a stack may strike: any hand when no block is named, else the right tool for that block's drops. */
    static boolean mayStrike(final Optional<ResourceLocation> mines, final ItemStack held) {
        return mines.isEmpty() || held.isCorrectToolForDrops(BuiltInRegistries.BLOCK.get(mines.get()).defaultBlockState());
    }

    /**
     * Whether a prop is home: it was driven in, or has the blows the data asks for now. A prop once driven stays home,
     * whatever a reload asks: the client offers no volume on it ({@code HammerClient}), so no blow could ever reach it.
     */
    static boolean home(final PropLine l, final State st, final Settings s) {
        return l.state().equals(HOME) || (s.wedge().isPresent() ? Wedges.home(s.wedge().get(), st.tightness(l.key())) : st.of(l.key()) >= s.blows());
    }

    private static Optional<PropLine> prop(final StepContext<Settings, State> ctx, final String key) {
        return ctx.props(ctx.settings().props()).stream().filter(l -> l.key().equals(key)).findFirst();
    }

    @Override
    public Optional<Component> mayAct(final StepContext<Settings, State> ctx, final Blow act) {
        if (prop(ctx, act.prop()).isEmpty()) return Optional.of(Component.translatable("stint.hammer.no_prop"));
        if (act.tap()) return Optional.empty();
        final ItemStack held = ctx.player().map(p -> p.getMainHandItem()).orElse(ItemStack.EMPTY);
        if (mayStrike(ctx.settings().mines(), held)) return Optional.empty();
        return Optional.of(Component.translatable("stint.hammer.tool", BuiltInRegistries.BLOCK.get(ctx.settings().mines().orElseThrow()).getName()));
    }

    /** With nothing to strike (no prop was set) the split plays at once: the step never waits for a blow nobody can give. */
    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        if (ctx.props(ctx.settings().props()).isEmpty()) finish(ctx, 0);
    }

    @Override
    public void act(final StepAct<Settings, State, Blow> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final Settings s = ctx.settings();
        final String key = act.act().prop();
        final Optional<Component> no = mayAct(ctx, act.act());
        if (no.isPresent()) {
            ctx.refuse(no.get());
            return;
        }
        final State st = ctx.state();
        if (act.act().tap()) {
            if (s.wedge().isEmpty()) return;
            if (ctx.player().map(p -> Sounding.tooSoon(p.getUUID(), ctx.now(), Wedges.TAP_TICKS)).orElse(true)) return;
            ctx.touch();
            prop(ctx, key).ifPresent(l -> ring(ctx, s.wedge().get(), st.tightness(key), l.at()));
            return;
        }
        if (prop(ctx, key).filter(l -> home(l, st, s)).isPresent()) return;
        final Optional<Wedges.Settings> w = s.wedge();
        final State next = w.isEmpty() ? st.struck(key) : st.blow(w.get(), key, ctx.level().random::nextDouble,
                ctx.props(s.props()).stream().map(PropLine::key).toList());
        ctx.state(next);
        ctx.touch();
        final boolean home = w.isEmpty() ? next.of(key) >= s.blows() : Wedges.home(w.get(), next.tightness(key));
        final double sink = w.isEmpty() ? s.depth() / s.blows() : s.depth() * (Wedges.share(w.get(), next.tightness(key)) - Wedges.share(w.get(), st.tightness(key)));
        ctx.changeProp(s.props(), key, l -> l.changeTo(home ? HOME : "struck", Drive.sunk(l.pose(), sink), ctx.now(), s.driveTicks(), Ease.IN_CUBIC));
        prop(ctx, key).ifPresent(l -> sound(ctx, s.blowSound(), l.at()));
        if (w.isPresent()) prop(ctx, key).ifPresent(l -> {
            if (next.good() == st.good()) sound(ctx, Optional.of(w.get().strain()), l.at());
            else ring(ctx, w.get(), next.tightness(key), l.at());
        });
        if (ctx.props(s.props()).stream().allMatch(l -> home(l, next, s))) finish(ctx, s.driveTicks());
    }

    /** Every prop home and the split never played (the data changed under it, or its end was missed): it plays on the next touch. */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        final Settings s = ctx.settings();
        final State st = ctx.state();
        if (ctx.props(s.props()).stream().allMatch(l -> home(l, st, s))) finish(ctx, 0);
    }

    /** Every prop is home: what is left runs by itself, so the sequence's clock can no longer cost the player anything. */
    private static void finish(final StepContext<Settings, State> ctx, final int ticks) {
        ctx.stopClock();
        ctx.choreograph(CHOREOGRAPHY, ticks, new CompoundTag());
        ctx.touch();
    }

    @Override
    public void choreographyEnded(final StepContext<Settings, State> ctx, final ResourceLocation choreography) {
        if (!CHOREOGRAPHY.equals(choreography)) return;
        final Settings s = ctx.settings();
        final List<PropLine> props = ctx.props(s.props());
        final List<Anchor> at = Drive.effectAnchors(ctx, props, s.effectAtCentre());
        Drive.split(ctx, s.props(), props, s.effect(), at);
        sound(ctx, s.popSound(), at.isEmpty() ? null : at.get(0));
        ctx.pass(s.wedge().isEmpty() ? 1 : Wedges.score(ctx.state().good(), ctx.state().struck()));
    }

    /** A wedge's ring, as high as it is tight: all anyone is told of its tightness. */
    private static void ring(final StepContext<Settings, State> ctx, final Wedges.Settings w, final double tight, final Anchor at) {
        sound(ctx, Optional.of(w.ring()), at, Wedges.pitch(w, tight));
    }

    private static void sound(final StepContext<Settings, State> ctx, final Optional<ResourceLocation> sound, final Anchor at) {
        sound(ctx, sound, at, 1F);
    }

    private static void sound(final StepContext<Settings, State> ctx, final Optional<ResourceLocation> sound, final Anchor at, final float pitch) {
        if (!(at instanceof Anchor.Face f)) return;
        sound.flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd -> {
            final Vec3 w = f.world();
            ctx.level().playSound(null, w.x, w.y, w.z, snd, SoundSource.BLOCKS, 1F, pitch);
            if (dev.acemagex.stint.Stint.TEST) TEST_SOUNDS.add(ctx.record().identity().asKey() + " " + snd.getLocation() + (pitch == 1F ? "" : " " + pitch));
        });
    }

    /** Test only: the sounds played, "<identity key> <sound>"; filled only under the test switch. */
    public static final List<String> TEST_SOUNDS = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    /** What the holder's client half needs: whose props it may strike. */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final CompoundTag t = new CompoundTag();
        t.putString("props", ctx.settings().props());
        // 0.15.0: that they may be tapped, and where the rock strained; no grip or tightness but what a wedge's place shows
        if (ctx.settings().wedge().isPresent()) {
            t.putBoolean("wedge", true);
            final net.minecraft.nbt.ListTag strained = new net.minecraft.nbt.ListTag();
            for (final String k : ctx.state().strained()) strained.add(net.minecraft.nbt.StringTag.valueOf(k));
            t.put("strained", strained);
        }
        return Optional.of(t);
    }
}
