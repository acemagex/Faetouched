package dev.acemagex.heddle.client.effect;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.heddle.effect.EffectLayer;
import dev.acemagex.heddle.effect.SpriteField;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * One layer in the world: to the game a single particle, which draws all of the layer's sprites. So it is drawn by the
 * game's own particle pass and shader, which Iris puts a shader pack's own in place of; a shader of ours would be drawn
 * nowhere under one. A layer of vanilla particles has a cloud too, which only lets them go. Client thread only. Internal.
 */
final class LayerCloud extends Particle {

    /** Light added to what is behind it. */
    private static final ParticleRenderType GLOW = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(final Tesselator tesselator, final TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            // Fabulous graphics draw particles into a picture of their own and drop what has no alpha there
            if (Minecraft.useShaderTransparency()) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            else RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public String toString() {
            return "HEDDLE_GLOW";
        }
    };

    /** Laid over what is behind it. The game's own sheet writes depth, and a soft sprite would cut a square out of the next. */
    private static final ParticleRenderType LAID = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(final Tesselator tesselator, final TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public String toString() {
            return "HEDDLE_LAID";
        }
    };

    private static final int BRIGHT = 0xF000F0;
    /** The particle shader draws nothing below an opacity of a tenth. */
    private static final int SEEN = 26;

    private final LayeredEffects effects;
    private final MomentRun run;
    private final EffectLayer layer;
    private final SpriteField field;
    private final TextureAtlasSprite[] frames;
    private final int[] colours;
    private final @Nullable ParticleOptions vanilla;
    private float owed;
    /** The last tick of the layer whose sprites were let go: a run begun by a packet is a tick old before the game first ticks its clouds. */
    private int done = -1;
    private long ticked;

    LayerCloud(final LayeredEffects effects, final MomentRun run, final EffectLayer layer, final TextureAtlasSprite[] frames, final @Nullable ParticleOptions vanilla) {
        super(run.level, run.now().at().x, run.now().at().y, run.now().at().z);
        this.effects = effects;
        this.run = run;
        this.layer = layer;
        this.frames = frames;
        this.vanilla = vanilla;
        this.field = new SpriteField(layer, run.ask.scale(), random::nextFloat);
        this.colours = layer.colour().table(run.ask.gem(), run.ask.wood());
        this.hasPhysics = false;
        this.ticked = effects.clock();
    }

    /** In place of one the game threw away: it lets go only what is still to come. */
    LayerCloud from(final LayerCloud lost) {
        done = lost.done;
        return this;
    }

    EffectLayer layer() {
        return layer;
    }

    int sprites() {
        return field.count();
    }

    /** Whether it is still in the game's hands: the game throws all of its particles away at once at a change of level or a reload. */
    boolean here(final long clock) {
        return isAlive() && clock - ticked < 5;
    }

    @Override
    public void tick() {
        final long from = System.nanoTime();
        ticked = effects.clock();
        run.refresh(ticked);
        final MomentRun.Place now = run.now();
        xo = x;
        yo = y;
        zo = z;
        if (layer.follow()) {
            x = now.at().x;
            y = now.at().y;
            z = now.at().z;
        }
        field.tick(now.way());
        // a run stopped before its first tick, as one that lasts a single tick is, still shows how it begins
        final int t = !run.stopped() ? Math.min(run.age(layer), layer.ticks(run.ask.ticks()) - 1) : layer.start() == 0 && !run.replaced() ? 0 : -1;
        if (done < t && !layer.glow()) field.lit(lightAt(now.at()));
        while (done < t) letGo(++done, now);
        if (run.over(layer) && field.count() == 0) remove();
        final long took = System.nanoTime() - from;
        effects.all.tickNanos += took;
        if (run.meter != null) run.meter.tickNanos += took;
    }

    /** What the world's light is there; each sprite keeps what it began in, so a trail out of a bright hall is dark in a cave. */
    private int lightAt(final Vec3 at) {
        final BlockPos p = BlockPos.containing(at);
        return level.hasChunkAt(p) ? LevelRenderer.getLightColor(level, p) : 0;
    }

    private void letGo(final int t, final MomentRun.Place now) {
        final float share = effects.share(now.at());
        if (share <= 0) return;
        float n = 0;
        if (layer.burst() > 0 && (t == 0 || layer.every() > 0 && t % layer.every() == 0)) n = Math.max(1, layer.burst() * share);
        owed += layer.rate().at(t / (float) layer.ticks(run.ask.ticks())) / 20F * share;
        n += (int) owed;
        owed -= (int) owed;
        for (int i = Math.round(n); i > 0; i--) one(now);
    }

