package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.picture.Scene;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import org.joml.Matrix4f;

/**
 * The sheets of a castle's own picture on the graphics card, and the shader that lays them over each other ({@code picture.fsh}).
 * A picture is one draw, whatever moves in it.
 */
final class Sheets {

    /** So far into a PNG its width and height are told. */
    private static final int PNG_HEAD = 24;

    private final Scene scene;
    private final ShaderInstance shader;
    private final Map<String, DynamicTexture> sheets = new LinkedHashMap<>();

    /** @param files the files of its folder in the castle, by name */
    Sheets(final Map<String, byte[]> files) throws IOException {
        scene = Scene.read(new String(file(files, "picture.json"), StandardCharsets.UTF_8));
        try (NativeImage sky = image(files, "sky"); NativeImage dark = image(files, "dark"); NativeImage full = image(files, "full"); NativeImage gold = image(files, "gold"); NativeImage when = image(files, "when");
                NativeImage far = image(files, scene.strips().get(0).file()); NativeImage middle = image(files, scene.strips().get(1).file()); NativeImage near = image(files, scene.strips().get(2).file())) {
            // what `when` says goes along in two of the others, where nobody needs to see through them
            for (int y = 0; y < scene.high(); y++) {
                for (int x = 0; x < scene.wide(); x++) {
                    final int w = when.getPixelRGBA(x, y), lively = FastColor.ABGR32.green(w), moves = lively > 191 ? 128 : lively > 63 ? 192 : 255;
                    full.setPixelRGBA(x, y, FastColor.ABGR32.color(moves, full.getPixelRGBA(x, y)));
                    gold.setPixelRGBA(x, y, FastColor.ABGR32.color(FastColor.ABGR32.red(w), gold.getPixelRGBA(x, y)));
                }
            }
            // before any sheet: if the card can't have it, nothing is left behind
            shader = new ShaderInstance(Minecraft.getInstance().getResourceManager(), ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "picture"), DefaultVertexFormat.POSITION_TEX);
            keep("Sky", sky);
            keep("Dark", dark);
            keep("Full", full);
            keep("Gold", gold);
            keep("Far", far);
            keep("Middle", middle);
            keep("Near", near);
        }
        shader.safeGetUniform("Moon").set((float) scene.moon().x(), (float) scene.moon().y(), (float) scene.moon().radius());
        shader.safeGetUniform("Dip").set((float) scene.dip().x(), (float) scene.dip().wide(), (float) scene.dip().deep());
        shader.safeGetUniform("Speeds").set((float) scene.strips().get(0).speed(), (float) scene.strips().get(1).speed(), (float) scene.strips().get(2).speed());
    }

    private static byte[] file(final Map<String, byte[]> files, final String name) throws IOException {
        final byte[] is = files.get(name);
        if (is == null) throw new IOException("there is no picture/" + name);
        return is;
    }

    private NativeImage image(final Map<String, byte[]> files, final String name) throws IOException {
        final byte[] is = file(files, name + ".png");
        if (is.length < PNG_HEAD) throw new IOException("picture/" + name + ".png is no picture");
        // before it is unpacked: a small file can hold a picture that fills the memory
        final ByteBuffer head = ByteBuffer.wrap(is);
        final int wide = head.getInt(16), high = head.getInt(20);
        if (wide != scene.wide() || high != scene.high()) throw new IOException("picture/" + name + ".png is " + wide + " by " + high + ", and picture.json says " + scene.wide() + " by " + scene.high());
        return NativeImage.read(new ByteArrayInputStream(is));
    }

    private void keep(final String name, final NativeImage image) {
        final DynamicTexture t = new DynamicTexture(image);
        t.setFilter(false, false);
        // the graphics card has it now
        t.setPixels(null);
        sheets.put(name, t);
    }

    Scene scene() {
        return scene;
    }

    /** One of them: Sky, Dark, Full, Gold, Far, Middle or Near. */
    DynamicTexture sheet(final String name) {
        return sheets.get(name);
    }

    void free() {
        // not by closing them: without its pixels such a one believes that it is closed
        sheets.values().forEach(DynamicTexture::releaseId);
        shader.close();
    }

    /** All of the window. {@code at} turns pixels of the screen into places of what is drawn into. */
    void draw(final Matrix4f at, final double wide, final double high, final double shown, final double time) {
        for (final Map.Entry<String, DynamicTexture> e : sheets.entrySet()) shader.setSampler(e.getKey(), e.getValue());
        shader.safeGetUniform("Shown").set((float) shown);
        shader.safeGetUniform("Seconds").set((float) time);
        final double[] part = scene.part(wide, high);
        final float w = (float) wide, h = (float) high, left = (float) part[0], top = (float) part[1], right = (float) part[2], bottom = (float) part[3];
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(at, 0, 0, 0).setUv(left, top);
        b.addVertex(at, 0, h, 0).setUv(left, bottom);
        b.addVertex(at, w, h, 0).setUv(right, bottom);
        b.addVertex(at, w, 0, 0).setUv(right, top);
        RenderSystem.disableBlend();
        RenderSystem.setShader(() -> shader);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableBlend();
    }
}
