package dev.acemagex.dwindle.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.dwindle.cells.Carried;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import dev.acemagex.dwindle.rules.Flood;
import dev.acemagex.dwindle.rules.Sight;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.OwnFace;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws tiny blocks as a part of the terrain (docs/tiny-blocks.md): every one with its own model, made small. Their faces are made once
 * for each change, on the threads that build the terrain, and kept for half a minute after they were last asked for: a change beside them
 * asks again, and what stands still is in the terrain already. A house of a few thousand faces is 0.7 MB.
 *
 * <p>What is left of a real block that was carved (docs/tiny-carving.md) keeps the picture of that block: each cut shows a piece of the
 * side that looks the same way, and where the light is even many pixels are one face.
 */
public final class TinyModels {

    private static final ModelProperty<Here> HERE = new ModelProperty<>();
    private static final Direction[] SIDES = Direction.values();
    /** What a solid block in the corner leaves of the light, as in the game's own smooth lighting. */
    private static final float CORNER = 0.2f;
    /** Light is counted in sixteenths of a level. */
    private static final int PARTS = 16;

    /** Two directions whose unit vectors make more than this are the same: within half a degree. */
    private static final float SAME = 0.99996f;

    private static final int KEPT_SECONDS = 30;
    /** So often those that nobody asked for are let go, in ticks. */
    private static final int TIDIES = 100;
    private static volatile Cache<TinyCells, Made> made = kept();
    /** Those of items, which are nowhere and have the colour of no biome. By what the item holds: whoever opens a chest gets each item anew. */
    private static volatile Cache<Carried, Shown> carried = shown();

    /** What making faces has cost since the start: how often, how many, how long. */
    private static final AtomicLong TIMES = new AtomicLong();
    private static final AtomicLong FACES = new AtomicLong();
    private static final AtomicLong NANOS = new AtomicLong();
    private static int ticks;

    private TinyModels() {
    }

