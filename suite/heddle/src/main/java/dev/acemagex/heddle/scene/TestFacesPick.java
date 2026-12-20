package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The faces pick's server-side test (0.16.0, B-187), only with the test switch on: a pick handler,
 * {@code heddle:test_faces}, that keeps every sample delivered to it (and the last), and helpers for the test world's H26 (built in
 * Java: KubeJS's Rhino picks wrong overloads for anchors). The server knows no volume's shape (a report names its volume
 * by key), so what it does with a faces pick is what it does with any: the pick service's gate checks the sample's place
 * and reach, then the handler hears it. Server thread only. Internal.
 */
public final class TestFacesPick implements PickHandler {

    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("heddle", "test_faces");
    public static final String KEY = "web";

    private static TestFacesPick instance;
    private final PickService picks;
    private PickSample last;
    private int heard;

    public TestFacesPick(final PickService picks) {
        this.picks = picks;
        instance = this;
    }

    /** The registered handler, or null without the test switch. */
    public static TestFacesPick instance() {
        return instance;
    }

    /** Every sample heard, in order (for the held stroke's row). */
    private final List<PickSample> all = new ArrayList<>();

    @Override
    public void picked(final PickEvent event) {
        final List<PickSample> s = event.report().samples();
        last = s.get(s.size() - 1);
        all.addAll(s);
        heard++;
    }

    /** Every sample heard since {@link #forget}. */
    public List<PickSample> all() {
        return List.copyOf(all);
    }

    /** The last sample heard, or null. */
    public PickSample last() {
        return last;
    }

    /** How many reports the handler heard. */
    public int heard() {
        return heard;
    }

    /** Forgets what was heard. */
    public void forget() {
        last = null;
        heard = 0;
        all.clear();
    }

    /** A web of faces: the top and north faces of a row of {@code n} blocks east of {@code start} (up to the cap). */
    public static List<BlockFace> web(final BlockPos start, final int faces) {
        final List<BlockFace> out = new ArrayList<>();
        for (int i = 0; out.size() < faces; i++) {
            out.add(new BlockFace(start.east(i), Direction.UP));
            if (out.size() < faces) out.add(new BlockFace(start.east(i), Direction.NORTH));
        }
        return out;
    }

    /** A scene at a block holding one hold volume over the faces, anchored on the first face. */
    public static Scene scene(final ServerLevel level, final List<BlockFace> faces) {
        final BlockFace first = faces.get(0);
        final TargetIdentity target = TestScenes.atBlock(level.dimension(), first.pos());
        final PickVolume v = new PickVolume(KEY, new Anchor.Face(first.pos(), first.face(), 0.5F, 0.5F), PropPose.DEFAULT, new PickShape.Faces(faces),
                PickInput.hold(PickButton.ATTACK));
        return new Scene(target, List.of(), List.of(), List.of(v), Optional.empty());
    }

    /** The scene sent and read back as a client would read it: equal, or not. */
    public static boolean sentAndReadBack(final ServerLevel level, final Scene scene) {
        final RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        Scene.STREAM_CODEC.encode(b, scene);
        final Scene back = Scene.STREAM_CODEC.decode(b);
        return back.equals(scene) && b.readableBytes() == 0;
    }

    /**
     * Sends a click on the scene's faces volume from a player, its one sample on face {@code index} at (u, v) of that
     * face exactly, as the picker reports a faces pick, through the pick service (the gate, then the handler).
     */
    public void click(final ServerPlayer player, final Scene scene, final int index, final float u, final float v) {
        final PickShape.Faces shape = (PickShape.Faces) scene.picks().get(0).shape();
        final BlockFace f = shape.faces().get(index);
        final PickSample s = PickSample.hit(new Anchor.Face(f.pos(), f.face(), u, v), f.face(), index, 0);
        // written and read as a client's report reaches the server (heddle:pick's payload), then handed to the service
        send(player, new PickReport(SCENE, scene.target(), KEY, PickButton.ATTACK, PickPhase.CLICK, 1, List.of(s)));
    }

    /**
     * A held stroke on the scene's faces volume, as the picker sends one (a review of 1583f4bb, finding 4): a press with
     * the first sample, one report of samples with the ones between, and a release with the last, each sample an
     * {@code Anchor.Face} of its face at its (u, v), ten milliseconds apart, each report written and read as on the wire.
     */
    public void stroke(final ServerPlayer player, final Scene scene, final String spec) {
        // spec: "index:u:v" for each sample, comma-separated (one string, so KubeJS's Rhino converts nothing)
        final PickShape.Faces shape = (PickShape.Faces) scene.picks().get(0).shape();
        final List<PickSample> samples = new ArrayList<>();
        final String[] parts = spec.split(",");
        for (int i = 0; i < parts.length; i++) {
            final String[] p = parts[i].trim().split(":");
            final int index = Integer.parseInt(p[0]);
            final BlockFace f = shape.faces().get(index);
            samples.add(PickSample.hit(new Anchor.Face(f.pos(), f.face(), Float.parseFloat(p[1]), Float.parseFloat(p[2])), f.face(), index, i * 10));
        }
        final int n = samples.size();
        send(player, new PickReport(SCENE, scene.target(), KEY, PickButton.ATTACK, PickPhase.PRESS, 2, List.of(samples.get(0))));
        if (n > 2) send(player, new PickReport(SCENE, scene.target(), KEY, PickButton.ATTACK, PickPhase.SAMPLES, 2, samples.subList(1, n - 1)));
        send(player, new PickReport(SCENE, scene.target(), KEY, PickButton.ATTACK, PickPhase.RELEASE, 2, List.of(samples.get(n - 1))));
    }

    /** A report written and read as a client's reaches the server (heddle:pick's payload), then handed to the pick service. */
    private void send(final ServerPlayer player, final PickReport r) {
        final io.netty.buffer.ByteBuf b = Unpooled.buffer();
        PickReport.STREAM_CODEC.encode(b, r);
        picks.receive(player, PickReport.STREAM_CODEC.decode(b));
    }
}
