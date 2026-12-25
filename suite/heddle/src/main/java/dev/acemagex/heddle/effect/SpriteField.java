package dev.acemagex.heddle.effect;

import java.util.Arrays;
import org.joml.Vector3f;

/**
 * A layer's sprites: where each is, how fast, how old. Plain arrays, so that hundreds cost one object and are walked in
 * order. Places are blocks from the field's own middle, speeds blocks a tick. Pure; one thread. Internal.
 */
public final class SpriteField {

    /** A source of chance, 0 up to 1. */
    @FunctionalInterface
    public interface Chance {
        float next();
    }

    /** What each sprite keeps, in this order. */
    private static final int X = 0, Y = 1, Z = 2, OX = 3, OY = 4, OZ = 5, VX = 6, VY = 7, VZ = 8, CX = 9, CY = 10, CZ = 11, LIFE = 12, SIZE = 13, ROLL = 14, SPIN = 15;
    private static final int KEPT = 16;

    private final EffectLayer layer;
    private final Chance chance;
    private final float scale;
    private final float keep;
    private final float lift;
    private final float swirl;
    private float[] s = new float[KEPT * 16];
    private int[] age = new int[16];
    private int[] light = new int[16];
    private int lit;
    private int count;
    private float reach;

    /** @param scale the size it is played at: multiplies every distance, speed and size */
    public SpriteField(final EffectLayer layer, final float scale, final Chance chance) {
        this.layer = layer;
        this.scale = scale;
        this.chance = chance;
        this.keep = layer.drag() >= 1 ? 0 : (float) Math.pow(1 - layer.drag(), 1 / 20.0);
        this.lift = layer.lift() * scale / 400F;
        this.swirl = (float) Math.toRadians(layer.swirl() / 20F);
    }

    /**
     * Where a sprite begins and how fast it goes.
     *
     * @param at     its place, from where the layer is
     * @param motion blocks a tick
     */
    public record Start(Vector3f at, Vector3f motion) { }

    /** A new sprite's beginning, by the layer's shape. {@code way} is the effect's direction, of length 1. */
    public Start begin(final Vector3f way) {
        final Vector3f side = side(way);
        final Vector3f up = new Vector3f(way).cross(side);
        final Vector3f out;
        final float far;
        switch (layer.shape()) {
            case RING, DISC -> {
                final double turn = chance.next() * Math.PI * 2;
                out = new Vector3f(side).mul((float) Math.cos(turn)).add(up.mul((float) Math.sin(turn)));
                far = layer.shape() == EffectLayer.Shape.RING ? layer.radius() : layer.radius() * (float) Math.sqrt(chance.next());
            }
            default -> {
                final float z = chance.next() * 2 - 1;
                final double turn = chance.next() * Math.PI * 2;
                final float flat = (float) Math.sqrt(Math.max(0, 1 - z * z));
                out = new Vector3f(flat * (float) Math.cos(turn), z, flat * (float) Math.sin(turn));
                far = switch (layer.shape()) {
                    case SPHERE -> layer.radius();
                    case BALL -> layer.radius() * (float) Math.cbrt(chance.next());
                    default -> 0;
                };
            }
        }
        final Vector3f motion = new Vector3f(out).mul(layer.speed().at(chance.next())).add(new Vector3f(way).mul(layer.push())).mul(scale / 20F);
        return new Start(out.mul(far * scale), motion);
    }

    /** Any direction across this one, of length 1. */
    public static Vector3f side(final Vector3f way) {
        return (Math.abs(way.y) < 0.99F ? new Vector3f(way).cross(0, 1, 0) : new Vector3f(way).cross(1, 0, 0)).normalize();
    }

    /** Lets one go: its beginning, moved to {@code from}; false when the layer has as many as it may. */
    public boolean add(final Vector3f way, final float fromX, final float fromY, final float fromZ) {
        if (count >= EffectLayer.MAX_SPRITES) return false;
        if (count == age.length) {
            age = Arrays.copyOf(age, count * 2);
            light = Arrays.copyOf(light, count * 2);
            s = Arrays.copyOf(s, count * 2 * KEPT);
        }
        final Start b = begin(way);
        final int i = count++ * KEPT;
        s[i + X] = s[i + OX] = b.at().x + fromX;
        s[i + Y] = s[i + OY] = b.at().y + fromY;
        s[i + Z] = s[i + OZ] = b.at().z + fromZ;
        s[i + VX] = b.motion().x;
        s[i + VY] = b.motion().y;
        s[i + VZ] = b.motion().z;
        s[i + CX] = fromX;
        s[i + CY] = fromY;
        s[i + CZ] = fromZ;
        s[i + LIFE] = Math.max(1, Math.round(layer.life().at(chance.next())));
        s[i + SIZE] = (1 - layer.vary() * chance.next()) * scale;
        s[i + ROLL] = layer.spin().least() == 0 && layer.spin().most() == 0 ? 0 : chance.next() * (float) Math.PI * 2;
        s[i + SPIN] = (float) Math.toRadians(layer.spin().at(chance.next()) / 20F);
        age[count - 1] = 0;
        light[count - 1] = lit;
        reach = Math.max(reach, furthest(i));   // or it is not drawn in its first tick when it is far from the middle
        return true;
    }

