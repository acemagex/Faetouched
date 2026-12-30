package dev.acemagex.stint.step;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.BreakResult;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.CellWorld;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.work.Workpiece;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * {@code stint:carve} (0.7.0, docs/carving-and-tracing.md): chips a workpiece cell by cell around a guide named in
 * data. At resolution 16 the target is one {@code stint:workpiece} block, its grid the block entity's; at resolution 1
 * the target's own blocks are the cells, each removed through Heddle's no-tool break. Chips come from the holder's held
 * attack on the client half's body or cells volume, carried in Heddle's held samples and handed here by
 * {@link CarvePicks} as a server-only act; the server replays them with Heddle's {@link CellReplay} and Stint's cube rule
 * ({@link Carving}), never trusting the client further. A chip that takes a guide cell fails the step at once, with
 * nothing said before (the author's 94 A: "the player should be able to mess up their staff and ruin it without
 * warning"); the step passes, scoring 1, once no cell outside the guide shares a face with it ("until it is free").
 */
public final class CarveStep implements StepType<CarveStep.Settings, CarveStep.State, CarveStep.Chips> {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "carve");
    /** Heddle's test handler's bounds (suite/heddle/docs/scenes-picking-and-effects.md): a chip within 4 cells of its sample's hit; 200 chips a second. */
    public static final CellReplay.ReplayLimits LIMITS = new CellReplay.ReplayLimits(4, 200);
    public static final ResourceLocation BREAK_CAUSE = ID;
    /** The body's key, and its pick volume's, in the scene {@code stint:carve}. */
    public static final String VOLUME = "workpiece";
    /** At most this many boxes in a guide. */
    public static final int MAX_BOXES = 32;
    /** The largest coordinate a box may name: one block at 16, Stint's blob ceiling at 1. */
    public static final int MAX_COORD = 64;

    private static final Set<String> KEYS = Set.of("resolution", "guide", "look");
    private static final Set<String> GUIDE_KEYS = Set.of("boxes", "blocks", "pattern", "workpiece");
    private static final Set<String> LOOK_KEYS = Set.of("side", "end", "guide_colour");

    /** The body's look: two sprites of the block atlas and the guide's colour (resolution 16). */
    public record Look(ResourceLocation side, ResourceLocation end, int guideArgb) {
        public static final Look DEFAULT = new Look(ResourceLocation.withDefaultNamespace("block/stripped_oak_log"),
                ResourceLocation.withDefaultNamespace("block/stripped_oak_log_top"), 0xFFE8B040);
    }

    /**
     * {@code blocks}: a block's ID or a tag ({@code #...}); at resolution 1, its members are guide cells. At 16 the guide may
     * instead be a saved pattern: the one named, or the one the workpiece itself names (docs/carving-and-tracing.md).
     */
    public record Settings(int resolution, List<int[]> boxes, Optional<ResourceLocation> guideBlock, Optional<TagKey<Block>> guideTag,
                           Optional<ResourceLocation> pattern, boolean ofWorkpiece, Look look) {
        public Settings {
            boxes = List.copyOf(boxes);
        }

        /** Whether the guide is a pattern's cells. */
        public boolean patterned() {
            return pattern.isPresent() || ofWorkpiece;
        }
    }

    /**
     * The step's state: the workpiece's grid ID when the step began (resolution 16; 0 at 1), the guide's cells then,
     * guide cells lost (the ruin), chips kept, and at resolution 1 a bit per member carved away. A pattern's cells as they
     * were when the step began ({@code guide}), so a pattern saved again or removed changes no carving under way.
     */
    public record State(long grid, int guideCells, int lost, int chips, long removed, List<Long> members, List<String> blocks, Optional<CellMask> guide) {
        public static final State NONE = new State(0, 0, 0, 0, 0, List.of(), List.of(), Optional.empty());
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("grid", 0L).forGetter(State::grid),
                Codec.INT.optionalFieldOf("guide", 0).forGetter(State::guideCells),
                Codec.INT.optionalFieldOf("lost", 0).forGetter(State::lost),
                Codec.INT.optionalFieldOf("chips", 0).forGetter(State::chips),
                Codec.LONG.optionalFieldOf("removed", 0L).forGetter(State::removed),
                Codec.LONG.listOf().optionalFieldOf("members", List.of()).forGetter(State::members),
                Codec.STRING.listOf().optionalFieldOf("blocks", List.of()).forGetter(State::blocks),
                CellMask.CODEC.optionalFieldOf("guide_cells").forGetter(State::guide)).apply(i, State::new));

        State with(final long g, final int lost2, final int chips2, final long removed2) {
            return new State(g, guideCells, lost2, chips2, removed2, members, blocks, guide);
        }

        /** Resolution 1: the target's members as they were when the step began (the record's own shrink as blocks are carved). */
        List<BlockPos> original() {
            return members.stream().map(BlockPos::of).toList();
        }
    }

    /** Resolution 1's bounds: a 3x3x3 chip takes up to 27 blocks (a plane is refused there), so 20 chips a second at most. */
    public static final CellReplay.ReplayLimits BLOCK_LIMITS = new CellReplay.ReplayLimits(4, 20);

    /**
     * One held sample carrying chips, from {@link CarvePicks}: server-only, never read from a client. {@code refused}: the
     * replay adds each chip it refuses, with its reason, so the caller can say it (0.7.2, B-190).
     */
    public record Chips(PickSample sample, CellReplay.StrokeTally tally, Vec3 eye, double reach, List<CellReplay.Refusal> refused) { }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> State.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Chips> NO_WIRE = StreamCodec.of(
            (buf, c) -> { throw new UnsupportedOperationException("stint:carve's chips are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("stint:carve takes no act from a client"); });

    /** Test only: refusals by reason, per record key (the rows read them); filled only under the test switch. */
    public static final java.util.Map<String, java.util.Map<CellReplay.Reason, Integer>> TEST_REFUSED = new java.util.concurrent.ConcurrentHashMap<>();

    // ---- settings ------------------------------------------------------------------------------------------------

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:carve", in.json(), in.rules());
            j.only(KEYS);
            if (!j.has("resolution")) throw new IllegalArgumentException("stint:carve: \"resolution\" is required: 16 (a workpiece block) or 1 (the target's own blocks)");
            final int res = j.integer("resolution", 16, 1, 16);
            if (res != 1 && res != 16) throw new IllegalArgumentException("stint:carve: \"resolution\" is 16 or 1, not " + res);
            final JsonElement g = in.json().get("guide");
            if (g == null || !g.isJsonObject()) throw new IllegalArgumentException("stint:carve: \"guide\" is required: { \"boxes\"?, \"blocks\"? }");
            final JsonObject guide = g.getAsJsonObject();
            for (final String k : guide.keySet()) if (!GUIDE_KEYS.contains(k)) throw new IllegalArgumentException("stint:carve: \"guide\" has no key \"" + k + "\"");
            final boolean patterned = guide.has("pattern") || guide.has("workpiece");
            if (!patterned && !guide.has("boxes") && !guide.has("blocks")) throw new IllegalArgumentException("stint:carve: \"guide\" names \"boxes\", \"blocks\" or both, or a \"pattern\", or \"workpiece\"");
            if (patterned && guide.size() != 1) throw new IllegalArgumentException("stint:carve: \"guide.pattern\" and \"guide.workpiece\" each stand alone");
            if (patterned && res != 16) throw new IllegalArgumentException("stint:carve: a pattern is a guide for resolution 16 (a workpiece)");
            final Optional<ResourceLocation> pattern = guide.has("pattern") ? new Json("stint:carve guide", guide, in.rules()).id("pattern") : Optional.empty();
            if (guide.has("workpiece") && !guide.get("workpiece").equals(new com.google.gson.JsonPrimitive(true))) {
                throw new IllegalArgumentException("stint:carve: \"guide.workpiece\" is true (the pattern the workpiece names), or left out");
            }
            final List<int[]> boxes = boxes(guide.get("boxes"), res);
            Optional<ResourceLocation> block = Optional.empty();
            Optional<TagKey<Block>> tag = Optional.empty();
            if (guide.has("blocks")) {
                if (res != 1) throw new IllegalArgumentException("stint:carve: \"guide.blocks\" is for resolution 1 (the target's own blocks)");
                final String s = guide.get("blocks").isJsonPrimitive() && guide.get("blocks").getAsJsonPrimitive().isString() ? guide.get("blocks").getAsString() : null;
                if (s == null) throw new IllegalArgumentException("stint:carve: \"guide.blocks\" is a block's ID or a #tag");
                if (s.startsWith("#")) {
                    final ResourceLocation t = ResourceLocation.tryParse(s.substring(1));
                    if (t == null) throw new IllegalArgumentException("stint:carve: \"guide.blocks\" is no tag: " + s);
                    tag = Optional.of(TagKey.create(Registries.BLOCK, t));
                } else {
                    final ResourceLocation b = ResourceLocation.tryParse(s);
                    if (b == null) throw new IllegalArgumentException("stint:carve: \"guide.blocks\" is no block ID: " + s);
                    block = Optional.of(b);
                }
            }
            Look look = Look.DEFAULT;
            if (in.json().has("look")) {
                if (res != 16) throw new IllegalArgumentException("stint:carve: \"look\" is for resolution 16 (a drawn body)");
                if (!in.json().get("look").isJsonObject()) throw new IllegalArgumentException("stint:carve: \"look\" is an object");
                final Json l = new Json("stint:carve look", in.json().getAsJsonObject("look"), in.rules());
                l.only(LOOK_KEYS);
                look = new Look(l.id("side").orElse(Look.DEFAULT.side()), l.id("end").orElse(Look.DEFAULT.end()), l.argb("guide_colour", Look.DEFAULT.guideArgb()));
            }
            return DataResult.success(new Settings(res, boxes, block, tag, pattern, guide.has("workpiece"), look));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    static List<int[]> boxes(final JsonElement e, final int res) {
        final List<int[]> out = new ArrayList<>();
        if (e == null) return out;
        if (!e.isJsonArray()) throw new IllegalArgumentException("stint:carve: \"guide.boxes\" is a list of [x0, y0, z0, x1, y1, z1]");
        final JsonArray arr = e.getAsJsonArray();
        if (arr.size() > MAX_BOXES) throw new IllegalArgumentException("stint:carve: a guide holds at most " + MAX_BOXES + " boxes, not " + arr.size());
        final int max = res == 16 ? 16 : MAX_COORD;
        for (final JsonElement b : arr) {
            if (!b.isJsonArray() || b.getAsJsonArray().size() != 6) throw new IllegalArgumentException("stint:carve: a guide box is [x0, y0, z0, x1, y1, z1], not " + b);
            final int[] v = new int[6];
            for (int i = 0; i < 6; i++) {
                final JsonElement n = b.getAsJsonArray().get(i);
                if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || n.getAsDouble() != Math.rint(n.getAsDouble())) {
                    throw new IllegalArgumentException("stint:carve: a guide box holds whole numbers, not " + b);
                }
                v[i] = n.getAsInt();
            }
            for (int a = 0; a < 3; a++) {
                if (v[a] < 0 || v[a] >= v[a + 3] || v[a + 3] > max) {
                    throw new IllegalArgumentException("stint:carve: a guide box runs from 0 to " + max + " on each axis, its low side below its high side (half-open), not " + b);
                }
            }
            out.add(v);
        }
        return out;
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    /** 0.14.0: a workpiece's cells are its own wherever it stands; a carving of real blocks stays with them. */
    @Override
    public Optional<State> moved(final Settings settings, final State state, final net.minecraft.core.Vec3i by) {
        return state.members().isEmpty() ? Optional.of(state) : Optional.empty();
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Chips> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Chips> actType() {
        return Chips.class;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.END_WITH_SCORE, OnFail.FAIL_STINT);
    }

    @Override
    public Component failText(final Settings settings) {
        return Component.translatable("stint.failed.carve");
    }

    // ---- the workpiece at each resolution --------------------------------------------------------------------------

    /** What the step carves: the grid (the block entity's own at 16, a fresh one from the members at 1), its guide, its place. */
    record Piece(CellGrid grid, CellMask guide, BlockPos origin, Workpiece.Entity entity, List<BlockPos> members) { }

    /** Where a grid's corner stands: on the top face of the block under its origin, the pose's pivot (0.5, 0, 0.5) on it. */
    public static Anchor at(final BlockPos origin) {
        return new Anchor.Face(origin.below(), Direction.UP, 0.5F, 0.5F);
    }

    public static final PropPose POSE = PropPose.DEFAULT;

    /** 0.24.0, as the author decided on 2026-12-25: a cut is made with the right tool in hand, every one of them. */
    @Override
    public boolean handAtEveryAct() {
        return true;
    }

    /**
     * Where a workpiece's grid stands: a single one's as any grid; a tall one's on its lower block's own top, let down a
     * block. Heddle measures a hit's reach at the anchor's face, and from the floor under a two-block log the hits on its
     * upper block would be out of reach of a player standing a few blocks above that floor.
     */
    public static Anchor at(final BlockPos origin, final boolean tall) {
        return tall ? new Anchor.Face(origin, Direction.UP, 0.5F, 0.5F) : at(origin);
    }

    /** The pose that goes with {@link #at(BlockPos, boolean)}. */
    public static PropPose pose(final boolean tall) {
        return tall ? POSE.withOffset(new Vec3(0, -1, 0)) : POSE;
    }

    /** Whether a grid at resolution 16 is a tall workpiece's. */
    public static boolean tall(final CellGrid grid) {
        return grid.resolution() == Workpiece.RESOLUTION && grid.ny() > Workpiece.RESOLUTION;
    }

    /** The lowest corner of a set of blocks. */
    public static BlockPos origin(final List<BlockPos> members) {
        int x = Integer.MAX_VALUE;
        int y = Integer.MAX_VALUE;
        int z = Integer.MAX_VALUE;
        for (final BlockPos p : members) {
            x = Math.min(x, p.getX());
            y = Math.min(y, p.getY());
            z = Math.min(z, p.getZ());
        }
        return new BlockPos(x, y, z);
    }

    /** The grid's size at resolution 1: the members' bounding box. */
    public static int[] size(final List<BlockPos> members, final BlockPos origin) {
        int x = 0;
        int y = 0;
        int z = 0;
        for (final BlockPos p : members) {
            x = Math.max(x, p.getX() - origin.getX() + 1);
            y = Math.max(y, p.getY() - origin.getY() + 1);
            z = Math.max(z, p.getZ() - origin.getZ() + 1);
        }
        return new int[] {x, y, z};
    }

    /** A resolution-1 grid's identity: the record's own, so the server and every client name the same grid. */
    public static long blocksGridId(final String recordKey) {
        long h = 1125899906842597L;
        for (int i = 0; i < recordKey.length(); i++) h = 31 * h + recordKey.charAt(i);
        return h;
    }

    /**
     * A resolution-1 grid of the members: a cell solid while its member was not carved away and its block still stands
     * (not air). Shared with the client half, which builds the same grid from what its world shows.
     */
    public static CellGrid blocksGrid(final String recordKey, final List<BlockPos> members, final long removed, final java.util.function.Predicate<BlockPos> standing) {
        final BlockPos o = origin(members);
        final int[] n = size(members, o);
        final CellGrid g = CellGrid.empty(1, n[0], n[1], n[2]);
        final IntArrayList on = new IntArrayList();
        for (int i = 0; i < members.size(); i++) {
            if (i < 64 && (removed & (1L << i)) != 0) continue;
            final BlockPos p = members.get(i);
            if (standing.test(p)) on.add(g.index(p.getX() - o.getX(), p.getY() - o.getY(), p.getZ() - o.getZ()));
        }
        g.add(on);
        return CellGrid.of(new CellSnapshot(blocksGridId(recordKey), 0, g.mask()));
    }

    /**
     * Resolution 1: whether a member still stands, its own block (the one it was when the step began) and no other, so a
     * chip never takes a block that was never the target's (a member mined in creative and its place filled again); with
     * no blocks recorded (before the step began) any block but air.
     */
    public static java.util.function.Predicate<BlockPos> standing(final List<BlockPos> members, final List<String> blocks,
                                                                  final java.util.function.Function<BlockPos, BlockState> world) {
        if (blocks.size() != members.size()) return p -> !world.apply(p).isAir();
        final java.util.Map<BlockPos, String> own = new java.util.HashMap<>();
        for (int i = 0; i < members.size(); i++) own.put(members.get(i), blocks.get(i));
        return p -> {
            final String b = own.get(p);
            final BlockState st = world.apply(p);
            // never air, even when air was recorded (a carved place, after an operator's reset, begun on again)
            return b != null && !st.isAir() && blockKey(st).equals(b);
        };
    }

    /** A block's ID as text, as the state records it. */
    static String blockKey(final BlockState st) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
    }

    /** The guide at resolution 1: its boxes in blocks from the origin, and the members of its blocks. */
    static CellMask blocksGuide(final Settings s, final List<BlockPos> members, final BlockPos o, final int[] n, final ServerLevel level) {
        final IntArrayList extra = new IntArrayList();
        if (s.guideBlock().isPresent() || s.guideTag().isPresent()) {
            final CellGrid layout = CellGrid.empty(1, n[0], n[1], n[2]);
            for (final BlockPos p : members) {
                final BlockState st = level.getBlockState(p);
                final boolean is = s.guideTag().map(st::is).orElse(false)
                        || s.guideBlock().map(b -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).equals(b)).orElse(false);
                if (is) extra.add(layout.index(p.getX() - o.getX(), p.getY() - o.getY(), p.getZ() - o.getZ()));
            }
        }
        return Carving.guide(1, n[0], n[1], n[2], s.boxes(), extra);
    }

    /** The pattern a patterned step is to carve: the one its data names, or the workpiece's. */
    private static Optional<ResourceLocation> patternOf(final Settings s, final Workpiece.Entity e) {
        return s.ofWorkpiece() ? e.pattern() : s.pattern();
    }

    /** The guide at resolution 16: the cells the step began with, else the pattern's as it stands, else the boxes; empty when the pattern is unknown or of another size. */
    private static Optional<CellMask> guide(final Settings s, final State st, final Workpiece.Entity e) {
        final CellGrid g = e.grid();
        if (!s.patterned()) return Optional.of(Carving.guide(16, g.nx(), g.ny(), g.nz(), s.boxes(), IntList.of()));
        return st.guide().or(() -> patternOf(s, e).flatMap(dev.acemagex.stint.pattern.Patterns::get).map(dev.acemagex.stint.pattern.PatternFile::cells)).filter(m -> m.fits(g));
    }

    /** The cells a step would carve a workpiece to, were it to begin now; none at resolution 1, or when it could not begin (0.20.0). */
    public static Optional<CellMask> guideNow(final Settings s, final Workpiece.Entity e) {
        return s.resolution() == Workpiece.RESOLUTION ? guide(s, State.NONE, e) : Optional.empty();
    }

    static Optional<Piece> piece(final StepContext<Settings, State> ctx) {
        final Settings s = ctx.settings();
        final List<BlockPos> members = ctx.record().target().members();
        if (members.isEmpty()) return Optional.empty();
        final ServerLevel level = ctx.level();
        if (s.resolution() == 16) {
            final BlockPos pos = members.get(0);
            final Optional<Workpiece.Entity> e = level.isLoaded(pos) ? Workpiece.whole(level, members) : Optional.empty();
            if (e.isEmpty()) return Optional.empty();
            final CellGrid g = e.get().grid();
            final Optional<CellMask> guide = guide(s, ctx.state(), e.get());
            return guide.map(m -> new Piece(g, m, pos, e.get(), members));
        }
        // the members as they were when the step began (the record's list shrinks as blocks are carved away)
        final List<BlockPos> all = ctx.state().members().isEmpty() ? members : ctx.state().original();
        if (all.size() > 64) return Optional.empty();
        for (final BlockPos p : all) if (!level.isLoaded(p)) return Optional.empty();
        final BlockPos o = origin(all);
        final int[] n = size(all, o);
        if ((long) n[0] * n[1] * n[2] > CellGrid.MAX_CELLS || n[0] > CellGrid.MAX_SIDE || n[1] > CellGrid.MAX_SIDE || n[2] > CellGrid.MAX_SIDE) return Optional.empty();
        final CellGrid g = blocksGrid(ctx.record().identity().asKey(), all, ctx.state().removed(), standing(all, ctx.state().blocks(), level::getBlockState));
        return Optional.of(new Piece(g, blocksGuide(s, all, o, n, level), o, null, all));
    }

    // ---- the step --------------------------------------------------------------------------------------------------

    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        final Settings s = ctx.settings();
        final List<BlockPos> members = ctx.record().target().members();
        if (s.resolution() == 16) {
            final Optional<Workpiece.Entity> e = Workpiece.whole(ctx.level(), members);
            if (e.isEmpty()) return Optional.of(Component.translatable("stint.carve.no_workpiece"));
            if (s.patterned()) {
                final Optional<ResourceLocation> id = patternOf(s, e.get());
                final Optional<CellMask> cells = id.flatMap(dev.acemagex.stint.pattern.Patterns::get).map(dev.acemagex.stint.pattern.PatternFile::cells);
                if (cells.isEmpty()) return Optional.of(Component.translatable("stint.carve.no_pattern", id.map(ResourceLocation::toString).orElse("-")));
                if (!cells.get().fits(e.get().grid())) return Optional.of(Component.translatable("stint.carve.pattern_size", id.get().toString()));
            }
        }
        if (s.resolution() == 1 && (members.isEmpty() || members.size() > 64)) return Optional.of(Component.translatable("stint.carve.no_blocks"));
        final Optional<Piece> p = piece(ctx);
        if (p.isEmpty()) return Optional.of(Component.translatable(s.resolution() == 1 ? "stint.carve.no_blocks" : "stint.begin.move_closer"));
        final int guide = p.get().guide().count();
        if (guide == 0) return Optional.of(Component.translatable("stint.carve.no_guide"));
        // a workpiece already missing guide cells is ruined before it begins (resolution 16: the guide is its boxes)
        if (s.resolution() == 16 && Carving.guideLeft(p.get().grid(), p.get().guide()) != guide) return Optional.of(Component.translatable("stint.carve.ruined"));
        return Optional.empty();
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final Optional<Piece> p = piece(ctx);
        if (p.isEmpty()) return;
        final Piece piece = p.get();
        final boolean blocks = ctx.settings().resolution() == 1;
        final List<Long> members = blocks ? piece.members().stream().map(BlockPos::asLong).toList() : List.of();
        final List<String> own = blocks ? piece.members().stream()
                .map(m -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ctx.level().getBlockState(m).getBlock()).toString()).toList() : List.of();
        ctx.state(new State(ctx.settings().resolution() == 16 ? piece.grid().id() : 0, Carving.guideLeft(piece.grid(), piece.guide()), 0, 0, 0, members, own,
                ctx.settings().patterned() ? Optional.of(piece.guide()) : Optional.empty()));
        ctx.touch();
        if (Carving.free(piece.grid(), piece.guide())) ctx.pass(1);
    }

    @Override
    public void act(final StepAct<Settings, State, Chips> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final Chips chips = act.act();
        final Optional<Piece> p = piece(ctx);
        if (p.isEmpty()) return;
        final Piece piece = p.get();
        State st = ctx.state();
        if (ctx.settings().resolution() == 16 && piece.grid().id() != st.grid()) {
            // the workpiece was replaced under the step (placed again: a whole one, a new identity): carving goes on on the
            // new one, never as a ruin (no remains, nothing consumed; the analyst's check, finding 8)
            LOG.warn("Stint: {}'s workpiece was replaced under its carve step: carving goes on on the new one", ctx.record().identity().asKey());
            st = st.with(piece.grid().id(), st.lost(), st.chips(), st.removed());
            ctx.state(st);
        }
        final boolean tall = tall(piece.grid());
        final Optional<CellWorld> where = HeddleApi.targets().cellWorld(ctx.level().getServer(), ctx.record().identity(), at(piece.origin(), tall), pose(tall), ctx.settings().resolution());
        if (where.isEmpty()) return;
        final CellGrid grid = piece.grid();
        // the replay removes the cells it keeps from this grid as it goes (the workpiece's own, at 16)
        final CellReplay.Replayed done = CellReplay.replay(grid, chips.sample(), where.get(), chips.eye(), chips.reach(),
                ctx.settings().resolution() == 16 ? LIMITS : BLOCK_LIMITS, chips.tally(),
                // planing is for a workpiece's cells only: at resolution 1 a plane would break a whole layer of real blocks
                chip -> ctx.settings().resolution() == 1 && Carving.plane(chip.tag()) ? IntList.of() : Carving.cells(grid, chip));
        chips.refused().addAll(done.refused());
        if (dev.acemagex.stint.Stint.TEST) {
            final java.util.Map<CellReplay.Reason, Integer> m = TEST_REFUSED.computeIfAbsent(ctx.record().identity().asKey(), k -> new java.util.EnumMap<>(CellReplay.Reason.class));
            for (final CellReplay.Refusal f : done.refused()) m.merge(f.reason(), 1, Integer::sum);
        }
        final CellChanges c = done.changes();
        final int kept = chips.sample().chips().size() - done.refused().size();
        if (c.isEmpty()) {
            if (kept > 0) ctx.state(st.with(st.grid(), st.lost(), st.chips() + kept, st.removed()));
            ctx.touch();
            return;
        }
        long removed = st.removed();
        IntList along = IntList.of();
        if (piece.entity() != null) {
            piece.entity().changed(c);
        } else {
            final Broken broken = breakBlocks(ctx, piece, c.removed(), removed);
            removed = broken.removed();
            along = broken.along();
            grid.remove(along);
        }
        final int hits = Carving.guideHits(piece.guide(), c.removed());
        final int lost = hits + Carving.guideHits(piece.guide(), along);
        ctx.state(st.with(st.grid(), st.lost() + lost, st.chips() + kept, removed));
        ctx.touch();
        if (lost > 0) {
            // the author's 94 A: any staff cell chipped away ruins it, with nothing said before
            ctx.fail(0);
            return;
        }
        if (Carving.free(grid, piece.guide())) ctx.pass(1);
    }

    /**
     * Resolution 1: each removed cell's member broken through Heddle with no tool, its drops collected and thrown away
     * (carved material is consumed); a block that will not break stays. Broken members leave the record's target, so its
     * still-there check and harvest see only what is left (the analyst's check, 7b).
     *
     * <p>One break can take another member with it: the other half of a door or of a tall plant, or what hung on the block.
     * Whether that one was in the chip too or not, it is gone from the target as well, and counts as carved.
     */
    static Broken breakBlocks(final StepContext<Settings, State> ctx, final Piece piece, final IntList cells, final long removedBefore) {
        long removed = removedBefore;
        final CellGrid g = piece.grid();
        final ServerPlayer player = ctx.player().orElse(null);
        // every member still there before any of these breaks, since one break can take the next one's block
        final BlockState[] stood = new BlockState[piece.members().size()];
        for (int m = 0; m < stood.length; m++) {
            final int cell = cellOf(piece, m);
            if (cell >= 0 && (g.solid(cell) || cells.contains(cell))) stood[m] = ctx.level().getBlockState(piece.members().get(m));
        }
        final boolean[] carved = new boolean[stood.length];
        for (int i = 0; i < cells.size(); i++) {
            final int cell = cells.getInt(i);
            final BlockPos pos = piece.origin().offset(g.x(cell), g.y(cell), g.z(cell));
            final int m = piece.members().indexOf(pos);
            if (m < 0 || stood[m] == null || gone(ctx.level(), pos, stood[m])) continue;
            // as it is now: a break beside it may have made another block of it, as a vine's new tip is
            final BlockState was = ctx.level().getBlockState(pos);
            if (player != null) {
                final BreakResult r = HeddleApi.actions().breakBlock(player, pos, BreakRequest.of(BREAK_CAUSE).noTool().anyDistance().collectDrops());
                if (ctx.level().getBlockState(pos).is(was.getBlock())) LOG.debug("Stint: carve could not break {} ({})", pos, r);
            } else {
                ctx.level().destroyBlock(pos, false);
            }
            // carved away once its own block no longer stands there, as standing() has it: a waterlogged one leaves its water, not air
            carved[m] = !ctx.level().getBlockState(pos).is(was.getBlock());
        }
        final List<BlockPos> gone = new ArrayList<>();
        final IntArrayList along = new IntArrayList();
        for (int m = 0; m < stood.length; m++) {
            final BlockPos pos = piece.members().get(m);
            if (stood[m] == null || !carved[m] && !gone(ctx.level(), pos, stood[m])) continue;
            if (m < 64) removed |= 1L << m;
            gone.add(pos);
            if (!cells.contains(cellOf(piece, m))) along.add(cellOf(piece, m));
        }
        if (!gone.isEmpty()) ctx.dropMembers(gone);
        return new Broken(removed, along);
    }

    /** A member's cell in the piece's grid at resolution 1, or less than 0 outside it. */
    private static int cellOf(final Piece piece, final int m) {
        final BlockPos at = piece.members().get(m).subtract(piece.origin());
        return piece.grid().index(at.getX(), at.getY(), at.getZ());
    }

    /** Whether nothing is left of the block that stood at a place: air there now, or the water it stood in. One that became another block is not gone. */
    private static boolean gone(final ServerLevel level, final BlockPos pos, final BlockState stood) {
        final BlockState now = level.getBlockState(pos);
        return now.isAir() || now.getBlock() instanceof LiquidBlock && !now.is(stood.getBlock());
    }

    /** What a chip's breaks took: the members gone, by their bits, and the cells that went along though the chip had not removed them. */
    record Broken(long removed, IntList along) { }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final Settings s = ctx.settings();
        final IntArrayList idx = new IntArrayList();
        if (s.resolution() == 1 && (s.guideBlock().isPresent() || s.guideTag().isPresent())) {
            // the members that are guide blocks, by index (the client cannot read the guide's tag against blocks already carved away)
            final List<BlockPos> members = ctx.state().members().isEmpty() ? ctx.record().target().members() : ctx.state().original();
            for (int i = 0; i < members.size() && i < 64; i++) {
                final BlockState st = ctx.level().getBlockState(members.get(i));
                if (s.guideTag().map(st::is).orElse(false) || s.guideBlock().map(b -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).equals(b)).orElse(false)) idx.add(i);
            }
        }
        return Optional.of(shownTag(s, ctx.state(), idx.toIntArray()));
    }

    /**
     * The shown data (at most 4 KiB as NBT, a step's budget): the resolution, the guide's boxes, at resolution 1 the guide
     * members' indices, the members as they were when the step began and each one's own block as the hash of its ID
     * (one int each, so 64 long IDs cannot pass the budget; the client compares the hash of what stands), at 16 the look,
     * and the counts. Static, so a plain test measures it at its bounds.
     */
    public static CompoundTag shownTag(final Settings s, final State st, final int[] guideMembers) {
        final CompoundTag t = new CompoundTag();
        t.putInt("res", s.resolution());
        final int[] flat = new int[s.boxes().size() * 6];
        for (int i = 0; i < s.boxes().size(); i++) System.arraycopy(s.boxes().get(i), 0, flat, i * 6, 6);
        // a pattern's cells are its own (about 1.4 KiB of the 4); it has no boxes
        if (st.guide().isPresent()) CellMask.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, st.guide().get()).ifSuccess(m -> t.put("guide_mask", m));
        else t.put("guide", new IntArrayTag(flat));
        if (s.resolution() == 1 && (s.guideBlock().isPresent() || s.guideTag().isPresent())) t.put("guide_members", new IntArrayTag(guideMembers));
        if (s.resolution() == 16) {
            final CompoundTag look = new CompoundTag();
            look.putString("side", s.look().side().toString());
            look.putString("end", s.look().end().toString());
            look.putInt("guide_colour", s.look().guideArgb());
            t.put("look", look);
        }
        t.putInt("lost", st.lost());
        t.putInt("chips", st.chips());
        t.putLong("removed", st.removed());
        if (s.resolution() == 1 && !st.members().isEmpty()) {
            t.put("members", new net.minecraft.nbt.LongArrayTag(st.members().stream().mapToLong(Long::longValue).toArray()));
            t.put("member_blocks", new IntArrayTag(st.blocks().stream().mapToInt(String::hashCode).toArray()));
        }
        return t;
    }

    /** The client's {@link #standing}: each member's own block known by the hash of its ID (the shown data's). */
    public static java.util.function.Predicate<BlockPos> standingByHash(final List<BlockPos> members, final int[] hashes,
                                                                        final java.util.function.Function<BlockPos, BlockState> world) {
        if (hashes.length != members.size()) return p -> !world.apply(p).isAir();
        final java.util.Map<BlockPos, Integer> own = new java.util.HashMap<>();
        for (int i = 0; i < members.size(); i++) own.put(members.get(i), hashes[i]);
        return p -> {
            final Integer h = own.get(p);
            final BlockState st = world.apply(p);
            return h != null && !st.isAir() && blockKey(st).hashCode() == h;
        };
    }
}
