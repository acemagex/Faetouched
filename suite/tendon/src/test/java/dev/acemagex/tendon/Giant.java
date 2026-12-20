package dev.acemagex.tendon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.tendon.client.Frames;
import dev.acemagex.tendon.compat.geckolib.client.GeoBones;
import dev.acemagex.tendon.core.CreatureFile;
import dev.acemagex.tendon.core.Ground;
import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.Rig;
import dev.acemagex.tendon.core.Walker;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.loading.json.raw.ModelProperties;
import software.bernie.geckolib.util.RenderUtil;

/** A 5-block biped in GeckoLib's own bones ({@code giant.json}), walked, drawn and measured through GeckoLib's own code. */
public final class Giant {

    /** The most the elbows fold, in the next giant made. */
    public static double FOLD = 125;

    public final GeoBones bones;
    public final Object[] handles;
    public final Rig rig;
    public final Walker walker;
    private final Map<String, GeoBone> byName = new HashMap<>();
    private final JsonObject data;
    private final Pose pose;
    public double seconds;
    /** The size set on the model and the creature's own size, and an ankle's height in pixels (0: no foot bone). */
    public double modelSize = 1;
    public double ownSize = 1;
    private final double ankle;
    private double answered = Double.NaN;

    private final boolean eased;
    private JsonObject tracks;

    public Giant(final double ankle, final double crouch) {
        this("/giant.json", null, ankle, file(ankle > 0, crouch));
    }

    /** The four-footed gaits' model: its own foot bones, its clips played straight between their keys. */
    public static Giant beast(final String clip, final String file) {
        return new Giant("/beast.json", clip, 0, file);
    }

