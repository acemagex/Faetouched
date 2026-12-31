package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.anneal.data.Plate;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.TurnPlate;
import dev.acemagex.anneal.strike.PlatePicks;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.Sheet;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.SheetMesh;
import dev.acemagex.stint.api.client.MarkRings;
import dev.acemagex.stint.api.marks.MarkState;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Plates as the client has them (docs/plates.md): bent sheets ready to draw, and for each plate on an anvil near the player what
 * the crosshair meets, how far it is turned, and the turning itself. While the use key is held on a plate the view stands
 * still and the look turns the plate. Client thread only.
 */
final class Plates implements SceneListener {

    static final Plates INSTANCE = new Plates();

    /** How far from the player a plate can be met, in blocks: past anyone's reach. */
    private static final double NEAR = 12;
    /** Degrees the plate turns for one of the look's. */
    private static final float GAIN = 2.5f;
    /** A press that turned the look by less than this meant to lift the plate, in degrees. */
    private static final float STILL = 1.5f;
    /** And one held for longer than this didn't. */
    private static final long SHORT_NANOS = 500_000_000L;
    private static final long SEND_NANOS = 100_000_000L;
    /** How long a blow's bend is seen to happen. */
    private static final long BEND_NANOS = 120_000_000L;
    /** The server has this long to take over the turn the player gave it. */
    private static final long MINE_NANOS = 1_000_000_000L;
    private static final int KEPT = 64;

    private record Key(Plate plate, MarkState marks) { }

    /** A sheet ready to draw, the marks on it, and how far its stake goes down for it. */
    record Made(SheetMesh mesh, MarkRings rings, double sink) {
        static Made of(final Plate plate, final MarkState marks, final Sheet sheet) {
            final SheetMesh mesh = SheetMesh.of(sheet);
            return new Made(mesh, MarkRings.of(plate.plan(), marks, mesh), plate.stake().sink(sheet));
        }
    }

