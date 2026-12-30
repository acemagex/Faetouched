package dev.acemagex.effluvia.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.cloud.CloudFaces;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * Lays the gas's colour over the finished level while the camera is in it, a shader pack's last pass included and with the
 * interface hidden too. Colour and cover are those of the cloud's own texture, so they follow whatever art a pack gives it.
 */
final class GasViewDraw {

    /** The game darkens a block's sides by 0.6 and 0.8, and the tint stands in for a side. */
    private static final float SIDE = 0.8F;

    /** The mean of a texture: its colour, each part 0 to 1, and how much it covers. */
    private record Mean(Vector3f colour, float cover) {
    }

    private final GasView view = new GasView();
    private final Map<TextureAtlasSprite, Mean> means = new IdentityHashMap<>();
    private final Vector3f colour = new Vector3f();
    /** The player's own camera, as the frame began: Immersive Portals draws other views as whole levels in between. */
    @Nullable
    private Camera own;
    @Nullable
    private ClientLevel level;
    private long last;

    void frame() {
        own = Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    /** The textures are new, so what is known of the old ones is worth nothing. */
    void forget() {
        means.clear();
    }

    void render(final RenderLevelStageEvent event) {
        final Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || mc.level == null || own == null || event.getCamera() != own) {
            return;
        }
        if (level != mc.level) {
            level = mc.level;
            view.reset();
        }
        final long now = System.nanoTime();
        final double seconds = Mth.clamp((now - last) / 1e9, 0, 0.1);
        last = now;
        // Nothing nearer than this is drawn, so a face is gone before the eye itself is through it: a frame with neither flashes.
        final Vec3 look = new Vec3(own.getLookVector());
        final Vec3 eye = own.getPosition().add(look.scale(GameRenderer.PROJECTION_Z_NEAR));
        final BlockPos cell = BlockPos.containing(eye);
        final BlockState state = level.getBlockState(cell);
        GasView.Here here = null;
        if (state.getBlock() instanceof final CloudBlock cloud) {
            final Mean mean = means.computeIfAbsent(mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(state), GasViewDraw::mean);
            final int layers = state.getValue(CloudBlock.LAYERS);
            final boolean rising = cloud.look().rising();
            final double depth = rising ? cell.getY() + 1 - eye.y : eye.y - cell.getY();
            here = new GasView.Here(cloud, cell, rising, layers, depth * CloudFaces.FULL <= layers, mean.cover);
            final int tint = cloud.look().tint();
            final float light = SIDE * brightness(mc, level, cell, event.getPartialTick().getGameTimeDeltaPartialTick(false));
            final Vector3f aim = new Vector3f((tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F).mul(mean.colour).mul(light);
            colour.lerp(aim, view.strength() < 0.01 ? 1 : (float) GasView.eased(seconds));
        }
        view.step(here, eye, look, seconds);
        if (view.strength() > 0.002) {
            draw(mc, colour, (float) view.strength());
        }
    }

    private static Mean mean(final TextureAtlasSprite sprite) {
        final int width = sprite.contents().width();
        final int height = sprite.contents().height();
        final Vector3f sum = new Vector3f();
        float cover = 0;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                final int pixel = sprite.getPixelRGBA(0, x, y); // red is the lowest byte
                final float alpha = (pixel >>> 24) / 255F;
                sum.add(new Vector3f(pixel & 255, pixel >> 8 & 255, pixel >> 16 & 255).mul(alpha / 255F));
                cover += alpha;
            }
        }
        return new Mean(cover > 0 ? sum.div(cover) : sum, cover / (width * height));
    }

    /** About what the game's light map makes of the light here, so that gas doesn't glow in the dark. */
    private static float brightness(final Minecraft mc, final ClientLevel level, final BlockPos cell, final float partialTick) {
        final float sky = LightTexture.getBrightness(level.dimensionType(), level.getBrightness(LightLayer.SKY, cell)) * level.getSkyDarken(partialTick);
        final float block = LightTexture.getBrightness(level.dimensionType(), level.getBrightness(LightLayer.BLOCK, cell));
        float light = Math.max(sky, block);
        if (mc.player != null && mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
            light = Math.max(light, GameRenderer.getNightVisionScale(mc.player, partialTick));
        }
        final float raised = 1 - (1 - light) * (1 - light) * (1 - light) * (1 - light);
        return Mth.lerp(0.04F, Mth.lerp(mc.options.gamma().get().floatValue(), light, raised), 0.75F);
    }

    /** One quad over the whole picture. */
    private static void draw(final Minecraft mc, final Vector3f colour, final float strength) {
        final Matrix4f projection = RenderSystem.getProjectionMatrix();
        final VertexSorting sorting = RenderSystem.getVertexSorting();
        final Matrix4fStack model = RenderSystem.getModelViewStack();
        model.pushMatrix();
        try {
            model.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
            mc.getMainRenderTarget().bindWrite(false);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.colorMask(true, true, true, false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            final BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            quad.addVertex(-1, -1, 0).setColor(colour.x, colour.y, colour.z, strength);
            quad.addVertex(1, -1, 0).setColor(colour.x, colour.y, colour.z, strength);
            quad.addVertex(1, 1, 0).setColor(colour.x, colour.y, colour.z, strength);
            quad.addVertex(-1, 1, 0).setColor(colour.x, colour.y, colour.z, strength);
            BufferUploader.drawWithShader(quad.buildOrThrow());
        } finally {
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            model.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
        }
    }
}