    private Giant(final String model, final String clip, final double ankle, final String written) {
        this.ankle = ankle;
        this.eased = clip == null;
        try (Reader in = new InputStreamReader(Giant.class.getResourceAsStream(model), StandardCharsets.UTF_8)) {
            data = JsonParser.parseReader(in).getAsJsonObject();
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
        final JsonObject played = clip == null ? data : data.getAsJsonObject("clips").getAsJsonObject(clip);
        seconds = played.get("seconds").getAsDouble();
        tracks = played.getAsJsonObject("tracks");
        GeoBone top = null;
        for (final JsonElement e : data.getAsJsonArray("bones")) {
            final JsonObject o = e.getAsJsonObject();
            final String parent = o.get("parent").isJsonNull() ? null : o.get("parent").getAsString();
            final JsonArray p = o.getAsJsonArray("pivot");
            final GeoBone b = bone(parent, o.get("name").getAsString(), p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat());
            if (o.get("boxes").getAsInt() > 0) b.getCubes().add(new GeoCube(null, null, null, null, 0, false));
            if (parent == null) top = b;
        }
        if (ankle > 0) for (final String side : new String[] {"left", "right"}) bone(side + "_shin", side + "_foot", byName.get(side + "_shin").getPivotX(), (float) ankle, 0);
        bones = new GeoBones(new BakedGeoModel(List.of(top), (ModelProperties) null), null);
        final List<String> problems = new ArrayList<>();
        final CreatureFile file = CreatureFile.read(JsonParser.parseString(written), problems);
        rig = file == null ? null : Rig.fit(file, bones, problems);
        if (rig == null) throw new IllegalStateException(String.join("; ", problems));
        handles = bones.find(rig.bones);
        walker = new Walker(rig);
        walker.measured = true;
        pose = rig.newPose();
    }

    static String file(final boolean foot, final double crouch) {
        final StringBuilder s = new StringBuilder("{\"entity\": \"test:giant\", \"top\": \"leshy\", \"lower\": [\"body\", \"left_leg\", \"right_leg\"], \"crouch\": " + crouch + ", \"limbs\": {");
        for (final String side : new String[] {"left", "right"}) {
            s.append(side.equals("right") ? ", " : "").append("\"").append(side).append("\": {\"kind\": \"leg\", \"upper\": \"").append(side).append("_leg\", \"bend\": \"").append(side)
                .append("_shin\", ").append(foot ? "\"end\": \"" + side + "_foot\", " : "").append("\"points\": \"forward\", \"sole\": [-8, 8], \"width\": 8}");
        }
        for (final String side : new String[] {"left", "right"}) {
            final String x = side.equals("left") ? "-" : "";
            s.append(", \"").append(side).append(" arm\": {\"kind\": \"arm\", \"upper\": \"").append(side).append("_arm\", \"bend\": \"").append(side).append("_forearm\", \"end\": \"").append(side)
                .append("_hand\", \"points\": \"back\", \"tips\": [[").append(x).append("19, 10, -6.5], [").append(x).append("19, 10, -1.5], [").append(x).append("12, 13, -6.5]], \"fold\": ").append(FOLD).append("}");
        }
        return s.append("}}").toString();
    }

    private GeoBone bone(final String parent, final String name, final float x, final float y, final float z) {
        final GeoBone up = parent == null ? null : byName.get(parent);
        final GeoBone b = new GeoBone(up, name, false, 0d, false, false);
        b.updatePivot(x, y, z);
        b.saveInitialSnapshot();
        if (up != null) up.getChildBones().add(b);
        byName.put(name, b);
        return b;
    }

    public GeoBone bone(final String name) {
        return byName.get(name);
    }

    /** Sets every bone as the walk has it at {@code t} seconds; a foot bone stays level until the heel lifts, as a foot does. */
    public void animate(final double t) {
        final double at = ((t % seconds) + seconds) % seconds;
        for (final GeoBone b : byName.values()) {
            b.updateRotation(0, 0, 0);
            b.updatePosition(0, 0, 0);
        }
        for (final Map.Entry<String, JsonElement> e : tracks.entrySet()) {
            final GeoBone b = byName.get(e.getKey());
            if (b == null) continue;
            final double[] turn = sample(e.getValue().getAsJsonObject().getAsJsonArray("turn"), at, eased);
            final double[] shift = sample(e.getValue().getAsJsonObject().getAsJsonArray("shift"), at, eased);
            b.updateRotation((float) Math.toRadians(turn[0]), (float) Math.toRadians(turn[1]), (float) Math.toRadians(turn[2]));
            b.updatePosition((float) shift[0], (float) shift[1], (float) shift[2]);
        }
        if (ankle > 0) for (final String side : new String[] {"left", "right"}) {
            final float lean = byName.get(side + "_leg").getRotX() + byName.get(side + "_shin").getRotX();
            byName.get(side + "_foot").setRotX(-lean + Math.min(0, lean + 0.2f));
        }
    }

    private static double[] sample(final JsonArray keys, final double at, final boolean eases) {
        final double[] out = new double[3];
        if (keys == null) return out;
        JsonArray before = keys.get(0).getAsJsonArray();
        for (final JsonElement k : keys) {
            final JsonArray now = k.getAsJsonArray();
            if (now.get(0).getAsDouble() >= at) {
                final double span = now.get(0).getAsDouble() - before.get(0).getAsDouble();
                final double u = span <= 0 ? 1 : (at - before.get(0).getAsDouble()) / span;
                final double eased = eases ? -(Math.cos(Math.PI * u) - 1) / 2 : u;
                for (int i = 0; i < 3; i++) out[i] = before.get(i + 1).getAsDouble() + (now.get(i + 1).getAsDouble() - before.get(i + 1).getAsDouble()) * eased;
                return out;
            }
            before = now;
        }
        for (int i = 0; i < 3; i++) out[i] = before.get(i + 1).getAsDouble();
        return out;
    }

    private final Map<String, double[]> held = new HashMap<>();

    /** Another clip from its start, blended in from the pose the bones have now, as GeckoLib changes animations. */
    public void change(final String clip) {
        held.clear();
        for (final Map.Entry<String, GeoBone> e : byName.entrySet()) {
            final GeoBone b = e.getValue();
            held.put(e.getKey(), new double[] {b.getRotX(), b.getRotY(), b.getRotZ(), b.getPosX(), b.getPosY(), b.getPosZ()});
        }
        final JsonObject played = data.getAsJsonObject("clips").getAsJsonObject(clip);
        seconds = played.get("seconds").getAsDouble();
        tracks = played.getAsJsonObject("tracks");
    }

    /** The new clip at {@code t}, {@code u} of the way out of the held pose. */
    public void blend(final double t, final double u) {
        animate(t);
        if (u >= 1) return;
        for (final Map.Entry<String, GeoBone> e : byName.entrySet()) {
            final GeoBone b = e.getValue();
            final double[] h = held.get(e.getKey());
            b.updateRotation((float) (h[0] + (b.getRotX() - h[0]) * u), (float) (h[1] + (b.getRotY() - h[1]) * u), (float) (h[2] + (b.getRotZ() - h[2]) * u));
            b.updatePosition((float) (h[3] + (b.getPosX() - h[3]) * u), (float) (h[4] + (b.getPosY() - h[4]) * u), (float) (h[5] + (b.getPosZ() - h[5]) * u));
        }
    }

    /** The drawing position at the top bone, as GeckoLib's creature renderer makes it; {@code before} gets the one before the turn. */
    private PoseStack draw(final double yaw, final Matrix4f view, final Matrix4f before) {
        final PoseStack p = new PoseStack();
        p.mulPose(view);
        p.scale((float) modelSize, (float) modelSize, (float) modelSize);
        before.set(p.last().pose());
        p.scale((float) ownSize, (float) ownSize, (float) ownSize);
        p.mulPose(Axis.YP.rotationDegrees((float) (180 - yaw)));
        p.translate(0, 0.01f, 0);
        RenderUtil.prepMatrixForBone(p, byName.get("leshy"));
        return p;
    }

    public Matrix4d frame(final double yaw, final Matrix4f view) {
        final Matrix4f before = new Matrix4f();
        final PoseStack p = draw(yaw, view, before);
        return Frames.place(before, p.last().pose(), new Matrix4d());
    }

    /** One drawing: the animation's pose is in the bones; fits them as a hook does. */
    public void fit(final double time, final Vector3d position, final double yaw, final boolean active, final boolean grounded, final Ground ground) {
        bones.read(handles, pose);
        answered = time;
        walker.step(pose, new Walker.Moment(time, new Vector3d(position), frame(yaw, new Matrix4f()), active, grounded, false, true), ground);
        if (walker.working()) bones.write(handles, pose);
    }

    /** A drawing as the hook makes it: a moment already answered is not read from the bones again. */
    public void fitAgain(final double time, final Vector3d position, final double yaw, final Ground ground) {
        if (time == answered) bones.write(handles, pose);
        else fit(time, position, yaw, true, true, ground);
    }

    /** Where a point of a bone (pixels, in its rest place) is drawn in the world, through GeckoLib's own transforms. */
    public Vector3d drawn(final String bone, final Vector3d px, final Vector3d position, final double yaw) {
        final List<GeoBone> up = new ArrayList<>();
        for (GeoBone b = byName.get(bone); b != null && b.getParent() != null; b = b.getParent()) up.addFirst(b);
        final PoseStack p = draw(yaw, new Matrix4f(), new Matrix4f());
        for (final GeoBone b : up) RenderUtil.prepMatrixForBone(p, b);
        final org.joml.Vector3f v = p.last().pose().transformPosition(new org.joml.Vector3f((float) px.x / 16, (float) px.y / 16, (float) px.z / 16));
        return new Vector3d(v.x, v.y, v.z).add(position);
    }

    /** The middle of a sole, as drawn. */
    public Vector3d sole(final String side, final Vector3d position, final double yaw) {
        return drawn(side + (ankle > 0 ? "_foot" : "_shin"), new Vector3d(byName.get(side + "_shin").getPivotX(), 0, 0), position, yaw);
    }
}
