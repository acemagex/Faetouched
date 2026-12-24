package dev.acemagex.stint.record;

import com.mojang.serialization.DynamicOps;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.InputReturn;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One record, as Stint holds it (internal; system mods read it through {@code RecordView} snapshots). Mutable, changed
 * only by the engine on the server thread. Its stored form is docs/api-sketch-0.1.md, 7.1.
 *
 * <p>A step's own state is kept as its stored form ({@code { format, value }}) until its step type reads it, and
 * written back as it was when it could not be read, so a record whose sequence or step type is missing is kept whole.
 */
public final class Rec {

    /** The stored form's format number. */
    public static final int FORMAT = 1;

    public Target target;
    public ResourceLocation file;
    public final Map<String, Double> numbers = new LinkedHashMap<>();
    public long begun;
    public boolean released;
    /**
     * 0.7.0: a blob whose identity block (its first member, which Heddle keeps first) its own carve step took away: the
     * place stays listed as the first member, and nothing else counts it (the index, the guard, the input claim and the
     * summary through {@link #liveMembers}, the still-there check, the harvest, consume, a released copy). Saved as
     * {@code carved_identity}.
     */
    public boolean carvedIdentity;

    /** 0.11.0: the sequence's finish once every step has resolved, under way or waiting; null before. Saved as {@code finish}. */
    public Finish finish;

    /**
     * The target's members less a carved-away identity place (0.7.0) and, once its finish is set up, less the blocks it has
     * taken (0.11.0): what the index, the guard, the claim, the summary, the still-there check and the harvest see.
     */
    public java.util.List<net.minecraft.core.BlockPos> liveMembers() {
        if (finish != null) return finish.live(target.members());
        if (!carvedIdentity || !(target.identity().id() instanceof dev.acemagex.heddle.api.TargetId.AtBlock b)) return target.members();
        final java.util.List<net.minecraft.core.BlockPos> out = new java.util.ArrayList<>(target.members());
        out.remove(b.pos());
        return out;
    }
    public ResourceLocation sequence;
    public final List<Step> steps = new ArrayList<>();
    public final List<Input> inputs = new ArrayList<>();
    /**
     * The props, as opaque stored lines each with its owning step: {@code { step, line }}. 0.1.0 places none and sends
     * none; segment 4 stores Heddle 0.10.0's prop lines here, under the props format below, so a change of line form
     * is a migration rather than a silent reread.
     */
    public final List<CompoundTag> props = new ArrayList<>();
    /** The format of {@link #props}' lines. */
    public static final int PROPS_FORMAT = 1;
    /** A live mechanic's checkpoint, stored form ({@code { format, value }}). */
    public CompoundTag live;
    public Playing playing;
    public Expected expected;
    /** 0.8.0: the game time the sequence's clock runs out, while it runs; and whether it has run out, which its sequence's steps pay for. */
    public OptionalLong clock = OptionalLong.empty();
    public boolean clockOut;

    public Rec(final Target target, final ResourceLocation file, final long begun) {
        this.target = Objects.requireNonNull(target, "target");
        this.file = Objects.requireNonNull(file, "file");
        this.begun = begun;
    }

    public TargetIdentity identity() {
        return target.identity();
    }

    /** A step in a record. */
    public static final class Step {
        public final String id;
        public final ResourceLocation type;
        public StepState state = StepState.PENDING;
        public OptionalDouble score = OptionalDouble.empty();
        /** Game time the step opened; empty while not yet open. */
        public OptionalLong opened = OptionalLong.empty();
        public OptionalLong deadline = OptionalLong.empty();
        public Optional<StepReason> reason = Optional.empty();
        /** The step type's state, stored form; null until the step has one. */
        public CompoundTag data;
        /** The read state, while its type has read it. */
        public Object value;

        public Step(final String id, final ResourceLocation type) {
            this.id = Objects.requireNonNull(id, "id");
            this.type = Objects.requireNonNull(type, "type");
        }
    }

    /** Stacks a step drew; since 0.14.0 with the input's name, saved as {@code name}. */
    public record Input(ItemStack stack, String step, InputReturn returns, Optional<String> name) {
        public Input {
            stack = stack.copy();
        }

        /** Of an input with no name (every one before 0.14.0). */
        public Input(final ItemStack stack, final String step, final InputReturn returns) {
            this(stack, step, returns, Optional.empty());
        }
    }

    /** 0.14.0: being paid out this moment, so a touch from inside that does not pay it again. Never saved. */
    public boolean paying;

    /** 0.17.0: whom it pays while it does; null otherwise. Never saved. */
    public UUID payee;

    /** 0.17.0: what it pays with could not be taken, as its yield said while it paid. Never saved. */
    public boolean unpaid;