    private void one(final MomentRun.Place now) {
        // between two points: anywhere along the way; on the move: anywhere it has been in this tick, or a fast bolt's trail has gaps
        final Vec3 at = now.to().isPresent() ? now.at().lerp(now.to().get(), random.nextFloat())
                : layer.follow() ? now.at() : run.before().at().lerp(now.at(), random.nextFloat());
        if (vanilla == null) {
            if (effects.room() && field.add(now.way(), (float) (at.x - x), (float) (at.y - y), (float) (at.z - z))) effects.added();
            return;
        }
        final SpriteField.Start b = field.begin(now.way());
        level.addParticle(vanilla, at.x + b.at().x, at.y + b.at().y, at.z + b.at().z, b.motion().x, b.motion().y, b.motion().z);
    }

    @Override
    public void render(final VertexConsumer to, final Camera camera, final float partial) {
        final int n = field.count();
        if (n == 0) return;
        final long from = System.nanoTime();
        final Vec3 eye = camera.getPosition();
        final float bx = (float) (Mth.lerp(partial, xo, x) - eye.x);
        final float by = (float) (Mth.lerp(partial, yo, y) - eye.y);
        final float bz = (float) (Mth.lerp(partial, zo, z) - eye.z);
        final Vector3f right;
        final Vector3f up;
        final Vector3f way = run.now().way();
        final boolean flat = layer.facing() == EffectLayer.Facing.FLAT;
        if (flat) {
            right = SpriteField.side(way);
            up = new Vector3f(way).cross(right);
        } else {
            right = new Vector3f(camera.getLeftVector()).negate();
            up = new Vector3f(camera.getUpVector());
        }
        final Vector3f a = new Vector3f();
        final Vector3f b = new Vector3f();
        for (int i = 0; i < n; i++) {
            final float share = field.share(i, partial);
            final int alpha = Math.round(layer.opacity().at(share) * 255);
            final float half = layer.size().at(share) * field.size(i) / 2;
            if (alpha < SEEN || half <= 0) continue;
            axes(i, partial, right, up, half, a, b);
            final int argb = alpha << 24 | colours[Math.round(share * (colours.length - 1))];
            final TextureAtlasSprite f = frames[Math.min(frames.length - 1, (int) (share * frames.length))];
            final float px = bx + field.x(i, partial);
            final float py = by + field.y(i, partial);
            final float pz = bz + field.z(i, partial);
            final int light = layer.glow() ? BRIGHT : field.light(i);
            // the game draws one side only: a flat one seen from behind has its corners written the other way round
            final boolean behind = flat && way.x * px + way.y * py + way.z * pz > 0;
            for (int k = 0; k < 4; k++) {
                final int c = behind ? 3 - k : k;
                final int w = c < 2 ? 1 : -1;
                final int t = c == 1 || c == 2 ? 1 : -1;
                to.addVertex(px + w * a.x + t * b.x, py + w * a.y + t * b.y, pz + w * a.z + t * b.z)
                        .setUv(w > 0 ? f.getU1() : f.getU0(), t > 0 ? f.getV0() : f.getV1()).setColor(argb).setLight(light);
            }
        }
        final long took = System.nanoTime() - from;
        effects.all.drawNanos += took;
        if (run.meter != null) run.meter.drawNanos += took;
    }

    /** A sprite's half width and half height as two arrows: drawn out along its motion as it is seen, or turned by its roll. */
    private void axes(final int i, final float partial, final Vector3f right, final Vector3f up, final float half, final Vector3f a, final Vector3f b) {
        if (layer.stretch() > 0) {
            final float mx = field.motion(i, 0);
            final float my = field.motion(i, 1);
            final float mz = field.motion(i, 2);
            final float r = mx * right.x + my * right.y + mz * right.z;
            final float u = mx * up.x + my * up.y + mz * up.z;
            final float seen = (float) Math.sqrt(r * r + u * u);
            if (seen > 1.0E-4F) {
                final float along = half + seen * 20 * layer.stretch() / 2;
                b.set(right).mul(r / seen).add(up.x * u / seen, up.y * u / seen, up.z * u / seen).mul(along);
                a.set(right).mul(u / seen).sub(up.x * r / seen, up.y * r / seen, up.z * r / seen).mul(half);
                return;
            }
        }
        final float roll = field.roll(i, partial);
        final float cos = roll == 0 ? half : Mth.cos(roll) * half;
        final float sin = roll == 0 ? 0 : Mth.sin(roll) * half;
        a.set(right.x * cos + up.x * sin, right.y * cos + up.y * sin, right.z * cos + up.z * sin);
        b.set(up.x * cos - right.x * sin, up.y * cos - right.y * sin, up.z * cos - right.z * sin);
    }

    @Override
    public AABB getRenderBoundingBox(final float partial) {
        final double far = field.reach() + layer.size().most() * run.ask.scale() + 2;
        return new AABB(x - far, y - far, z - far, x + far, y + far, z + far);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return vanilla != null ? ParticleRenderType.NO_RENDER : layer.glow() ? GLOW : LAID;
    }
}