    private final Map<Key, Made> made = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<Key, Made> eldest) {
            return size() > KEPT;
        }
    };

    /** A plate on an anvil near the player. */
    private static final class Live {
        final AnvilEntity anvil;
        final Plate plate;
        MarkState marks;
        Sheet from;
        long struck;
        /** As it is drawn and met. */
        float turn;
        /** The turn the player gave it, until the server has it. */
        Float mine;
        long given;
        int seen;
        Sheet met;
        float metAt;
        boolean strikes;

        Live(final AnvilEntity anvil, final Plate plate, final MarkState marks) {
            this.anvil = anvil;
            this.plate = plate;
            this.marks = marks;
            this.turn = anvil.turn();
        }
    }

    private final Map<BlockPos, Live> live = new HashMap<>();
    private int tick;
    private long lastFrame;

    private Live turning;
    private LocalPlayer hand;
    private long pressed;
    private float yaw;
    private float pitch;
    private float turned;
    private long sent;

    private Plates() {
    }

    Made made(final Plate plate, final MarkState marks) {
        return made.computeIfAbsent(new Key(plate, marks), k -> Made.of(plate, marks, plate.plan().sheet(marks)));
    }

    static MarkRings.Look look(final Plate plate) {
        return new MarkRings.Look(plate.textures().ring(), plate.textures().dent(), plate.textures().arrow());
    }

    // ---------------------------------------------------------------- what lies where

    /** Each tick of an anvil with a plate on it. */
    void ticked(final AnvilEntity anvil) {
        final LocalPlayer player = Minecraft.getInstance().player;
        final Optional<Plate> plate = anvil.plate();
        if (player == null || plate.isEmpty() || anvil.getBlockPos().distToCenterSqr(player.position()) > NEAR * NEAR) return;
        final MarkState marks = anvil.held().get(AnnealItems.PIECE_STATE.get()).marks();
        final Live was = live.get(anvil.getBlockPos());
        final Live is = was != null && was.anvil == anvil && was.plate == plate.get() ? was : new Live(anvil, plate.get(), marks);
        if (is != was) live.put(anvil.getBlockPos(), is);
        is.seen = tick;
        took(is, marks);
        is.strikes = player.getMainHandItem().is(AnnealItems.HAMMERS);
        meet(is, true);
    }

    /** The marks as they are now. If a blow changed them the bend begins, whether a tick or a frame is the first to see it. */
    private void took(final Live l, final MarkState marks) {
        if (l.marks.equals(marks)) return;
        l.from = made(l.plate, l.marks).mesh().sheet();
        l.struck = System.nanoTime();
        l.marks = marks;
    }

    /** After every tick: what was not there in it is gone. */
    void afterTick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        live.entrySet().removeIf(e -> {
            if (e.getValue().seen == tick) return false;
            if (e.getValue() == turning) turning = null;
            if (e.getValue().anvil.getLevel() != null) HeddleClientApi.scenes().remove(PlatePicks.ID, PlatePicks.target(e.getValue().anvil.getLevel().dimension(), e.getKey()));
            return true;
        });
        tick++;
    }

    /** What the crosshair meets: the sheet as it is bent and turned. A plate being turned takes no blow, so the server always knows the turn a blow fell at. */
    private void meet(final Live l, final boolean anew) {
        final Sheet sheet = made(l.plate, l.marks).mesh().sheet();
        if (!anew && sheet == l.met && l.turn == l.metAt) return;
        l.met = sheet;
        l.metAt = l.turn;
        final BlockPos pos = l.anvil.getBlockPos();
        final PickInput input = l.strikes && l != turning ? PickInput.click(PickButton.ATTACK, PickButton.USE) : PickInput.click(PickButton.USE);
        final PropPose pose = new PropPose(Vec3.ZERO, new Vector3f(0, l.anvil.heading(l.turn), 0), 1, Vec3.ZERO);
        HeddleClientApi.scenes().put(PlatePicks.ID, Scene.of(PlatePicks.target(l.anvil.getLevel().dimension(), pos)).withPicks(List.of(new PickVolume(PlatePicks.VOLUME,
                new Anchor.ZonePoint(PlatePicks.inScene(pos, l.anvil.rest(l.plate)), Direction.UP), pose, new PickShape.Surface(sheet), input))));
    }

    // ---------------------------------------------------------------- turning it

    @Override
    public void picked(final ClientPick pick) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (pick.button() != PickButton.USE || pick.phase() != PickPhase.CLICK || player == null) return;
        turning = PlatePicks.anvil(pick.target()).map(live::get).orElse(null);
        hand = player;
        pressed = System.nanoTime();
        yaw = player.getYRot();
        pitch = player.getXRot();
        turned = 0;
        sent = System.nanoTime();
    }

    /** Before each frame is drawn, after the mouse has moved the look. */
    void frame() {
        final long now = System.nanoTime();
        final double seconds = Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (turning != null) turn(now);
        for (final Live l : live.values()) {
            if (l == turning) continue;
            if (l.mine != null && (Math.abs(Mth.wrapDegrees(l.mine - l.anvil.turn())) < 0.01 || now - l.given > MINE_NANOS)) l.mine = null;
            if (l.mine == null && l.turn != l.anvil.turn()) {
                final float off = Mth.wrapDegrees(l.anvil.turn() - l.turn);
                l.turn = Math.abs(off) < 0.1 ? l.anvil.turn() : l.turn + (float) (off * (1 - Math.exp(-18 * seconds)));
            }
            meet(l, false);
        }
    }

    private void turn(final long now) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        final Live l = turning;
        final BlockPos pos = l.anvil.getBlockPos();
        if (player == null || player != hand || live.get(pos) != l) {
            turning = null;   // another body, or another plate: the look is theirs again
            return;
        }
        if (mc.screen != null || !mc.options.keyUse.isDown()) {
            turning = null;
            // a screen that opened is no short press
            if (turned >= STILL || mc.screen != null) give(l, now);
            else if (now - pressed < SHORT_NANOS) PacketDistributor.sendToServer(new TurnPlate(pos, 0, true));
            meet(l, true);
            return;
        }
        final float across = player.getYRot() - yaw;
        final float down = player.getXRot() - pitch;
        if (across == 0 && down == 0) return;
        player.setYRot(yaw);
        player.yRotO -= across;
        player.setXRot(pitch);
        player.xRotO -= down;
        turned += Math.abs(across);
        // the near edge goes with the hand
        l.turn = Mth.wrapDegrees(l.turn + across * GAIN);
        if (now - sent >= SEND_NANOS && turned >= STILL) give(l, now);
        meet(l, false);
    }

    private void give(final Live l, final long now) {
        sent = now;
        l.mine = l.turn;
        l.given = now;
        PacketDistributor.sendToServer(new TurnPlate(l.anvil.getBlockPos(), l.turn, false));
    }

    // ---------------------------------------------------------------- drawing it

    /** The plate on its stake; the pose is the anvil's corner. */
    void draw(final AnvilEntity anvil, final Plate plate, final Reading r, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Minecraft mc = Minecraft.getInstance();
        final Live near = live.get(anvil.getBlockPos());
        final Live l = near != null && near.anvil == anvil && near.plate == plate ? near : null;
        final MarkState marks = r.state().marks();
        Made is = made(plate, marks);
        if (l != null) took(l, marks);
        final float turn = l == null ? anvil.turn() : l.turn;
        final Vec3 rest = anvil.rest(plate).subtract(Vec3.atLowerCornerOf(anvil.getBlockPos()));
        pose.pushPose();
        pose.translate(rest.x, rest.y, rest.z);
        pose.mulPose(Axis.YP.rotationDegrees(anvil.heading(turn)));
        final double bent = l == null || l.from == null ? 1 : (double) (System.nanoTime() - l.struck) / BEND_NANOS;
        if (bent < 1) {
            // what lies on the sheet goes down with it
            is = Made.of(plate, marks, l.from.toward(is.mesh().sheet(), 1 - (1 - bent) * (1 - bent)));
        }
        metal(is.mesh(), plate, r, pose, buffers, light);
        is.rings().drawDents(pose.last(), buffers, look(plate), light);
        // rings say "strike here": only to one with a hammer, and never over metal that would crack
        if (l != null && l.strikes && r.band().works() && mc.player != null) {
            is.rings().draw(pose.last(), buffers, look(plate), anvil.onPlate(plate, mc.player.getEyePosition(partial), turn), (double) anvil.getLevel().getGameTime() % 24000 + partial);
        }
        pose.popPose();
        if (plate.stake().model().isEmpty()) return;
        pose.pushPose();
        pose.translate(0, 1 - is.sink(), 0);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)), null,
                mc.getModelManager().getModel(ModelResourceLocation.standalone(plate.stake().model().get())), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** The sheet itself in the colour of its heat. */
    static void metal(final SheetMesh mesh, final Plate plate, final Reading r, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final double degrees = r.now().degrees();
        mesh.draw(pose.last(), buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS)),
                Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(plate.textures().metal()),
                0xFF000000 | r.metal().colour(degrees), PieceDrawer.lit(light, r.metal().glow(degrees)));
    }

    /** A plate anywhere else, in its own size: its edges at the pose's height. */
    void lying(final Plate plate, final Reading r, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        final Made is = made(plate, r.state().marks());
        pose.pushPose();
        pose.translate(0, plate.plan().form().thick() - is.mesh().sheet().bounds().minY, 0);
        metal(is.mesh(), plate, r, pose, buffers, light);
        is.rings().drawDents(pose.last(), buffers, look(plate), light);
        pose.popPose();
    }
}
