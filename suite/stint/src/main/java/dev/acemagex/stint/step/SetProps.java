package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Ease;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:set_props} (docs/api-sketch-0.2.md, section 4.1): the player sets a number of props (the tier-2 vein's
 * spikes) on the target's exposed faces, one per click, at a snapped cell, each refused with a reason where the face is
 * buried, a prop is too close, or the web could not join it. Its inputs are drawn by Stint before it begins, so a player
 * without them is refused then; {@link #ready} refuses a vein too buried to take them before anything is drawn. The
 * props are the record's ({@code StepContext.setProp}), drawn on every client from the summary.
 */
public final class SetProps implements StepType<SetProps.Settings, SetProps.State, SetProps.Place> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "set_props");
    /** At most this many props one step sets (its shown data, at about 230 bytes a line, stays under 4 KiB). */
    public static final int MAX_COUNT = 8;
    /** How far out along the face's normal a prop starts when it is set, settling into its pose. */
    static final double SET_RISE = 0.3;

    private static final Set<String> KEYS = Set.of("prop", "count", "grid", "min_spacing", "max_gap", "pose", "set_ticks", "sound",
            "draw", "take_back", "min_count", "placement", "score", "accuracy_radius", "layout", "sounding");
    private static final PropPose DEFAULT_POSE = PropPose.DEFAULT.withScale(0.5F);

    public record Settings(PropModel prop, Optional<Quantity> count, int grid, double minSpacing, double maxGap, PropPose pose, int setTicks,
                           Optional<ResourceLocation> sound, boolean drawEach, boolean takeBack, int minCount, boolean lenient, boolean accuracy,
                           double accuracyRadius, boolean sphere, Optional<Sounding.Settings> sounding) {
        /** 0.8.0's settings: the ideal places shown. */
        public Settings(final PropModel prop, final Optional<Quantity> count, final int grid, final double minSpacing, final double maxGap, final PropPose pose,
                        final int setTicks, final Optional<ResourceLocation> sound, final boolean drawEach, final boolean takeBack, final int minCount,
                        final boolean lenient, final boolean accuracy, final double accuracyRadius, final boolean sphere) {
            this(prop, count, grid, minSpacing, maxGap, pose, setTicks, sound, drawEach, takeBack, minCount, lenient, accuracy, accuracyRadius, sphere, Optional.empty());
        }

        /** 0.3.0's settings: the ideal places spread over the open faces. */
        public Settings(final PropModel prop, final Optional<Quantity> count, final int grid, final double minSpacing, final double maxGap, final PropPose pose,
                        final int setTicks, final Optional<ResourceLocation> sound, final boolean drawEach, final boolean takeBack, final int minCount,
                        final boolean lenient, final boolean accuracy, final double accuracyRadius) {
            this(prop, count, grid, minSpacing, maxGap, pose, setTicks, sound, drawEach, takeBack, minCount, lenient, accuracy, accuracyRadius, false);
        }

        /** 0.2.0's settings: everything 0.3.0 added at its default (all drawn at begin, take-back, strict, scored 1). */
        public Settings(final PropModel prop, final Optional<Quantity> count, final int grid, final double minSpacing, final double maxGap, final PropPose pose,
                        final int setTicks, final Optional<ResourceLocation> sound) {
            this(prop, count, grid, minSpacing, maxGap, pose, setTicks, sound, false, true, 0, false, false, 1.0);
        }
    }

    /**
     * How many props the step wants (fixed when it began) and how many are set; since 0.3.0 (format 2), with accuracy
     * scoring, the ideal places, which of them each prop took, and each prop's accuracy; and, drawing one at a time, the
     * inputs drawn for props taken back since, which the next props use.
     */
    public record State(int count, int set, List<Anchor.Face> ideals, List<Integer> taken, List<Double> accuracy, int spare) {
        public State {
            ideals = List.copyOf(ideals);
            taken = List.copyOf(taken);
            accuracy = List.copyOf(accuracy);
        }

        public State(final int count, final int set) {
            this(count, set, List.of(), List.of(), List.of());
        }

        public State(final int count, final int set, final List<Anchor.Face> ideals, final List<Integer> taken, final List<Double> accuracy) {
            this(count, set, ideals, taken, accuracy, 0);
        }

        /**
         * This state without its {@code i}th prop, taken back: its accuracy goes, and the ideal place it took is free again
         * (a prop takes one exactly when its accuracy is above 0). {@code each}: its input stays for the next prop.
         */
        State without(final int i, final boolean each) {
            final List<Integer> places = new ArrayList<>(taken);
            final List<Double> acc = new ArrayList<>(accuracy);
            // the props set while accuracy was not scored (a reload) have none: the scores belong to the last ones set
            final int at = i - (set - acc.size());
            if (at >= 0 && at < acc.size()) {
                int place = 0;
                for (int j = 0; j < at; j++) if (acc.get(j) > 0) place++;
                if (acc.remove(at) > 0 && place < places.size()) places.remove(place);
            }
            return new State(count, set - 1, ideals, places, acc, each ? Math.min(MAX_COUNT, spare + 1) : spare);
        }

        static final Codec<Anchor.Face> FACE = Anchor.CODEC.comapFlatMap(
                a -> a instanceof Anchor.Face f ? DataResult.success(f) : DataResult.error(() -> "an ideal place is a face point"), f -> f);
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, MAX_COUNT).fieldOf("count").forGetter(State::count),
                Codec.intRange(0, MAX_COUNT).fieldOf("set").forGetter(State::set),
                FACE.listOf().optionalFieldOf("ideals", List.of()).forGetter(State::ideals),
                Codec.INT.listOf().optionalFieldOf("taken", List.of()).forGetter(State::taken),
                Codec.DOUBLE.listOf().optionalFieldOf("accuracy", List.of()).forGetter(State::accuracy),
                Codec.intRange(0, MAX_COUNT).optionalFieldOf("spare", 0).forGetter(State::spare)).apply(i, State::new));
    }

    /** A click on a member's face: the member, the face and the point on it (u, v); the step snaps it to its grid. Sent by Stint's pick handler on the server, never by a client. */
    public record Place(BlockPos pos, Direction face, float u, float v, boolean tap) {
        /** A click that sets a prop, not a tap that only sounds the rock (0.15.0). */
        public Place(final BlockPos pos, final Direction face, final float u, final float v) {
            this(pos, face, u, v, false);
        }

        static final StreamCodec<ByteBuf, Place> CODEC = StreamCodec.of((b, p) -> {
            final FriendlyByteBuf f = new FriendlyByteBuf(b);
            f.writeBlockPos(p.pos);
            f.writeEnum(p.face);
            f.writeFloat(p.u);
            f.writeFloat(p.v);
            f.writeBoolean(p.tap);
        }, b -> {
            final FriendlyByteBuf f = new FriendlyByteBuf(b);
            return new Place(f.readBlockPos(), f.readEnum(Direction.class), f.readFloat(), f.readFloat(), f.readBoolean());
        });
    }

    // format 2 (0.3.0) adds optional fields: a format-1 state reads as it is
    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> new State(0, 0)).format(2).migrate(1, d -> d);

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:set_props", in.json(), in.rules());
            j.only(KEYS);
            final PropModel prop = j.codec("prop", PropModel.CODEC).orElseThrow(() -> new IllegalArgumentException("stint:set_props names its \"prop\" (a prop model)"));
            final Settings s = new Settings(prop, j.quantity("count"), j.integer("grid", 2, 1, 4), j.number("min_spacing", 1.5, 0, 8),
                    j.number("max_gap", 12, 0, 32), j.codec("pose", PropPose.CODEC).orElse(DEFAULT_POSE), j.integer("set_ticks", 6, 0, 40), j.id("sound"),
                    j.oneOf("draw", "at_begin", Set.of("at_begin", "each")).equals("each"), j.bool("take_back", true), j.integer("min_count", 0, 0, MAX_COUNT),
                    j.oneOf("placement", "strict", Set.of("strict", "lenient")).equals("lenient"), j.oneOf("score", "set", Set.of("set", "accuracy")).equals("accuracy"),
                    j.number("accuracy_radius", 1.0, 0.05, 8), j.oneOf("layout", "spread", Set.of("spread", "sphere")).equals("sphere"), Sounding.of(in));
            // 0.15.0: the hidden places are what accuracy is scored against, and a prop taken back would leave its place quiet
            if (s.sounding().isPresent() && !s.accuracy()) throw new IllegalArgumentException("stint:set_props: \"sounding\" needs \"score\": \"accuracy\"");
            if (s.sounding().isPresent() && s.takeBack()) throw new IllegalArgumentException("stint:set_props: \"sounding\" needs \"take_back\": false");
            return DataResult.success(s);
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
    public StreamCodec<RegistryFriendlyByteBuf, Place> acts() {
        return (StreamCodec<RegistryFriendlyByteBuf, Place>) (StreamCodec<?, Place>) Place.CODEC;
    }

    @Override
    public Class<Place> actType() {
        return Place.class;
    }

    /** With {@code draw: "each"} the step draws one input as each prop is set (0.3.0). */
    @Override
    public boolean drawsInputsItself(final Settings settings) {
        return settings.drawEach();
    }

    /** The props wanted: the step's input count when it draws one, else its own {@code count}; at most {@link #MAX_COUNT}. */
    static int wanted(final StepContext<Settings, State> ctx) {
        final int fromInput = ctx.inputsWanted();
        final int n = fromInput > 0 ? fromInput : ctx.settings().count().map(q -> {
            final double v = q.value(ctx.rules().build());
            return Double.isFinite(v) ? (int) Math.round(v) : 0;
        }).orElse(0);
        // 0.3.0: at least min_count (a web needs three)
        return Math.max(0, Math.min(MAX_COUNT, Math.max(n, ctx.settings().minCount())));
    }

    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        final int want = wanted(ctx);
        if (want <= 0) return Optional.empty();
        // 0.3.0: drawing one at a time, the player must hold at least one to begin
        if (ctx.settings().drawEach() && ctx.inputsHeld() < 1) return Optional.of(Component.translatable("stint.set_props.need_one"));
        // lenient placement needs only free cells (spacing 0), so the last prop always has somewhere to go
        final double spacing = ctx.settings().lenient() ? 0 : ctx.settings().minSpacing();
        final int room = VeinFaces.room(VeinFaces.members(ctx), VeinFaces.full(ctx.level()), ctx.settings().grid(), spacing, want);
        return room >= want ? Optional.empty() : Optional.of(Component.translatable("stint.set_props.room", room, want));
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final int want = wanted(ctx);
        final int set = ctx.props(ctx.step()).size();
        ctx.state(begun(ctx.settings(), VeinFaces.members(ctx), VeinFaces.full(ctx.level()), want, set, ctx.level().random::nextDouble));
        if (set >= want) ctx.pass(score(ctx.settings(), ctx.state()));
    }

    /**
     * The state a step begins with. 0.15.0: hidden places are turned by an angle drawn once and kept only in what they
     * become, so no vein's are learned by heart; with none hidden, nothing is drawn.
     */
    static State begun(final Settings s, final List<BlockPos> members, final Predicate<BlockPos> full, final int want, final int set, final java.util.function.DoubleSupplier random) {
        final double turn = s.sounding().isPresent() ? random.getAsDouble() * Math.PI * 2 : 0;
        return new State(want, Math.min(want, set), s.accuracy() ? ideals(s, members, full, want, turn) : List.of(), List.of(), List.of());
    }

    /** The ideal places: spread over the open faces (0.3.0), or, since 0.8.0, round the whole vein, buried faces included. */
    static List<Anchor.Face> ideals(final Settings s, final List<BlockPos> members, final Predicate<BlockPos> full, final int count) {
        return ideals(s, members, full, count, 0);
    }

    /** The same, the round layout turned about the vertical by {@code turn} radians (0.15.0). */
    static List<Anchor.Face> ideals(final Settings s, final List<BlockPos> members, final Predicate<BlockPos> full, final int count, final double turn) {
        return s.sphere() ? Ideals.sphere(members, Shell.of(members).faces(), s.grid(), count, turn) : Ideals.pick(members, full, s.grid(), count);
    }

    @Override
    public void act(final StepAct<Settings, State, Place> a) {
        final StepContext<Settings, State> ctx = a.ctx();
        final Settings s = ctx.settings();
        final State st = ctx.state();
        if (a.act().tap()) {
            s.sounding().ifPresent(o -> Sounding.tap(ctx, o, s.grid(), st.ideals(), st.taken(), a.act()));
            return;
        }
        final List<PropLine> set = ctx.props(ctx.step());
        // a click on a cell holding a prop takes it back where the data allows it (0.2.0's default); otherwise the cell is taken
        final Place clicked = a.act();
        if (clicked.u() >= 0 && clicked.u() <= 1 && clicked.v() >= 0 && clicked.v() <= 1) {
            final int[] c = VeinFaces.cellOf(clicked.u(), clicked.v(), s.grid());
            final Anchor.Face here = VeinFaces.cell(clicked.pos(), clicked.face(), s.grid(), c[0], c[1]);
            for (final PropLine l : set) {
                if (l.at() instanceof Anchor.Face f && f.pos().equals(here.pos()) && f.face() == here.face() && f.world().distanceTo(here.world()) < 1e-3) {
                    if (!s.takeBack()) {
                        ctx.refuse(Component.translatable("stint.set_props.taken"));
                        return;
                    }
                    ctx.removeProp(ctx.step(), l.key());
                    ctx.state(st.without(set.indexOf(l), s.drawEach()));
                    ctx.touch();
                    ctx.refuse(Component.translatable("stint.set_props.taken_back"));
                    return;
                }
            }
        }
        if (set.size() >= st.count()) {
            ctx.refuse(Component.translatable("stint.set_props.done"));
            return;
        }
        final List<BlockPos> members = VeinFaces.members(ctx);
        final Predicate<BlockPos> full = VeinFaces.full(ctx.level());
        final Set<BlockPos> memberSet = new HashSet<>(members);
        final List<Anchor.Face> at = new ArrayList<>();
        for (final PropLine l : set) if (l.at() instanceof Anchor.Face f) at.add(f);
        final VeinFaces.PathCheck path = s.maxGap() > 0
                ? (from, to) -> Web.gap(VeinFaces.surface(memberSet, full), from, to, s.maxGap()).isPresent()
                : null;
        final Place p = a.act();
        final int[] cell = p.u() >= 0 && p.u() <= 1 && p.v() >= 0 && p.v() <= 1 ? VeinFaces.cellOf(p.u(), p.v(), s.grid()) : new int[] {-1, -1};
        final Optional<VeinFaces.Refusal> no = VeinFaces.check(members, full, p.pos(), p.face(), s.grid(), cell[0], cell[1], s.minSpacing(), at, path,
                set.size() + 1 == st.count());
        // 0.3.0: under lenient placement a prop too close or too far over the faces is set all the same, scored by where it stands
        final boolean soft = no.isPresent() && (no.get() == VeinFaces.Refusal.TOO_CLOSE || no.get() == VeinFaces.Refusal.NO_PATH);
        if (no.isPresent() && !(soft && s.lenient())) {
            ctx.refuse(Component.translatable("stint.set_props." + no.get().name().toLowerCase(java.util.Locale.ROOT)));
            return;
        }
        final Anchor.Face here = VeinFaces.cell(p.pos(), p.face(), s.grid(), cell[0], cell[1]);
        // 0.3.0: drawing one at a time, this prop takes one input, or is not set; one drawn for a prop taken back serves first
        if (s.drawEach() && st.spare() == 0 && ctx.draw(1) instanceof dev.acemagex.stint.api.DrawResult.Lacking) {
            ctx.refuse(Component.translatable("stint.set_props.need_another"));
            return;
        }
        final List<Integer> taken = new ArrayList<>(st.taken());
        final List<Double> acc = new ArrayList<>(st.accuracy());
        if (s.accuracy()) {
            final Scored sc = scored(st.ideals(), taken, here, s.accuracyRadius(), soft);
            if (sc.ideal() >= 0) taken.add(sc.ideal());
            acc.add(sc.accuracy());
        }
        final PropLine line = line(s, freeKey(set), here, ctx.now());
        ctx.setProp(line);
        ctx.touch();
        s.sound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd -> {
            final Vec3 w = here.world();
            ctx.level().playSound(null, w.x, w.y, w.z, snd, SoundSource.BLOCKS, 1F, 1F);
        });
        final State next = new State(st.count(), set.size() + 1, st.ideals(), taken, acc, s.drawEach() ? Math.max(0, st.spare() - 1) : st.spare());
        ctx.state(next);
        if (next.set() >= next.count()) {
            ctx.pass(score(s, next));
            return;
        }
        // never stranded: strict placement with no take-back passes once no legal cell is left for the next prop
        if (!s.lenient() && !s.takeBack()) {
            final List<Anchor.Face> now = new ArrayList<>(at);
            now.add(here);
            if (!anyLegal(members, full, s, now, path, next.set() + 1 == next.count())) {
                ctx.pass(score(s, next));
            }
        }
    }

    /** A prop's accuracy and the ideal place it takes (-1 for none). */
    record Scored(int ideal, double accuracy) { }

    /**
     * A prop set at {@code here} under accuracy scoring: judged by where it stands, whatever the strict rules said of it
     * ({@code refusedSoftly}: too close or too far, set under lenient placement). A spike on its marker scores 1 even
     * where the spacing would have refused it (a one-block vein's cells all sit closer than the spacing); far from every
     * untaken marker it scores 0, the author's B, and takes no marker.
     */
    static Scored scored(final List<Anchor.Face> ideals, final List<Integer> taken, final Anchor.Face here, final double radius, final boolean refusedSoftly) {
        final int ideal = Ideals.match(ideals, taken, here, radius);
        return ideal < 0 ? new Scored(-1, 0) : new Scored(ideal, Ideals.accuracy(ideals.get(ideal).world().distanceTo(here.world()), radius));
    }

    /** The step's score: 1 when scored by props set (0.2.0); with accuracy, the mean of each prop's (0 for one never set). */
    static double score(final Settings s, final State st) {
        return s.accuracy() ? Ideals.score(st.accuracy(), st.count()) : 1;
    }

    /** Whether any free cell of the exposed faces would take the next prop under the strict rules. */
    static boolean anyLegal(final List<BlockPos> members, final Predicate<BlockPos> full, final Settings s, final List<Anchor.Face> set,
                            final VeinFaces.PathCheck path, final boolean closing) {
        final Set<BlockPos> memberSet = new HashSet<>(members);
        final Shell shell = Shell.of(members);
        for (final VeinFaces.FaceRef f : VeinFaces.exposed(shell, full)) {
            for (int cu = 0; cu < s.grid(); cu++) {
                for (int cv = 0; cv < s.grid(); cv++) {
                    final Anchor.Face c = VeinFaces.cell(f.pos(), f.face(), s.grid(), cu, cv);
                    boolean free = true;
                    for (final Anchor.Face o : set) if (o.world().distanceTo(c.world()) < 1e-3) free = false;
                    if (free && VeinFaces.check(memberSet, shell, full, f.pos(), f.face(), s.grid(), cu, cv, s.minSpacing(), set, path, closing).isEmpty()) return true;
                }
            }
        }
        return false;
    }

    /** The first key {@code p<n>} no prop of the step holds (a prop taken back frees its key). */
    static String freeKey(final List<PropLine> set) {
        for (int n = 0; ; n++) {
            final String k = "p" + n;
            boolean used = false;
            for (final PropLine l : set) if (l.key().equals(k)) used = true;
            if (!used) return k;
        }
    }

    /** A set prop: risen off the face, settling into the step's pose over its set ticks. */
    static PropLine line(final Settings s, final String key, final Anchor.Face at, final long now) {
        final PropPose risen = s.pose().withOffset(s.pose().offset().add(0, SET_RISE, 0));
        final PropLine start = PropLine.of(key, s.prop(), at, risen, "rising");
        return s.setTicks() <= 0 ? PropLine.of(key, s.prop(), at, s.pose(), "set") : start.changeTo("set", s.pose(), now, s.setTicks(), Ease.OUT_CUBIC);
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final Settings s = ctx.settings();
        final CompoundTag t = new CompoundTag();
        t.putInt("count", ctx.state().count());
        t.putInt("set", ctx.state().set());
        t.putInt("grid", s.grid());
        t.putDouble("min_spacing", s.minSpacing());
        t.putDouble("max_gap", s.maxGap());
        final RegistryOps<net.minecraft.nbt.Tag> ops = RegistryOps.create(NbtOps.INSTANCE, ctx.level().registryAccess());
        PropModel.CODEC.encodeStart(ops, s.prop()).result().ifPresent(m -> t.put("prop", m));
        PropPose.CODEC.encodeStart(ops, s.pose()).result().ifPresent(m -> t.put("pose", m));
        // 0.15.0: with sounding, nothing that says where a flaw is or how near a prop came
        if (s.sounding().isPresent()) t.putBoolean("sounding", true);
        // 0.3.0: what every player sees alike: the ideal places not yet taken, and each prop's accuracy and the score so far
        if (s.accuracy() && s.sounding().isEmpty()) {
            final State st = ctx.state();
            final net.minecraft.nbt.ListTag ideals = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < st.ideals().size(); i++) {
                if (st.taken().contains(i)) continue;
                Anchor.CODEC.encodeStart(NbtOps.INSTANCE, st.ideals().get(i)).result().ifPresent(ideals::add);
            }
            t.put("ideals", ideals);
            final double[] acc = new double[st.accuracy().size()];
            for (int i = 0; i < acc.length; i++) acc[i] = st.accuracy().get(i);
            final net.minecraft.nbt.ListTag accTag = new net.minecraft.nbt.ListTag();
            for (final double d : acc) accTag.add(net.minecraft.nbt.DoubleTag.valueOf(d));
            t.put("accuracy", accTag);
            t.putDouble("score", score(s, st));
        }
        t.putBoolean("take_back", s.takeBack());
        t.putBoolean("lenient", s.lenient());
        return Optional.of(t);
    }
}