    static void register(final IEventBus modBus) {
        modBus.addListener(ModelEvent.ModifyBakingResult.class, e -> {
            // other pictures, other faces: a section still being built with the old ones keeps them to itself
            final Cache<TinyCells, Made> now = kept();
            made = now;
            carried = shown();
            for (final BlockState s : TinyBlockEntity.BLOCK.get().getStateDefinition().getPossibleStates()) {
                e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s), (at, plain) -> HeddleClientApi.withOwnFaces(new Model(plain, now)));
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            if (++ticks % TIDIES != 0) return;
            made.cleanUp();
            carried.cleanUp();
        });
    }

    private static Cache<TinyCells, Made> kept() {
        return CacheBuilder.newBuilder().weakKeys().softValues().expireAfterAccess(KEPT_SECONDS, TimeUnit.SECONDS).build();
    }

    private static Cache<Carried, Shown> shown() {
        return CacheBuilder.newBuilder().softValues().expireAfterAccess(KEPT_SECONDS, TimeUnit.SECONDS).build();
    }

    /** For tests: how often faces were made, how many, how long it took in all with the light for them, in microseconds, and of how many blocks they are kept. */
    public static long[] tally() {
        return new long[] {TIMES.get(), FACES.get(), NANOS.get() / 1000, made.size()};
    }

    /**
     * Draws them as an item shows them, with the light they have within. In the bag a house always stands at the same angle, so there only
     * what is seen of it is drawn. Gives back what is known of it, for its chests.
     */
    static Shown draw(final Carried all, final ItemDisplayContext where, final PoseStack.Pose at, final MultiBufferSource buffers, final int light, final int overlay) {
        Shown shown = carried.getIfPresent(all);
        if (shown == null) {
            final TinyLight lit = TinyLight.alone(all.cells());
            shown = Shown.of(all.cells(), lit, new Maker(all.cells(), null, null, null, lit).make());
            carried.put(all, shown);
        }
        (shown.asInTheBag(where, at) ? shown.seen : shown.all).forEach((type, faces) -> {
            final VertexConsumer to = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type, true));
            for (final BakedQuad q : faces) to.putBulkData(at, q, 1, 1, 1, 1, light, overlay, true);
        });
        return shown;
    }

    /** What one block of tiny ones is drawn with, what stands beside it, and which sides a real block hides. */
    private record Here(Faces faces, TinyCells[] beside, boolean[] hidden) { }

    /** The faces of one kind of drawing: those on each side of the real block, then those within. */
    private static final class Layer {
        final List<List<BakedQuad>> on = new ArrayList<>();
        /** The tiny blocks that each face on a side belongs to. */
        final List<List<Span>> of = new ArrayList<>();

        Layer() {
            for (int i = 0; i <= SIDES.length; i++) {
                on.add(new ArrayList<>());
                of.add(new ArrayList<>());
            }
        }
    }

    /** From the lowest to the highest of them. */
    private record Span(BlockPos from, BlockPos to) { }

    /**
     * @param cut whether a part of a real block is among them, whose outer sides have the light of the real world
     */
    private record Faces(Map<RenderType, Layer> layers, ChunkRenderTypeSet types, TextureAtlasSprite icon, boolean cut) { }

    /** Faces, and the light that they were made with. */
    private record Made(TinyLight light, Faces faces) { }

    /**
     * What an item draws.
     *
     * @param seen  those of its faces that are seen in the bag
     * @param front the way from there to whoever looks, as the item's model file turns it
     */
    record Shown(TinyCells cells, TinyLight lit, Map<RenderType, List<BakedQuad>> all, Map<RenderType, List<BakedQuad>> seen, Vector3f front) {

        static Shown of(final TinyCells cells, final TinyLight lit, final Faces faces) {
            final Vector3f turn = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(TinyItem.ITEM.get()).getTransforms().gui.rotation;
            final Vector3f front = new Quaternionf().rotationXYZ(turn.x * Mth.DEG_TO_RAD, turn.y * Mth.DEG_TO_RAD, turn.z * Mth.DEG_TO_RAD).invert().transform(new Vector3f(0, 0, 1));
            final Map<RenderType, List<BakedQuad>> all = new HashMap<>();
            faces.layers.forEach((type, layer) -> all.put(type, OwnFace.plain(layer.on.stream().flatMap(List::stream).toList())));
            return new Shown(cells, lit, all, seen(all, front), front);
        }

        /** The light on what is no part of the faces: that of whoever carries it, less what is lost on the way in, or the lamps' within. */
        int light(final int spot, final int light) {
            final int here = lit.at(spot);
            final int lost = Flood.MOST - LightTexture.sky(here);
            return LightTexture.pack(Math.max(LightTexture.block(light) - lost, LightTexture.block(here)), Math.max(LightTexture.sky(light) - lost, 0));
        }

        private static Map<RenderType, List<BakedQuad>> seen(final Map<RenderType, List<BakedQuad>> all, final Vector3f front) {
            final List<RenderType> types = List.copyOf(all.keySet());
            final int many = all.values().stream().mapToInt(List::size).sum();
            final float[] corners = new float[many * Sight.FACE];
            final boolean[] covers = new boolean[many];
            int n = 0;
            for (final RenderType type : types) {
                for (final BakedQuad q : all.get(type)) {
                    for (int i = 0; i < Sight.FACE; i++) corners[n * Sight.FACE + i] = Float.intBitsToFloat(q.getVertices()[i / 3 * IQuadTransformer.STRIDE + IQuadTransformer.POSITION + i % 3]);
                    covers[n++] = type == RenderType.solid();
                }
            }
            final boolean[] seen = Sight.seen(corners, covers, front.x, front.y, front.z);
            final Map<RenderType, List<BakedQuad>> out = new HashMap<>();
            n = 0;
            for (final RenderType type : types) {
                final List<BakedQuad> some = new ArrayList<>();
                for (final BakedQuad q : all.get(type)) if (seen[n++]) some.add(q);
                out.put(type, some);
            }
            return out;
        }

        /** Other mods draw things in the world as in the bag, on a drawer say: there one may look at it from any side. */
        boolean asInTheBag(final ItemDisplayContext where, final PoseStack.Pose at) {
            if (where != ItemDisplayContext.GUI || RenderSystem.getProjectionMatrix().m33() != 1) return false; // 0 where far things are smaller
            return at.pose().get3x3(new Matrix3f()).invert().transform(new Vector3f(0, 0, 1)).normalize().dot(front) > SAME;
        }
    }

    private static final class Model extends BakedModelWrapper<BakedModel> {
        private final Cache<TinyCells, Made> made;

        Model(final BakedModel plain, final Cache<TinyCells, Made> made) {
            super(plain);
            this.made = made;
        }

        /** Called on the thread that builds the section, by the game and by Sodium alike, with its own copy of the level. */
        @Override
        public ModelData getModelData(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final ModelData data) {
            if (!(level.getBlockEntity(pos) instanceof TinyBlockEntity t)) return data;
            final TinyCells cells = t.cells();
            final long from = System.nanoTime();
            final TinyLight light = TinyLight.in(level, pos, cells);
            NANOS.addAndGet(System.nanoTime() - from);
            final Made known = made.getIfPresent(cells);
            final Faces faces;
            if (known != null && known.light.same(light)) {
                faces = known.faces;
            } else {
                final Maker maker = new Maker(cells, level, pos, originalModel.getParticleIcon(ModelData.EMPTY), light);
                faces = maker.make();
                if (maker.lasting()) made.put(cells, new Made(light, faces));
            }
            final TinyCells[] beside = new TinyCells[SIDES.length];
            final boolean[] hidden = new boolean[SIDES.length];
            for (final Direction d : SIDES) {
                final BlockPos next = pos.relative(d);
                if (level.getBlockEntity(next) instanceof TinyBlockEntity n) beside[d.ordinal()] = n.cells();
                hidden[d.ordinal()] = level.getBlockState(next).isSolidRender(level, next);
            }
            return data.derive().with(HERE, new Here(faces, beside, hidden)).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable final BlockState state, @Nullable final Direction side, final RandomSource rand, final ModelData data, @Nullable final RenderType type) {
            final Here here = data.get(HERE);
            if (here == null) return List.of();
            if (type != null) {
                final Layer layer = here.faces.layers.get(type);
                return layer == null ? List.of() : quads(layer, side, here);
            }
            final List<BakedQuad> all = new ArrayList<>();
            for (final Layer l : here.faces.layers.values()) all.addAll(quads(l, side, here));
            return all;
        }

        /** Without those that a tiny block in the next real block hides. */
        private static List<BakedQuad> quads(final Layer layer, @Nullable final Direction side, final Here here) {
            if (side != null && here.hidden[side.ordinal()]) return List.of();
            final List<BakedQuad> on = layer.on.get(side == null ? SIDES.length : side.ordinal());
            final TinyCells next = side == null ? null : here.beside[side.ordinal()];
            if (next == null || on.isEmpty()) return on;
            final List<Span> of = layer.of.get(side.ordinal());
            final List<BakedQuad> seen = new ArrayList<>();
            for (int i = 0; i < on.size(); i++) if (!covered(of.get(i), side, next)) seen.add(on.get(i));
            return seen;
        }

        /** Whether something solid lies against all of a face. */
        private static boolean covered(final Span face, final Direction side, final TinyCells next) {
            final int last = TinyCells.SIDE - 1;
            for (final BlockPos p : BlockPos.betweenClosed(face.from, face.to)) {
                final int over = Spot.whole(side.getStepX() == 0 ? p.getX() : last - p.getX(), side.getStepY() == 0 ? p.getY() : last - p.getY(), side.getStepZ() == 0 ? p.getZ() : last - p.getZ());
                if (!TinyCells.solid(next.state(over))) return false;
            }
            return true;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(final BlockState state, final RandomSource rand, final ModelData data) {
            final Here here = data.get(HERE);
            return here == null ? ChunkRenderTypeSet.none() : here.faces.types;
        }

        /** The corners are darkened here already, and the game's own knows only the real block: it is right for the outside of one that was carved. */
        @Override
        public TriState useAmbientOcclusion(final BlockState state, final ModelData data, final RenderType type) {
            final Here here = data.get(HERE);
            return here != null && here.faces.cut ? TriState.DEFAULT : TriState.FALSE;
        }

        @Override
        public TextureAtlasSprite getParticleIcon(final ModelData data) {
            final Here here = data.get(HERE);
            return here == null ? super.getParticleIcon(data) : here.faces.icon;
        }
    }

    /** What is seen at the corner of a face: the light of the sky and of lamps, packed as the game does, and what solid blocks beside it leave of that. */
    private record Light(int packed, float corner) {
        /** As the game lights the outside of a whole block. */
        static final Light OUTSIDE = new Light(-1, 1);
        /** Not the same at every corner. */
        static final Light UNEVEN = new Light(-1, -1);
    }

    /**
     * A rectangle of pixels that is seen as one face.
     *
     * @param deep which layer of the block it bounds, along the way it looks
     * @param a    where it begins along the next axis, and {@code b} along the one after that
     * @param edge whether it lies on the side of the real block
     */
    private record Cut(int deep, int a, int b, int wide, int high, boolean edge) { }

    /** Makes the faces of one block of tiny ones, light and all. */
    private static final class Maker {
        /** What lies nearer to a side of the block than this lies on it. */
        private static final float ON = 0.01f;

        private final TinyCells cells;
        /** Where they stand, for the colour of the grass: nowhere, for an item. */
        @Nullable
        private final BlockAndTintGetter level;
        @Nullable
        private final BlockPos pos;
        private final TinyLight light;
        private final Map<RenderType, Layer> layers = new HashMap<>();
        @Nullable
        private TextureAtlasSprite icon;
        private int faces;
        /** What the model of the real block wants to know of its neighbours. */
        private ModelData around = ModelData.EMPTY;

        Maker(final TinyCells cells, @Nullable final BlockAndTintGetter level, @Nullable final BlockPos pos, @Nullable final TextureAtlasSprite icon, final TinyLight light) {
            this.cells = cells;
            this.level = level;
            this.pos = pos;
            this.icon = icon;
            this.light = light;
        }

        Faces make() {
            final long from = System.nanoTime();
            final BlockModelShaper models = Minecraft.getInstance().getModelManager().getBlockModelShaper();
            final RandomSource rand = RandomSource.create();
            if (cells.rest() != null) rest(cells.rest(), models.getBlockModel(cells.rest()), rand);
            cells.forEach((spot, s) -> {
                if (s.getRenderShape() != RenderShape.MODEL || cells.rest(spot)) return;
                final BakedModel model = models.getBlockModel(s);
                if (faces == 0) icon = model.getParticleIcon(ModelData.EMPTY);
                final long seed = s.getSeed(Spot.place(spot));
                rand.setSeed(seed);
                for (final RenderType type : model.getRenderTypes(s, rand, ModelData.EMPTY)) {
                    for (final Direction d : SIDES) {
                        final int next = Spot.beside(spot, d);
                        if (next != Spot.NONE && hides(next, s, d)) continue;
                        rand.setSeed(seed);
                        add(model.getQuads(s, d, rand, ModelData.EMPTY, type), type, s, spot, d, next == Spot.NONE);
                    }
                    rand.setSeed(seed);
                    add(model.getQuads(s, null, rand, ModelData.EMPTY, type), type, s, spot, null, false);
                }
            });
            TIMES.incrementAndGet();
            FACES.addAndGet(faces);
            NANOS.addAndGet(System.nanoTime() - from);
            return new Faces(layers, ChunkRenderTypeSet.of(layers.keySet()), icon, cells.rest() != null);
        }

        /** Whether the faces stay right until the cells change. A picture that runs on from block to block changes with what stands beside it. */
        boolean lasting() {
            return around == ModelData.EMPTY;
        }

        // ---- what is left of a real block -----------------------------------------------------------------------

        private void rest(final BlockState s, final BakedModel model, final RandomSource rand) {
            if (level != null) around = model.getModelData(level, pos, s, ModelData.EMPTY);
            icon = model.getParticleIcon(around);
            final long seed = s.getSeed(pos == null ? BlockPos.ZERO : pos);
            rand.setSeed(seed);
            final ChunkRenderTypeSet types = model.getRenderTypes(s, rand, around);
            for (final Direction d : SIDES) {
                final List<Cut> cuts = cuts(s, d);
                if (cuts.isEmpty()) continue;
                boolean shown = false;
                for (final RenderType type : types) {
                    rand.setSeed(seed);
                    final List<BakedQuad> sides = new ArrayList<>(model.getQuads(s, d, rand, around, type));
                    rand.setSeed(seed);
                    for (final BakedQuad q : model.getQuads(s, null, rand, around, type)) if (q.getDirection() == d && on(q, d)) sides.add(q);
                    for (final BakedQuad q : sides) shown |= cut(q, s, d, cuts, type);
                }
                // no plain side to cut from: what flies off it when it breaks
                if (!shown) cut(plain(icon, d), s, d, cuts, RenderType.solid());
            }
        }

        /** What is seen of it from one direction, layer by layer. Where the light is even the faces are as large as they can be. */
        private List<Cut> cuts(final BlockState s, final Direction d) {
            final int side = TinyCells.SIDE;
            final int n = d.getAxis().ordinal();
            final int a = (n + 1) % 3;
            final int b = (n + 2) % 3;
            final int step = d.getAxisDirection().getStep();
            final List<Cut> out = new ArrayList<>();
            final Light[] seen = new Light[side * side];
            final int[] at = new int[3];
            for (int deep = 0; deep < side; deep++) {
                final boolean edge = deep + step < 0 || deep + step >= side;
                for (int i = 0; i < seen.length; i++) {
                    at[n] = deep;
                    at[a] = i % side;
                    at[b] = i / side;
                    seen[i] = null;
                    if (!cells.rest(Spot.whole(at[0], at[1], at[2]))) continue;
                    at[n] += step;
                    if (edge) seen[i] = Light.OUTSIDE;
                    else if (!hides(Spot.whole(at[0], at[1], at[2]), s, d)) seen[i] = light(at, a, b, step > 0 ? deep + 1 : deep, d);
                }
                for (int i = 0; i < seen.length; i++) {
                    final Light same = seen[i];
                    if (same == null) continue;
                    int wide = 1;
                    int high = 1;
                    if (same != Light.UNEVEN) {
                        while (i % side + wide < side && same.equals(seen[i + wide])) wide++;
                        while (i / side + high < side && row(seen, i + high * side, wide, same)) high++;
                    }
                    for (int y = 0; y < high; y++) for (int x = 0; x < wide; x++) seen[i + y * side + x] = null;
                    out.add(new Cut(deep, i % side, i / side, wide, high, edge));
                }
            }
            return out;
        }

        private static boolean row(final Light[] seen, final int from, final int wide, final Light same) {
            for (int x = 0; x < wide; x++) if (!same.equals(seen[from + x])) return false;
            return true;
        }

        /** The light of one pixel's face, if all its corners have the same. */
        private Light light(final int[] before, final int a, final int b, final int plane, final Direction d) {
            final float[] p = new float[3];
            p[d.getAxis().ordinal()] = plane;
            Light first = null;
            for (int c = 0; c < 4; c++) {
                p[a] = before[a] + (c & 1);
                p[b] = before[b] + (c >> 1);
                final Light here = light(p[0], p[1], p[2], d);
                if (first != null && !first.equals(here)) return Light.UNEVEN;
                first = here;
            }
            return first;
        }

        private static float number(final int[] v, final int corner, final int of) {
            return Float.intBitsToFloat(v[corner * IQuadTransformer.STRIDE + of]);
        }

        /** Whether a face lies on a side of its block. */
        private static boolean on(final BakedQuad q, final Direction d) {
            final int n = d.getAxis().ordinal();
            final int plane = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            for (int c = 0; c < 4; c++) if (Math.abs(number(q.getVertices(), c, IQuadTransformer.POSITION + n) - plane) > ON) return false;
            return true;
        }

        /**
         * Cuts all that is seen from one direction out of one face of the whole block. Gives back whether that face could be cut: it must be a
         * rectangle on the side of the block, upright or lying.
         */
        private boolean cut(final BakedQuad q, final BlockState s, final Direction d, final List<Cut> cuts, final RenderType type) {
            if (!on(q, d)) return false;
            final int n = d.getAxis().ordinal();
            final int a = (n + 1) % 3;
            final int b = (n + 2) % 3;
            final int[] v = q.getVertices();
            final float[] from = {Float.MAX_VALUE, Float.MAX_VALUE};
            final float[] to = {-Float.MAX_VALUE, -Float.MAX_VALUE};
            for (int c = 0; c < 4; c++) {
                for (int k = 0; k < 2; k++) {
                    final float p = TinyCells.SIDE * number(v, c, IQuadTransformer.POSITION + (k == 0 ? a : b));
                    from[k] = Math.min(from[k], p);
                    to[k] = Math.max(to[k], p);
                }
            }
            // which corner of the rectangle each one is: 1 for the far end along a, 2 along b
            final int[] which = new int[4];
            final int[] at = new int[4];
            int all = 0;
            for (int c = 0; c < 4; c++) {
                for (int k = 0; k < 2; k++) {
                    final float p = TinyCells.SIDE * number(v, c, IQuadTransformer.POSITION + (k == 0 ? a : b));
                    if (to[k] - p < p - from[k]) which[c] |= 1 << k;
                    if (Math.min(to[k] - p, p - from[k]) > ON) return false;
                }
                all |= 1 << which[c];
                at[which[c]] = c;
            }
            if (all != 15) return false;

            final Layer layer = layers.computeIfAbsent(type, t -> new Layer());
            final int tint = q.isTinted() ? Minecraft.getInstance().getBlockColors().getColor(s, level, pos, q.getTintIndex()) : -1;
            for (final Cut cut : cuts) {
                final float[] near = {Math.max(from[0], cut.a), Math.max(from[1], cut.b)};
                final float[] far = {Math.min(to[0], cut.a + cut.wide), Math.min(to[1], cut.b + cut.high)};
                if (far[0] - near[0] <= ON || far[1] - near[1] <= ON) continue;
                final int[] w = v.clone();
                final Light[] lit = new Light[4];
                final float[] p = new float[3];
                for (int c = 0; c < 4; c++) {
                    final int o = c * IQuadTransformer.STRIDE;
                    p[a] = ((which[c] & 1) == 0 ? near : far)[0];
                    p[b] = ((which[c] & 2) == 0 ? near : far)[1];
                    // as far before its side as it was: a second picture lies a hair above the first
                    final float whole = TinyCells.SIDE * number(v, c, IQuadTransformer.POSITION + n);
                    p[n] = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? whole - TinyCells.SIDE + cut.deep + 1 : whole + cut.deep;
                    final float alongA = (p[a] - from[0]) / (to[0] - from[0]);
                    final float alongB = (p[b] - from[1]) / (to[1] - from[1]);
                    for (int k = 0; k < 2; k++) {
                        final int uv = IQuadTransformer.UV0 + k;
                        w[o + uv] = Float.floatToRawIntBits((float) Mth.lerp2(alongA, alongB, number(v, at[0], uv), number(v, at[1], uv), number(v, at[2], uv), number(v, at[3], uv)));
                    }
                    for (int k = 0; k < 3; k++) w[o + IQuadTransformer.POSITION + k] = Float.floatToRawIntBits(p[k] / TinyCells.SIDE);
                    p[n] = Math.round(p[n]);
                    tinted(w, o, tint);
                    if (!cut.edge) lit[c] = light(p[0], p[1], p[2], d);
                }
                final int list = cut.edge ? d.ordinal() : SIDES.length;
                layer.on.get(list).add(cut.edge ? still(OwnFace.showing(new BakedQuad(w, -1, d, q.getSprite(), q.isShade(), q.hasAmbientOcclusion()), s), s) : face(w, q, s, lit, null));
                if (cut.edge) layer.of.get(list).add(new Span(place(n, a, b, cut.deep, cut.a, cut.b), place(n, a, b, cut.deep, cut.a + cut.wide - 1, cut.b + cut.high - 1)));
                faces++;
            }
            return true;
        }

        private static BlockPos place(final int n, final int a, final int b, final int deep, final int alongA, final int alongB) {
            final int[] at = new int[3];
            at[n] = deep;
            at[a] = alongA;
            at[b] = alongB;
            return new BlockPos(at[0], at[1], at[2]);
        }

        /** A side with one picture all over it. */
        private static BakedQuad plain(final TextureAtlasSprite icon, final Direction d) {
            final int n = d.getAxis().ordinal();
            final boolean far = d.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            final int[] v = new int[4 * IQuadTransformer.STRIDE];
            final int normal = (d.getStepX() * 127 & 0xFF) | (d.getStepY() * 127 & 0xFF) << 8 | (d.getStepZ() * 127 & 0xFF) << 16;
            for (int c = 0; c < 4; c++) {
                // round it the way that makes it look outwards
                final int turn = far ? c : 3 - c;
                final int[] p = new int[3];
                p[n] = far ? 1 : 0;
                p[(n + 1) % 3] = turn == 1 || turn == 2 ? 1 : 0;
                p[(n + 2) % 3] = turn >= 2 ? 1 : 0;
                final int o = c * IQuadTransformer.STRIDE;
                for (int k = 0; k < 3; k++) v[o + IQuadTransformer.POSITION + k] = Float.floatToRawIntBits(p[k]);
                v[o + IQuadTransformer.COLOR] = -1;
                v[o + IQuadTransformer.UV0] = Float.floatToRawIntBits(icon.getU(n == 0 ? p[2] : p[0]));
                v[o + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(icon.getV(n == 1 ? p[2] : 1 - p[1]));
                v[o + IQuadTransformer.NORMAL] = normal;
            }
            return new BakedQuad(v, -1, d, icon, true);
        }

        // ---- the tiny blocks -------------------------------------------------------------------------------------

        /** Whether the side of a block is covered by what stands beside it: by one as large, or for a small piece by the whole tiny block there. */
        private boolean hides(final int next, final BlockState s, final Direction d) {
            final BlockState beside = cells.state(next);
            return TinyCells.solid(beside) || s.skipRendering(beside, d) || Spot.small(next) && TinyCells.solid(cells.state(Spot.cell(next)));
        }

        /**
         * @param edge whether that side is one of the real block's
         */
        private void add(final List<BakedQuad> quads, final RenderType type, final BlockState s, final int spot, @Nullable final Direction d, final boolean edge) {
            if (quads.isEmpty()) return;
            final Layer layer = layers.computeIfAbsent(type, t -> new Layer());
            final int list = edge ? d.ordinal() : SIDES.length;
            for (final BakedQuad q : quads) {
                layer.on.get(list).add(small(q, s, spot, d, edge));
                if (edge) layer.of.get(list).add(new Span(Spot.place(Spot.cell(spot)), Spot.place(Spot.cell(spot))));
                faces++;
            }
        }

        private BakedQuad small(final BakedQuad q, final BlockState s, final int spot, @Nullable final Direction d, final boolean edge) {
            final int[] v = q.getVertices().clone();
            final Light within = new Light(light.at(spot), 1);
            final Light[] lit = new Light[4];
            final Vec3 at = Spot.corner(spot);
            final float size = (float) Spot.size(spot);
            final int tint = q.isTinted() ? Minecraft.getInstance().getBlockColors().getColor(s, level, pos, q.getTintIndex()) : -1;
            for (int c = 0; c < 4; c++) {
                final int o = c * IQuadTransformer.STRIDE;
                final float x = (float) at.x + size * Float.intBitsToFloat(v[o + IQuadTransformer.POSITION]);
                final float y = (float) at.y + size * Float.intBitsToFloat(v[o + IQuadTransformer.POSITION + 1]);
                final float z = (float) at.z + size * Float.intBitsToFloat(v[o + IQuadTransformer.POSITION + 2]);
                v[o + IQuadTransformer.POSITION] = Float.floatToRawIntBits(x / TinyCells.SIDE);
                v[o + IQuadTransformer.POSITION + 1] = Float.floatToRawIntBits(y / TinyCells.SIDE);
                v[o + IQuadTransformer.POSITION + 2] = Float.floatToRawIntBits(z / TinyCells.SIDE);
                tinted(v, o, tint);
                lit[c] = d == null ? within : light(x, y, z, d);
            }
            return face(v, q, s, lit, edge ? d : null);
        }

        /** The light at a corner of a face: of the four tiny blocks before it, those that are open, each by how near it is. */
        private Light light(final float x, final float y, final float z, final Direction d) {
            final float[] p = {x, y, z};
            final int n = d.getAxis().ordinal();
            final int a = (n + 1) % 3;
            final int b = (n + 2) % 3;
            final int[] at = new int[3];
            at[n] = Mth.floor(p[n] + d.getAxisDirection().getStep() * 0.01f);
            final int fromA = Mth.floor(p[a] - 0.5f);
            final int fromB = Mth.floor(p[b] - 0.5f);
            final Flood flood = light.flood();
            float open = 0;
            float sky = 0;
            float lamp = 0;
            float corner = 0;
            for (int k = 0; k < 4; k++) {
                at[a] = fromA + (k & 1);
                at[b] = fromB + (k >> 1);
                final float nearA = p[a] - 0.5f - fromA;
                final float nearB = p[b] - 0.5f - fromB;
                final float near = ((k & 1) == 0 ? 1 - nearA : nearA) * (k >> 1 == 0 ? 1 - nearB : nearB);
                if (near <= 0) continue;
                // some models reach out of their block, and light is known for one layer about it
                final int x1 = Mth.clamp(at[0], -1, TinyCells.SIDE);
                final int y1 = Mth.clamp(at[1], -1, TinyCells.SIDE);
                final int z1 = Mth.clamp(at[2], -1, TinyCells.SIDE);
                if (flood.solid(x1, y1, z1)) {
                    corner += near * CORNER;
                    continue;
                }
                corner += near;
                open += near;
                sky += near * flood.sky(x1, y1, z1);
                lamp += near * flood.lamp(x1, y1, z1);
            }
            return open <= 0 ? new Light(0, CORNER) : new Light(Math.round(PARTS * lamp / open) | Math.round(PARTS * sky / open) << 16, corner);
        }

        /** The colour of the biome is no part of a model, and the terrain asks for it by the block that stands there: so it is laid on here. */
        private static void tinted(final int[] v, final int o, final int tint) {
            final int was = v[o + IQuadTransformer.COLOR];
            int out = was & 0xFF000000;
            for (int c = 0; c < 3; c++) out |= (was >> c * 8 & 0xFF) * (tint >> (2 - c) * 8 & 0xFF) / 255 << c * 8;
            v[o + IQuadTransformer.COLOR] = out;
        }

        /**
         * A face with the light that was found and the material of its block.
         *
         * @param side which side of the real block it lies on
         */
        private BakedQuad face(final int[] v, final BakedQuad q, final BlockState s, final Light[] lit, @Nullable final Direction side) {
            final boolean glows = s.emissiveRendering(level == null ? EmptyBlockGetter.INSTANCE : level, pos == null ? BlockPos.ZERO : pos);
            final int[] packed = new int[4];
            final float[] open = new float[4];
            for (int c = 0; c < 4; c++) {
                packed[c] = glows ? LightTexture.FULL_BRIGHT : lit[c].packed;
                open[c] = lit[c].corner;
            }
            return still(OwnFace.lit(v, q.getDirection(), q.getSprite(), q.isShade(), s, packed, open, light.usual(side)), s);
        }

        /** What a shader pack lets sway would go aside by as much as a whole tiny block. */
        private static OwnFace still(final OwnFace face, final BlockState s) {
            final boolean sways = s.is(BlockTags.LEAVES) || s.getBlock() instanceof BushBlock || s.getBlock() instanceof VineBlock || s.getBlock() instanceof GrowingPlantBlock;
            return sways ? face.still() : face;
        }
    }
}