    /** 0.14.0: the workpiece that was given back with this record on it, inputs and all: once it no longer stands, they are not dropped
     * too. Null for none, and again when it did not go after all. Never saved. */
    public net.minecraft.world.level.block.entity.BlockEntity carried;

    /** 0.14.0: how often a stint began on this record since it was read, so a paying sees one begun meanwhile. Never saved. */
    public int plays;

    /** A choreography not yet over. */
    public record Playing(ResourceLocation id, long start, int ticks, CompoundTag params) { }

    /**
     * A finish (0.11.0, docs/api-sketch-0.11.md, section 4): the members still to go, in the order they go, and those that
     * would not break. The record's target never changes, so its size stays what it was for every yield.
     */
    public static final class Finish {
        public final List<net.minecraft.core.BlockPos> left = new ArrayList<>();
        public final List<net.minecraft.core.BlockPos> refused = new ArrayList<>();
        /** How many members there were; how many have had their turn. */
        public int count;
        public int turns;
        /** Whether the light has started; when; and when the first block goes (game times). */
        public boolean begun;
        public long light;
        public long from;
        /** Whether the first block's sound has played. */
        public boolean sounded;
        /** Not saved: it could not go on a tick ago (nobody there, a chunk not loaded, just read): it resumes from where it was. */
        public boolean paused = true;

        List<net.minecraft.core.BlockPos> live(final List<net.minecraft.core.BlockPos> members) {
            final java.util.Set<net.minecraft.core.BlockPos> in = new java.util.HashSet<>(left);
            in.addAll(refused);
            return members.stream().filter(in::contains).toList();
        }

        CompoundTag save() {
            final CompoundTag t = new CompoundTag();
            t.putLongArray("left", left.stream().mapToLong(net.minecraft.core.BlockPos::asLong).toArray());
            t.putLongArray("refused", refused.stream().mapToLong(net.minecraft.core.BlockPos::asLong).toArray());
            t.putInt("count", count);
            t.putInt("turns", turns);
            t.putBoolean("begun", begun);
            t.putLong("light", light);
            t.putLong("from", from);
            t.putBoolean("sounded", sounded);
            return t;
        }

        static Finish load(final CompoundTag t) {
            final Finish f = new Finish();
            for (final long m : t.getLongArray("left")) f.left.add(net.minecraft.core.BlockPos.of(m));
            for (final long m : t.getLongArray("refused")) f.refused.add(net.minecraft.core.BlockPos.of(m));
            f.count = t.getInt("count");
            f.turns = t.getInt("turns");
            f.begun = t.getBoolean("begun");
            f.light = t.getLong("light");
            f.from = t.getLong("from");
            f.sounded = t.getBoolean("sounded");
            return f;
        }
    }

    // ---- the stored form ------------------------------------------------------------------------------------------

    /** Writes the stored form; {@code ops} must be registry-aware (item stacks). */
    public CompoundTag save(final DynamicOps<Tag> ops) {
        final CompoundTag t = new CompoundTag();
        t.put("target", Target.CODEC.encodeStart(NbtOps.INSTANCE, target).getOrThrow());
        t.putString("file", file.toString());
        if (!numbers.isEmpty()) {
            final CompoundTag n = new CompoundTag();
            numbers.forEach(n::putDouble);
            t.put("numbers", n);
        }
        t.putLong("begun", begun);
        if (carvedIdentity) t.putBoolean("carved_identity", true);
        if (released) {
            t.putBoolean("released", true);
            return t;
        }
        if (sequence != null) t.putString("sequence", sequence.toString());
        final ListTag steps = new ListTag();
        for (final Step s : this.steps) {
            final CompoundTag st = new CompoundTag();
            st.putString("id", s.id);
            st.putString("type", s.type.toString());
            st.putString("state", s.state.name().toLowerCase(Locale.ROOT));
            s.score.ifPresent(v -> st.putDouble("score", v));
            s.opened.ifPresent(v -> st.putLong("opened", v));
            s.deadline.ifPresent(v -> st.putLong("deadline", v));
            s.reason.ifPresent(r -> st.putString("reason", r.name().toLowerCase(Locale.ROOT)));
            if (s.data != null) st.put("data", s.data.copy());
            steps.add(st);
        }
        t.put("steps", steps);
        if (!inputs.isEmpty()) {
            final ListTag in = new ListTag();
            for (final Input i : inputs) {
                final CompoundTag it = new CompoundTag();
                it.put("stack", ItemStack.CODEC.encodeStart(ops, i.stack()).getOrThrow());
                it.putString("step", i.step());
                it.putString("returns", i.returns().name().toLowerCase(Locale.ROOT));
                i.name().ifPresent(n -> it.putString("name", n));
                in.add(it);
            }
            t.put("inputs", in);
        }
        if (!props.isEmpty()) {
            final ListTag p = new ListTag();
            for (final CompoundTag line : props) p.add(line.copy());
            t.put("props", p);
            t.putInt("props_format", PROPS_FORMAT);
        }
        if (live != null) t.put("live", live.copy());
        if (playing != null) {
            final CompoundTag p = new CompoundTag();
            p.putString("id", playing.id().toString());
            p.putLong("start", playing.start());
            p.putInt("ticks", playing.ticks());
            p.put("params", playing.params().copy());
            t.put("playing", p);
        }
        if (expected != null) t.put("expected", expected.save());
        clock.ifPresent(v -> t.putLong("clock", v));
        if (clockOut) t.putBoolean("clock_out", true);
        if (finish != null) t.put("finish", finish.save());
        return t;
    }