    /** A tick for every sprite: those whose life is over are gone. {@code way} is what a swirl turns about. */
    public void tick(final Vector3f way) {
        final float cos = (float) Math.cos(swirl);
        final float sin = (float) Math.sin(swirl);
        reach = 0;
        for (int n = 0; n < count; ) {
            final int i = n * KEPT;
            if (++age[n] >= s[i + LIFE]) {
                count--;
                System.arraycopy(s, count * KEPT, s, i, KEPT);   // the last one takes its place
                age[n] = age[count];
                light[n] = light[count];
                continue;
            }
            s[i + OX] = s[i + X];
            s[i + OY] = s[i + Y];
            s[i + OZ] = s[i + Z];
            s[i + VY] += lift;
            s[i + X] += s[i + VX];
            s[i + Y] += s[i + VY];
            s[i + Z] += s[i + VZ];
            s[i + VX] *= keep;
            s[i + VY] *= keep;
            s[i + VZ] *= keep;
            if (swirl != 0) {
                turn(i + X, i + CX, way, cos, sin);
                turn(i + VX, -1, way, cos, sin);
            }
            reach = Math.max(reach, furthest(i));
            n++;
        }
    }

    private float furthest(final int i) {
        return Math.max(Math.abs(s[i + X]), Math.max(Math.abs(s[i + Y]), Math.abs(s[i + Z])));
    }

    /** The light the sprites added from now on keep. */
    public void lit(final int now) {
        lit = now;
    }

    public int light(final int n) {
        return light[n];
    }

    /** Turns three numbers about a direction of length 1, through the point kept at {@code middle}, or through 0. */
    private void turn(final int at, final int middle, final Vector3f k, final float cos, final float sin) {
        final float mx = middle < 0 ? 0 : s[middle];
        final float my = middle < 0 ? 0 : s[middle + 1];
        final float mz = middle < 0 ? 0 : s[middle + 2];
        final float x = s[at] - mx;
        final float y = s[at + 1] - my;
        final float z = s[at + 2] - mz;
        final float along = (k.x * x + k.y * y + k.z * z) * (1 - cos);
        s[at] = mx + x * cos + (k.y * z - k.z * y) * sin + k.x * along;
        s[at + 1] = my + y * cos + (k.z * x - k.x * z) * sin + k.y * along;
        s[at + 2] = mz + z * cos + (k.x * y - k.y * x) * sin + k.z * along;
    }

    public int count() {
        return count;
    }

    /** How far from the middle its sprites are, at most along one axis. */
    public float reach() {
        return reach;
    }

    public float x(final int n, final float partial) {
        return between(n, OX, X, partial);
    }

    public float y(final int n, final float partial) {
        return between(n, OY, Y, partial);
    }

    public float z(final int n, final float partial) {
        return between(n, OZ, Z, partial);
    }

    private float between(final int n, final int old, final int now, final float partial) {
        final float a = s[n * KEPT + old];
        return a + (s[n * KEPT + now] - a) * partial;
    }

    /** Its motion, blocks a tick, along an axis: 0, 1 or 2. */
    public float motion(final int n, final int axis) {
        return s[n * KEPT + VX + axis];
    }

    /** How far through its life it is, 0 to 1. */
    public float share(final int n, final float partial) {
        return Math.min(1, (age[n] + partial) / s[n * KEPT + LIFE]);
    }

    /** What its size is multiplied by: the scale it is played at and its own difference. */
    public float size(final int n) {
        return s[n * KEPT + SIZE];
    }

    /** How far it is turned in its own plane, in radians. */
    public float roll(final int n, final float partial) {
        return s[n * KEPT + ROLL] + s[n * KEPT + SPIN] * (age[n] + partial);
    }
}
