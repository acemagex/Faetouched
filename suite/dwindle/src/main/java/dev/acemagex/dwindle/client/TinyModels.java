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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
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
 */
public final class TinyModels {

    private static final ModelProperty<Here> HERE = new ModelProperty<>();
    private static final Direction[] SIDES = Direction.values();
    /** A room without any light isn't pitch dark by day: one sees one's hand. */
    private static final float DARKEST = 0.07f;
    /** What a solid block in the corner leaves of the light, as in the game's own smooth lighting. */
    private static final float CORNER = 0.2f;
    private static final float[] SHOWN = new float[Flood.MOST + 1];

    /** Two directions whose unit vectors make more than this are the same: within half a degree. */
    private static final float SAME = 0.99996f;

    private static final int KEPT_SECONDS = 30;
    /** So often those that nobody asked for are let go, in ticks. */
    private static final int TIDIES = 100;
    private static volatile Cache<TinyCells, Faces> made = kept();
    /** Those of items, which are nowhere and have the colour of no biome. By what the item holds: whoever opens a chest gets each item anew. */
    private static volatile Cache<Carried, Shown> carried = shown();

    /** How much light of lamps and of day comes to each chest, found with the faces. */
    private static final Cache<TinyCells, int[]> CHESTS = CacheBuilder.newBuilder().weakKeys().build();

    /** What making faces has cost since the start: how often, how many, how long. */
    private static final AtomicLong TIMES = new AtomicLong();
    private static final AtomicLong FACES = new AtomicLong();
    private static final AtomicLong NANOS = new AtomicLong();
    private static int ticks;

    static {
        // the game's own curve from a light level to what is seen, at the middle setting of brightness
        for (int l = 0; l <= Flood.MOST; l++) {
            final float f = (float) l / Flood.MOST;
            final float g = f / (4 - 3 * f);
            SHOWN[l] = Math.max(DARKEST, Mth.lerp(0.5f, g, 1 - (1 - g) * (1 - g) * (1 - g) * (1 - g)));
        }
    }

    private TinyModels() {
    }

