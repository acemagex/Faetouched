package dev.acemagex.dwindle.client;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.rules.Flood;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How light it is in each tiny block of a real one, as it stands in the world (docs/tiny-light.md): the light of what is about it, real
 * blocks and tiny ones, comes in through {@link Flood}. Found where the terrain is built, and kept as long as the tiny blocks are, for
 * all that isn't terrain: chests, and whoever stands in there. Never changed.
 */
final class TinyLight {

    /** By what stands there, which is another object after every change. */
    private static final Cache<TinyCells, TinyLight> KNOWN = CacheBuilder.newBuilder().weakKeys().build();
    /** What each of its tiny blocks does to light, and how it shines: asked for anew by every neighbour. */
    private static final Cache<TinyCells, byte[][]> CELLS = CacheBuilder.newBuilder().weakKeys().softValues().build();
    private static final Direction[] SIDES = Direction.values();
    private static final int LEVEL = 4;

    private final Flood light;
    /** What the game would give to a face within, and to one on each side. */
    private final int[] usual;
    /** What it was found from: the tiny blocks about it, and how light it is in the real ones. */
    private final WeakReference<?>[] cells;
    private final int[] levels;
    /** And the lights that somebody carries in each. */
    private final int[][] carried;

    private TinyLight(final Flood light, final int[] usual, final WeakReference<?>[] cells, final int[] levels, final int[][] carried) {
        this.light = light;
        this.usual = usual;
        this.cells = cells;
        this.levels = levels;
        this.carried = carried;
    }

    /** With nothing but the open sky about it: as an item. */
    static TinyLight alone(final TinyCells cells) {
        final byte[][] of = of(cells);
        final int[] usual = new int[SIDES.length + 1];
        Arrays.fill(usual, LightTexture.FULL_SKY);
        return new TinyLight(Flood.of(Flood.Around.open(of[0], of[1])), usual, new WeakReference<?>[0], new int[0], new int[0][]);
    }

    /** As it is now. Called on the threads that build the terrain too, with their own copy of the level: no farther than two blocks. */
    static TinyLight in(final BlockAndTintGetter level, final BlockPos pos, final TinyCells here) {
        final TinyCells[] tiny = new TinyCells[Flood.CUBES];
        final int[] gives = new int[Flood.CUBES];
        final int[][] carried = new int[Flood.CUBES][];
        final int[] levels = new int[Flood.CUBES + SIDES.length + 1];
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = -1; y <= 2; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    final int cube = Flood.cube(x, y, z);
                    at.setWithOffset(pos, x, y, z);
                    final BlockState s = level.getBlockState(at);
                    if (s.is(TinyBlockEntity.BLOCK.get()) && y < 2) {
                        tiny[cube] = cube == Flood.MIDDLE ? here : TinyBlock.in(level, at);
                        carried[cube] = Torches.in(at);
                        final BlockState rest = tiny[cube].rest();
                        // the large world has all the light of a real lamp that was carved, and but a little of a tiny one
                        gives[cube] = levels[cube] = rest == null || rest.getLightEmission(level, at) == 0 ? s.getValue(TinyBlock.LIGHT) : 0;
                    } else if (s.isSolidRender(level, at)) {
                        levels[cube] = packed(Flood.SHUT, s.getLightEmission(level, at));
                    } else {
                        final int light = LevelRenderer.getLightColor(level, s, at);
                        levels[cube] = packed(LightTexture.sky(light), LightTexture.block(light));
                    }
                }
            }
        }
        levels[Flood.CUBES] = LevelRenderer.getLightColor(level, level.getBlockState(pos), pos);
        for (final Direction d : SIDES) {
            at.setWithOffset(pos, d);
            levels[Flood.CUBES + 1 + d.ordinal()] = LevelRenderer.getLightColor(level, level.getBlockState(at), at);
        }
        final TinyLight known = KNOWN.getIfPresent(here);
        if (known != null && known.from(tiny, levels, carried)) return known;

        final Flood.Around around = new Flood.Around();
        final WeakReference<?>[] kept = new WeakReference<?>[tiny.length];
        for (int i = 0; i < tiny.length; i++) {
            if (tiny[i] == null) {
                around.whole(i, levels[i] >> LEVEL, levels[i] & Flood.MOST);
                continue;
            }
            final byte[][] of = of(tiny[i]);
            around.cells(i, of[0], of[1], gives[i]);
            if (carried[i] != null) Torches.tell(carried[i], i, around);
            kept[i] = new WeakReference<>(tiny[i]);
        }
        final TinyLight now = new TinyLight(Flood.of(around), Arrays.copyOfRange(levels, Flood.CUBES, levels.length), kept, levels, carried);
        KNOWN.put(here, now);
        return now;
    }

    private static int packed(final int sky, final int lamp) {
        return sky << LEVEL | lamp;
    }

    private static byte[][] of(final TinyCells cells) {
        byte[][] out = CELLS.getIfPresent(cells);
        if (out == null) CELLS.put(cells, out = new byte[][] {cells.dark(), cells.lamps()});
        return out;
    }

    private boolean from(final TinyCells[] tiny, final int[] levels, final int[][] carried) {
        if (!Arrays.equals(this.levels, levels) || !Arrays.deepEquals(this.carried, carried)) return false;
        for (int i = 0; i < tiny.length; i++) if (tiny[i] != (cells[i] == null ? null : cells[i].get())) return false;
        return true;
    }

    /** Whether all that is drawn with it looks the same with the other. */
    boolean same(final TinyLight other) {
        return this == other || Arrays.equals(usual, other.usual) && light.same(other.light);
    }

    Flood flood() {
        return light;
    }

    /** What the game gives to a face: within, or on a side of the real block. */
    int usual(@Nullable final Direction side) {
        return usual[side == null ? 0 : side.ordinal() + 1];
    }

    /** The light at a spot, for what the game draws. */
    int at(final int spot) {
        final BlockPos p = Spot.place(Spot.cell(spot));
        return LightTexture.pack(light.lamp(p.getX(), p.getY(), p.getZ()), light.sky(p.getX(), p.getY(), p.getZ()));
    }

    /** The light at a spot of tiny blocks that stand in the world, where the terrain was built with them. */
    static int at(final TinyCells cells, final int spot, final int usual) {
        final TinyLight known = KNOWN.getIfPresent(cells);
        return known == null ? usual : known.at(spot);
    }

    /** The light at a place, if tiny blocks are there. In something solid one sees no less than the game says. */
    static int at(final BlockAndTintGetter level, final Vec3 place, final int usual) {
        final BlockPos pos = BlockPos.containing(place);
        if (!level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get())) return usual;
        final TinyCells cells = TinyBlock.in(level, pos);
        final TinyLight known = KNOWN.getIfPresent(cells);
        if (known == null) return usual;
        final int x = in(place.x - pos.getX());
        final int y = in(place.y - pos.getY());
        final int z = in(place.z - pos.getZ());
        return known.light.solid(x, y, z) ? usual : LightTexture.pack(known.light.lamp(x, y, z), known.light.sky(x, y, z));
    }

    private static int in(final double share) {
        return Mth.clamp(Mth.floor(share * TinyCells.SIDE), 0, TinyCells.SIDE - 1);
    }
}
