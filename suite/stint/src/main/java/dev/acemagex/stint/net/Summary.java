package dev.acemagex.stint.net;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.step.Reveal;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * What a client is sent of a record (docs/architecture.md): enough to show it, never the whole record. Its
 * encoding is held under {@link #MAX_BYTES}, measured in encoded bytes: {@link #fit} drops, in order, the shown data
 * of resolved steps, then of every step, the preview past its first {@link #KEPT_PREVIEW} lines, and the choreography
 * playing. Every field is bounded (IDs at most {@code Readers.MAX_ID}, an identity's key at most 256 characters, steps
 * at most 32, numbers 8, preview 8, members 64, params 1 KiB, shown 4 KiB a step), and what remains after every drop is
 * under the cap by arithmetic and by {@code SummaryTest}. Props are not sent in 0.1.0 (segment 4, on Heddle 0.10.0).
 *
 * <p>The preview is built on the server (Heddle never runs an outcome on a client): lines of a translation key and a
 * value, which the client makes text of, so the codec needs no registry. The members are always sent: a blob of more
 * than {@link #MAX_MEMBERS} is refused at begin, so every client holds every member (and so every chunk of the target).
 */
public record Summary(TargetIdentity identity, ResourceLocation file, Optional<ResourceLocation> sequence, boolean released,
                      List<StepLine> steps, Map<String, Double> numbers, List<PreviewLine> preview, List<Long> members, Optional<Playing> playing,
                      Optional<Reveal.Look> reveal, boolean replayed) {

    /** The summary's format, sent first (2 since 0.5.0: the target file's reveal colour, B-171; 3 since 0.8.0: its whole look; 4 since 0.27.0: replayed). */
    public static final int FORMAT = 4;
    /** The cap on one summary's encoding (the contract: 8 KiB, far under Heddle's 64 KiB guidance). */
    public static final int MAX_BYTES = 8192;
    public static final int MAX_MEMBERS = 64;
    public static final int MAX_STEPS = 32;
    public static final int MAX_PREVIEW = 8;
    /** At most this many shown numbers (a target file's "shown" holds at most 8). */
    public static final int MAX_NUMBERS = 8;
    /** A choreography's params are at most this many bytes as NBT (StepContext.choreograph refuses more). */
    public static final int MAX_PARAMS = 1024;
    public static final int KEPT_PREVIEW = 4;
    /** A step's shown data is at most this many bytes as NBT, or it is left out (a carved log's mask at 1/16 fits). */
    public static final int MAX_SHOWN = 4096;
    private static final int MAX_TEXT = 256;
    private static final String PROPS = dev.acemagex.stint.api.StintProp.SHOWN_KEY;

    public Summary {
        Objects.requireNonNull(identity, "identity");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(sequence, "sequence");
        steps = List.copyOf(steps);
        numbers = Map.copyOf(numbers);
        preview = List.copyOf(preview);
        members = List.copyOf(members);
        Objects.requireNonNull(playing, "playing");
        Objects.requireNonNull(reveal, "reveal");
        if (steps.size() > MAX_STEPS || numbers.size() > MAX_NUMBERS || preview.size() > MAX_PREVIEW || members.size() > MAX_MEMBERS) {
            throw new IllegalArgumentException("a summary holds at most " + MAX_STEPS + " steps, " + MAX_NUMBERS + " numbers, " + MAX_PREVIEW
                    + " preview lines and " + MAX_MEMBERS + " members");
        }
    }

    /** A summary with no reveal look (0.4.0's; a target file with no {@code reveal}). */
    public Summary(final TargetIdentity identity, final ResourceLocation file, final Optional<ResourceLocation> sequence, final boolean released,
                   final List<StepLine> steps, final Map<String, Double> numbers, final List<PreviewLine> preview, final List<Long> members,
                   final Optional<Playing> playing) {
        this(identity, file, sequence, released, steps, numbers, preview, members, playing, Optional.empty(), false);
    }

    /** One step as sent. */
    public record StepLine(String id, ResourceLocation type, StepState state, OptionalDouble score, OptionalLong deadline, Optional<CompoundTag> shown) {
        public StepLine withoutShown() {
            return new StepLine(id, type, state, score, deadline, Optional.empty());
        }

        /** The step with its props and nothing else it showed (0.8.0). */
        public StepLine propsAlone() {
            if (shown.isEmpty() || !shown.get().contains(PROPS)) return withoutShown();
            final CompoundTag t = new CompoundTag();
            t.put(PROPS, shown.get().get(PROPS));
            return new StepLine(id, type, state, score, deadline, Optional.of(t));
        }
    }

    /** One preview line: a translation key and its value. */
    public record PreviewLine(String key, double value) { }

    /** A choreography playing. */
    public record Playing(ResourceLocation id, long start, int ticks, CompoundTag params) { }

    private Summary with(final List<StepLine> s, final List<PreviewLine> p, final Optional<Playing> pl) {
        return new Summary(identity, file, sequence, released, s, numbers, p, members, pl, reveal, replayed);
    }

    /** This summary, or a smaller one that fits {@link #MAX_BYTES}; {@code dropped} hears what was left out. */
    public Summary fit(final java.util.function.Consumer<String> dropped) {
        Summary s = this;
        if (s.bytes() <= MAX_BYTES) return s;
        // 0.8.0: first what a resolved step showed of itself, its props kept: the spikes stand until the hammer drives them in
        if (s.steps.stream().anyMatch(l -> l.state() != StepState.PENDING && l.shown().isPresent() && l.shown().get().size() > (l.shown().get().contains(PROPS) ? 1 : 0))) {
            s = s.with(s.steps.stream().map(l -> l.state() != StepState.PENDING ? l.propsAlone() : l).toList(), s.preview, s.playing);
            dropped.accept("the shown data of resolved steps but their props");
            if (s.bytes() <= MAX_BYTES) return s;
        }
        if (s.steps.stream().anyMatch(l -> l.state() != StepState.PENDING && l.shown().isPresent())) {
            s = s.with(s.steps.stream().map(l -> l.state() != StepState.PENDING ? l.withoutShown() : l).toList(), s.preview, s.playing);
            dropped.accept("the shown data of resolved steps");
            if (s.bytes() <= MAX_BYTES) return s;
        }
        if (s.steps.stream().anyMatch(l -> l.shown().isPresent())) {
            s = s.with(s.steps.stream().map(StepLine::withoutShown).toList(), s.preview, s.playing);
            dropped.accept("each step's shown data");
            if (s.bytes() <= MAX_BYTES) return s;
        }
        if (s.preview.size() > KEPT_PREVIEW) {
            s = s.with(s.steps, s.preview.subList(0, KEPT_PREVIEW), s.playing);
            dropped.accept("the preview past its first " + KEPT_PREVIEW + " lines");
            if (s.bytes() <= MAX_BYTES) return s;
        }
        if (s.playing.isPresent()) {
            s = s.with(s.steps, s.preview, Optional.empty());
            dropped.accept("the choreography playing");
        }
        return s;
    }

    /** The encoded size in bytes. */
    public int bytes() {
        final ByteBuf b = Unpooled.buffer();
        try {
            STREAM_CODEC.encode(b, this);
            return b.readableBytes();
        } finally {
            b.release();
        }
    }

    public static final StreamCodec<ByteBuf, Summary> STREAM_CODEC = StreamCodec.of((b, s) -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        buf.writeVarInt(FORMAT);
        TargetIdentity.STREAM_CODEC.encode(b, s.identity);
        buf.writeResourceLocation(s.file);
        buf.writeBoolean(s.sequence.isPresent());
        s.sequence.ifPresent(buf::writeResourceLocation);
        buf.writeBoolean(s.released);
        buf.writeVarInt(s.steps.size());
        for (final StepLine l : s.steps) {
            buf.writeUtf(l.id(), MAX_TEXT);
            buf.writeResourceLocation(l.type());
            buf.writeEnum(l.state());
            buf.writeBoolean(l.score().isPresent());
            if (l.score().isPresent()) buf.writeDouble(l.score().getAsDouble());
            buf.writeBoolean(l.deadline().isPresent());
            if (l.deadline().isPresent()) buf.writeLong(l.deadline().getAsLong());
            buf.writeBoolean(l.shown().isPresent());
            l.shown().ifPresent(buf::writeNbt);
        }
        buf.writeVarInt(s.numbers.size());
        s.numbers.forEach((k, v) -> {
            buf.writeUtf(k, MAX_TEXT);
            buf.writeDouble(v);
        });
        buf.writeVarInt(s.preview.size());
        for (final PreviewLine p : s.preview) {
            buf.writeUtf(p.key(), MAX_TEXT);
            buf.writeDouble(p.value());
        }
        buf.writeVarInt(s.members.size());
        for (final long m : s.members) buf.writeLong(m);
        buf.writeBoolean(s.playing.isPresent());
        s.playing.ifPresent(p -> {
            buf.writeResourceLocation(p.id());
            buf.writeLong(p.start());
            buf.writeVarInt(p.ticks());
            buf.writeNbt(p.params());
        });
        buf.writeBoolean(s.reveal.isPresent());
        s.reveal.ifPresent(l -> {
            buf.writeInt(l.colour());
            buf.writeEnum(l.style());
            buf.writeEnum(l.edges());
            buf.writeBoolean(l.flatJoins());
            buf.writeEnum(l.width());
        });
        buf.writeBoolean(s.replayed);
    }, b -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        final int format = buf.readVarInt();
        if (format != FORMAT) throw new IllegalArgumentException("a summary of format " + format + " (this version reads " + FORMAT + ")");
        final TargetIdentity identity = TargetIdentity.STREAM_CODEC.decode(b);
        final ResourceLocation file = buf.readResourceLocation();
        final Optional<ResourceLocation> sequence = buf.readBoolean() ? Optional.of(buf.readResourceLocation()) : Optional.empty();
        final boolean released = buf.readBoolean();
        final int ns = count(buf.readVarInt(), MAX_STEPS);
        final List<StepLine> steps = new ArrayList<>(ns);
        for (int i = 0; i < ns; i++) {
            final String id = buf.readUtf(MAX_TEXT);
            final ResourceLocation type = buf.readResourceLocation();
            final StepState state = buf.readEnum(StepState.class);
            final OptionalDouble score = buf.readBoolean() ? OptionalDouble.of(buf.readDouble()) : OptionalDouble.empty();
            final OptionalLong deadline = buf.readBoolean() ? OptionalLong.of(buf.readLong()) : OptionalLong.empty();
            final Optional<CompoundTag> shown = buf.readBoolean() ? Optional.ofNullable((CompoundTag) buf.readNbt(NbtAccounter.unlimitedHeap())) : Optional.empty();
            steps.add(new StepLine(id, type, state, score, deadline, shown));
        }
        final int nn = count(buf.readVarInt(), MAX_NUMBERS);
        final Map<String, Double> numbers = new LinkedHashMap<>();
        for (int i = 0; i < nn; i++) numbers.put(buf.readUtf(MAX_TEXT), buf.readDouble());
        final int np = count(buf.readVarInt(), MAX_PREVIEW);
        final List<PreviewLine> preview = new ArrayList<>(np);
        for (int i = 0; i < np; i++) preview.add(new PreviewLine(buf.readUtf(MAX_TEXT), buf.readDouble()));
        final int nm = count(buf.readVarInt(), MAX_MEMBERS);
        final List<Long> members = new ArrayList<>(nm);
        for (int i = 0; i < nm; i++) members.add(buf.readLong());
        final Optional<Playing> playing = buf.readBoolean()
                ? Optional.of(new Playing(buf.readResourceLocation(), buf.readLong(), buf.readVarInt(), (CompoundTag) buf.readNbt(NbtAccounter.unlimitedHeap())))
                : Optional.empty();
        final Optional<Reveal.Look> reveal = buf.readBoolean()
                ? Optional.of(new Reveal.Look(buf.readInt(), buf.readEnum(Reveal.Style.class), buf.readEnum(Reveal.Edges.class), buf.readBoolean(), buf.readEnum(Reveal.Width.class)))
                : Optional.empty();
        return new Summary(identity, file, sequence, released, steps, numbers, preview, members, playing, reveal, buf.readBoolean());
    });

    private static int count(final int n, final int max) {
        if (n < 0 || n > max) throw new IllegalArgumentException("a summary list of " + n + " (at most " + max + ")");
        return n;
    }
}
