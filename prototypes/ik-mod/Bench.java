import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.shapes.*;
import org.joml.*;
import software.bernie.geckolib.cache.object.GeoBone;

/** Throwaway: cost of one creature's frame: bones to matrices, two legs solved, ground read under two feet. */
public class Bench {
    static final int SZ = 64;
    static PalettedContainer<BlockState>[] secs;
    static BlockState at(int x, int y, int z) { // a section array as a chunk holds it, without the chunk map lookup
        return secs[((x & 63) >> 4) * 4 + ((z & 63) >> 4)].get(x & 15, y & 15, z & 15);
    }
    static int reads;
    /** Highest top of a collision box at (x, z) from y0 + up down to y0 - down. */
    static double ground(double x, double z, double y0, double up, double down, BlockPos.MutableBlockPos p) {
        int bx = (int) java.lang.Math.floor(x), bz = (int) java.lang.Math.floor(z);
        int top = (int) java.lang.Math.floor(y0 + up), bot = (int) java.lang.Math.floor(y0 - down) - 1;
        for (int y = top; y >= bot; y--) {
            reads++;
            BlockState s = at(bx, y, bz);
            if (s.isAir()) continue;
            VoxelShape sh = s.getCollisionShape(EmptyBlockGetter.INSTANCE, p.set(bx, y, bz));
            if (sh.isEmpty()) continue;
            double m = sh.max(Direction.Axis.Y, z - bz, x - bx);
            if (m > -1e9 && y + m <= y0 + up) return y + m;
        }
        return Double.NaN;
    }
    static final Matrix4f M = new Matrix4f();
    static final Vector3f hip = new Vector3f(), knee = new Vector3f(), sole = new Vector3f();
    static void bone(Matrix4f m, GeoBone b) {
        m.translate(-b.getPosX() / 16f, b.getPosY() / 16f, b.getPosZ() / 16f).translate(b.getPivotX() / 16f, b.getPivotY() / 16f, b.getPivotZ() / 16f);
        m.rotateZYX(b.getRotZ(), b.getRotY(), b.getRotX()).translate(-b.getPivotX() / 16f, -b.getPivotY() / 16f, -b.getPivotZ() / 16f);
    }
    static float leg(GeoBone root, GeoBone thigh, GeoBone shin, double g) {
        M.identity(); bone(M, root);
        M.transformPosition(thigh.getPivotX() / 16f, thigh.getPivotY() / 16f, thigh.getPivotZ() / 16f, hip);
        bone(M, thigh); M.transformPosition(shin.getPivotX() / 16f, shin.getPivotY() / 16f, shin.getPivotZ() / 16f, knee);
        bone(M, shin); M.transformPosition(shin.getPivotX() / 16f, 0, 0, sole);
        float u = hip.distance(knee), l = knee.distance(sole);
        float tx = sole.x, ty = (float) g, tz = sole.z;
        float dx = tx - hip.x, dy = ty - hip.y, dz = tz - hip.z;
        float r = (float) java.lang.Math.sqrt(dx * dx + dy * dy + dz * dz);
        r = java.lang.Math.min(java.lang.Math.max(r, java.lang.Math.abs(u - l) + 1e-3f), u + l - 1e-3f);
        float k = (float) java.lang.Math.acos((u * u + l * l - r * r) / (2 * u * l));
        float th = (float) java.lang.Math.acos((u * u + r * r - l * l) / (2 * u * r));
        float pitch = (float) java.lang.Math.atan2(-dz, -dy);
        Quaternionf q = new Quaternionf().rotateX(pitch + th);
        Vector3f e = q.getEulerAnglesZYX(new Vector3f());
        thigh.setRotX(e.x); shin.setRotX((float) -(java.lang.Math.PI - k));
        return e.x;
    }
    static GeoBone mk(GeoBone p, String n, float x, float y, float z) { GeoBone b = new GeoBone(p, n, false, 0d, false, false); b.updatePivot(x, y, z); b.saveInitialSnapshot(); return b; }

    @SuppressWarnings("unchecked")
    public static void main(String[] a) {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        secs = new PalettedContainer[16];
        java.util.Random rnd = new java.util.Random(1);
        BlockState[] pal = { Blocks.STONE.defaultBlockState(), Blocks.OAK_STAIRS.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), Blocks.SHORT_GRASS.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.SNOW.defaultBlockState() };
        for (int i = 0; i < 16; i++) {
            secs[i] = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) { int h = 7 + rnd.nextInt(2); for (int y = 0; y <= h; y++) secs[i].set(x, y, z, pal[0]); if (rnd.nextInt(3) == 0) secs[i].set(x, h + 1, z, pal[1 + rnd.nextInt(5)]); }
        }
        GeoBone root = mk(null, "r", 0, 0, 0), lt = mk(root, "lt", -7, 38, 0), ls = mk(lt, "ls", -7, 22, 0), rt = mk(root, "rt", 7, 38, 0), rs = mk(rt, "rs", 7, 22, 0);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        double sink = 0;
        int n = 400_000;
        for (int round = 0; round < 8; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) {
                lt.setRotX(0.3f); ls.setRotX(-0.2f); rt.setRotX(-0.25f); rs.setRotX(-0.28f);
                sink += leg(root, lt, ls, 0.25) + leg(root, rt, rs, -0.1);
            }
            long t1 = System.nanoTime(); reads = 0;
            for (int i = 0; i < n; i++) {
                double x = (i * 0.37) % 64, z = (i * 0.61) % 64;
                // each foot: three points of its sole, and one where it will land
                for (int f = 0; f < 8; f++) sink += ground(x + f * 0.3, z + (f & 3) * 0.2, 9, 1.25, 1.25, p);
            }
            long t2 = System.nanoTime();
            System.out.printf("round %d: two legs %.0f ns; 8 ground points %.0f ns (%.1f block reads)%n", round, (t1 - t0) / (double) n, (t2 - t1) / (double) n, reads / (double) n);
        }
        System.out.println(sink);
        // exactness: stairs, slab, fence at points
        BlockState st = Blocks.OAK_STAIRS.defaultBlockState();
        VoxelShape s = st.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        System.out.println("stairs (facing north) back " + s.max(Direction.Axis.Y, 0.25, 0.5) + " front " + s.max(Direction.Axis.Y, 0.75, 0.5)
            + "; fence centre " + Blocks.OAK_FENCE.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y, 0.5, 0.5) + " corner " + Blocks.OAK_FENCE.defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y, 0.1, 0.1)
            + "; snow 3 layers " + Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y, 0.5, 0.5));
        // GeckoLib's "changed" flags: what our writes leave behind
        GeoBone b = mk(null, "b", 0, 0, 0); b.setRotX(1); System.out.println("flag after a write: " + b.hasRotationChanged());
    }
}