    static void register(final IEventBus modBus) {
        modBus.addListener(ModelEvent.ModifyBakingResult.class, e -> {
            // other pictures, other faces: a section still being built with the old ones keeps them to itself
            final Cache<TinyCells, Faces> now = kept();
            made = now;
            carried = shown();
            for (final BlockState s : TinyBlockEntity.BLOCK.get().getStateDefinition().getPossibleStates()) {
                e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s), (at, plain) -> new Model(plain, now));
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            if (++ticks % TIDIES != 0) return;
            made.cleanUp();
            carried.cleanUp();
        });
    }

    private static Cache<TinyCells, Faces> kept() {
        return CacheBuilder.newBuilder().weakKeys().softValues().expireAfterAccess(KEPT_SECONDS, TimeUnit.SECONDS).build();
    }

    private static Cache<Carried, Shown> shown() {
        return CacheBuilder.newBuilder().softValues().expireAfterAccess(KEPT_SECONDS, TimeUnit.SECONDS).build();
    }

    /** For tests: how often faces were made, how many, how long it took in all, in microseconds, and of how many blocks they are kept. */
    public static long[] tally() {
        return new long[] {TIMES.get(), FACES.get(), NANOS.get() / 1000, made.size()};
    }

    /**
     * Draws them as an item shows them, with the light they have within. In the bag a house always stands at the same angle, so there only
     * what is seen of it is drawn. Gives back what stands there, for its chests.
     */
    static TinyCells draw(final Carried all, final ItemDisplayContext where, final PoseStack.Pose at, final MultiBufferSource buffers, final int light, final int overlay) {
        Shown shown = carried.getIfPresent(all);
        if (shown == null) {
            shown = Shown.of(all.cells(), new Maker(all.cells(), null, null, null).make());
            carried.put(all, shown);
        }
        (shown.asInTheBag(where, at) ? shown.seen : shown.all).forEach((type, faces) -> {
            final VertexConsumer to = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type, true));
            for (final BakedQuad q : faces) to.putBulkData(at, q, 1, 1, 1, 1, light, overlay, true);
        });
        return shown.cells;
    }

    /** The light on a chest, which is no part of the terrain: the real block's, less what is lost on the way in, or the lamps' within. */
    static int chestLight(final TinyCells cells, final int nth, final int light) {
        final int[] lit = CHESTS.getIfPresent(cells);
        if (lit == null) return light;
        final int lost = Flood.MOST - LightTexture.sky(lit[nth]);
        return LightTexture.pack(Math.max(LightTexture.block(light) - lost, LightTexture.block(lit[nth])), Math.max(LightTexture.sky(light) - lost, 0));
    }

    /** What one block of tiny ones is drawn with, what stands beside it, and which sides a real block hides. */
    private record Here(Faces faces, TinyCells[] beside, boolean[] hidden) { }

    /** The faces of one kind of drawing: those on each side of the real block, then those within. */
    private static final class Layer {
        final List<List<BakedQuad>> on = new ArrayList<>();
        /** The tiny block that each face on a side belongs to. */
        final List<List<Integer>> of = new ArrayList<>();

        Layer() {
            for (int i = 0; i <= SIDES.length; i++) {
                on.add(new ArrayList<>());
                of.add(new ArrayList<>());
            }
        }
    }

    private record Faces(Map<RenderType, Layer> layers, ChunkRenderTypeSet types, TextureAtlasSprite icon) { }

    /**
     * What an item draws.
     *
     * @param seen  those of its faces that are seen in the bag
     * @param front the way from there to whoever looks, as the item's model file turns it
     */
    private record Shown(TinyCells cells, Map<RenderType, List<BakedQuad>> all, Map<RenderType, List<BakedQuad>> seen, Vector3f front) {

        static Shown of(final TinyCells cells, final Faces faces) {
            final Vector3f turn = Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(TinyItem.ITEM.get()).getTransforms().gui.rotation;
            final Vector3f front = new Quaternionf().rotationXYZ(turn.x * Mth.DEG_TO_RAD, turn.y * Mth.DEG_TO_RAD, turn.z * Mth.DEG_TO_RAD).invert().transform(new Vector3f(0, 0, 1));
            final Map<RenderType, List<BakedQuad>> all = new HashMap<>();
            faces.layers.forEach((type, layer) -> all.put(type, layer.on.stream().flatMap(List::stream).toList()));
            return new Shown(cells, all, seen(all, front), front);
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
        private final Cache<TinyCells, Faces> made;

        Model(final BakedModel plain, final Cache<TinyCells, Faces> made) {
            super(plain);
            this.made = made;
        }

        /** Called on the thread that builds the section, by the game and by Sodium alike, with its own copy of the level. */
        @Override
        public ModelData getModelData(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final ModelData data) {
            if (!(level.getBlockEntity(pos) instanceof TinyBlockEntity t)) return data;
            final TinyCells cells = t.cells();
            Faces faces = made.getIfPresent(cells);
            if (faces == null) {
                faces = new Maker(cells, level, pos, originalModel.getParticleIcon(ModelData.EMPTY)).make();
                made.put(cells, faces);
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
            final List<Integer> of = layer.of.get(side.ordinal());
            final int last = TinyCells.SIDE - 1;
            final List<BakedQuad> seen = new ArrayList<>();
            for (int i = 0; i < on.size(); i++) {
                final BlockPos p = Spot.place(of.get(i));
                final int over = Spot.whole(side.getStepX() == 0 ? p.getX() : last - p.getX(), side.getStepY() == 0 ? p.getY() : last - p.getY(), side.getStepZ() == 0 ? p.getZ() : last - p.getZ());
                if (!TinyCells.solid(next.state(over))) seen.add(on.get(i));
            }
            return seen;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(final BlockState state, final RandomSource rand, final ModelData data) {
            final Here here = data.get(HERE);
            return here == null ? ChunkRenderTypeSet.none() : here.faces.types;
        }

        /** The corners are darkened here already, and the game's own knows only the real block. */
        @Override
        public TriState useAmbientOcclusion(final BlockState state, final ModelData data, final RenderType type) {
            return TriState.FALSE;
        }

        @Override
        public TextureAtlasSprite getParticleIcon(final ModelData data) {
            final Here here = data.get(HERE);
            return here == null ? super.getParticleIcon(data) : here.faces.icon;
        }
    }

    /** Makes the faces of one block of tiny ones, light and all. */
    private static final class Maker {
        private final TinyCells cells;
        /** Where they stand, for the colour of the grass: nowhere, for an item. */
        @Nullable
        private final BlockAndTintGetter level;
        @Nullable
        private final BlockPos pos;
        private final byte[] dark;
        private final byte[] day;
        private final byte[] lamps;
        private final Map<RenderType, Layer> layers = new HashMap<>();
        @Nullable
        private TextureAtlasSprite icon;
        private int faces;

        Maker(final TinyCells cells, @Nullable final BlockAndTintGetter level, @Nullable final BlockPos pos, @Nullable final TextureAtlasSprite icon) {
            this.cells = cells;
            this.level = level;
            this.pos = pos;
            this.icon = icon;
            dark = cells.dark();
            day = Flood.day(dark);
            lamps = Flood.lamps(dark, cells.lamps());
        }

        Faces make() {
            final long from = System.nanoTime();
            final BlockModelShaper models = Minecraft.getInstance().getModelManager().getBlockModelShaper();
            final RandomSource rand = RandomSource.create();
            cells.forEach((spot, s) -> {
                if (s.getRenderShape() != RenderShape.MODEL) return;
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
            final int[] chests = cells.chests();
            final int[] lit = new int[chests.length];
            for (int i = 0; i < lit.length; i++) lit[i] = LightTexture.pack(lamps[Spot.cell(chests[i])], day[Spot.cell(chests[i])]);
            CHESTS.put(cells, lit);
            TIMES.incrementAndGet();
            FACES.addAndGet(faces);
            NANOS.addAndGet(System.nanoTime() - from);
            return new Faces(layers, ChunkRenderTypeSet.of(layers.keySet()), icon);
        }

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
                layer.on.get(list).add(small(q, s, spot, d));
                if (edge) layer.of.get(list).add(Spot.cell(spot));
                faces++;
            }
        }

        private static boolean within(final int n) {
            return n >= 0 && n < TinyCells.SIDE;
        }

        private BakedQuad small(final BakedQuad q, final BlockState s, final int spot, @Nullable final Direction d) {
            final int[] v = q.getVertices().clone();
            final int i = Spot.cell(spot);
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
                if (d == null) lit(v, o, tint, SHOWN[day[i]], SHOWN[lamps[i]], lamps[i] > 0, 1);
                else lit(v, o, tint, x, y, z, d);
            }
            return new BakedQuad(v, -1, q.getDirection(), q.getSprite(), q.isShade(), false);
        }

        /** The light at a corner of a face: of the four tiny blocks before it, those that are open, each by how near it is. */
        private void lit(final int[] v, final int o, final int tint, final float x, final float y, final float z, final Direction d) {
            final float[] p = {x, y, z};
            final int n = d.getAxis().ordinal();
            final int a = (n + 1) % 3;
            final int b = (n + 2) % 3;
            final int[] at = new int[3];
            at[n] = Mth.floor(p[n] + d.getAxisDirection().getStep() * 0.01f);
            final int fromA = Mth.floor(p[a] - 0.5f);
            final int fromB = Mth.floor(p[b] - 0.5f);
            float open = 0;
            float byDay = 0;
            float byLamp = 0;
            float corner = 0;
            boolean lamp = false;
            for (int k = 0; k < 4; k++) {
                at[a] = fromA + (k & 1);
                at[b] = fromB + (k >> 1);
                final float nearA = p[a] - 0.5f - fromA;
                final float nearB = p[b] - 0.5f - fromB;
                final float near = ((k & 1) == 0 ? 1 - nearA : nearA) * (k >> 1 == 0 ? 1 - nearB : nearB);
                if (near <= 0) continue;
                final boolean in = within(at[0]) && within(at[1]) && within(at[2]);
                final int i = in ? Flood.index(at[0], at[1], at[2]) : -1;
                if (in && dark[i] == Flood.SOLID) {
                    corner += near * CORNER;
                    continue;
                }
                corner += near;
                open += near;
                byDay += near * SHOWN[in ? day[i] : Flood.MOST];
                byLamp += near * SHOWN[in ? lamps[i] : 0];
                lamp |= in && lamps[i] > 0;
            }
            if (open <= 0) lit(v, o, tint, DARKEST, DARKEST, false, CORNER);
            else lit(v, o, tint, byDay / open, byLamp / open, lamp, corner);
        }

        /**
         * Writes a corner's colour and its lamplight. The game multiplies the colour by the light that the real block has, of the sun or of
         * lamps, whichever is stronger; so the lamplight is written as large as it must be to come out right after that.
         */
        private static void lit(final int[] v, final int o, final int tint, final float byDay, final float byLamp, final boolean lamp, final float corner) {
            final float most = Math.max(byDay, byLamp);
            final int was = v[o + IQuadTransformer.COLOR];
            int out = was & 0xFF000000;
            for (int c = 0; c < 3; c++) {
                final int part = (was >> c * 8 & 0xFF) * (tint >> (2 - c) * 8 & 0xFF) / 255;
                out |= Math.min(255, Math.round(part * most * corner)) << c * 8;
            }
            v[o + IQuadTransformer.COLOR] = out;
            if (lamp) v[o + IQuadTransformer.UV2] = Math.max(v[o + IQuadTransformer.UV2] & 0xFFFF, Math.round(16 * level(byLamp / most))) | v[o + IQuadTransformer.UV2] & 0xFFFF0000;
        }

        /** The light level that is seen as this bright. */
        private static float level(final float shown) {
            for (int l = 1; l <= Flood.MOST; l++) {
                if (SHOWN[l] >= shown) return SHOWN[l] > SHOWN[l - 1] ? l - (SHOWN[l] - shown) / (SHOWN[l] - SHOWN[l - 1]) : l;
            }
            return Flood.MOST;
        }
    }
}