    /** Reads the stored form; throws {@link IllegalArgumentException} with the reason when it cannot. */
    public static Rec load(final CompoundTag t, final DynamicOps<Tag> ops) {
        final Target target = Target.CODEC.parse(NbtOps.INSTANCE, t.get("target")).getOrThrow(IllegalArgumentException::new);
        final ResourceLocation file = location(t.getString("file"), "file");
        final Rec r = new Rec(target, file, t.getLong("begun"));
        final CompoundTag n = t.getCompound("numbers");
        for (final String k : n.getAllKeys()) r.numbers.put(k, n.getDouble(k));
        r.carvedIdentity = t.getBoolean("carved_identity");
        if (t.getBoolean("released")) {
            r.released = true;
            return r;
        }
        r.sequence = location(t.getString("sequence"), "sequence");
        for (final Tag e : t.getList("steps", Tag.TAG_COMPOUND)) {
            final CompoundTag st = (CompoundTag) e;
            final Step s = new Step(st.getString("id"), location(st.getString("type"), "a step's type"));
            s.state = StepState.valueOf(st.getString("state").toUpperCase(Locale.ROOT));
            if (st.contains("score", Tag.TAG_ANY_NUMERIC)) s.score = OptionalDouble.of(st.getDouble("score"));
            if (st.contains("opened", Tag.TAG_ANY_NUMERIC)) s.opened = OptionalLong.of(st.getLong("opened"));
            if (st.contains("deadline", Tag.TAG_ANY_NUMERIC)) s.deadline = OptionalLong.of(st.getLong("deadline"));
            if (st.contains("reason", Tag.TAG_STRING)) s.reason = Optional.of(StepReason.valueOf(st.getString("reason").toUpperCase(Locale.ROOT)));
            if (st.contains("data", Tag.TAG_COMPOUND)) s.data = st.getCompound("data").copy();
            r.steps.add(s);
        }
        for (final Tag e : t.getList("inputs", Tag.TAG_COMPOUND)) {
            final CompoundTag it = (CompoundTag) e;
            final ItemStack stack = ItemStack.CODEC.parse(ops, it.get("stack")).getOrThrow(IllegalArgumentException::new);
            r.inputs.add(new Input(stack, it.getString("step"), InputReturn.valueOf(it.getString("returns").toUpperCase(Locale.ROOT)),
                    it.contains("name", Tag.TAG_STRING) ? Optional.of(it.getString("name")) : Optional.empty()));
        }
        if (t.contains("props", Tag.TAG_LIST) && t.getInt("props_format") > PROPS_FORMAT) throw new IllegalArgumentException("props of format " + t.getInt("props_format") + " (this version reads " + PROPS_FORMAT + ")");
        for (final Tag e : t.getList("props", Tag.TAG_COMPOUND)) r.props.add(((CompoundTag) e).copy());
        if (t.contains("live", Tag.TAG_COMPOUND)) r.live = t.getCompound("live").copy();
        if (t.contains("playing", Tag.TAG_COMPOUND)) {
            final CompoundTag p = t.getCompound("playing");
            r.playing = new Playing(location(p.getString("id"), "a choreography"), p.getLong("start"), p.getInt("ticks"), p.getCompound("params").copy());
        }
        if (t.contains("expected", Tag.TAG_COMPOUND)) r.expected = Expected.load(t.getCompound("expected"));
        if (t.contains("clock", Tag.TAG_ANY_NUMERIC)) r.clock = OptionalLong.of(t.getLong("clock"));
        r.clockOut = t.getBoolean("clock_out");
        if (t.contains("finish", Tag.TAG_COMPOUND)) r.finish = Finish.load(t.getCompound("finish"));
        return r;
    }

    private static ResourceLocation location(final String s, final String what) {
        final ResourceLocation rl = ResourceLocation.tryParse(s);
        if (rl == null || s.isEmpty()) throw new IllegalArgumentException(what + " is not an ID: \"" + s + "\"");
        return rl;
    }
}
