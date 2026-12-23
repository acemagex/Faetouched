package dev.acemagex.helve.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.surface.FanMessages;
import dev.acemagex.helve.surface.FanMessages.Offered;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/** The fan this player has open: where it stands, which choice they look at, and what their buttons do to it. */
final class ClientFan {

    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, "fan");
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);
    private static final int AWAY_TICKS = 10;
    private static final double WALK = 2;         // blocks
    private static final double NEAREST = 0.2;    // blocks from the eye, however much stands in the way
    private static final double BESIDE = 0.94;    // the cosine of about 20 degrees: looking so near to what the fan is about, it opens around the crosshair
    private static final double OUT = 0.83;       // of about 34 degrees: looking so far from it, too, or the ring would open unseen
    private static final double[] PARTS = {0.7, 1, 1.3};   // of the way out to a choice: where a block in the way is looked for
    private static final double SIZE = 0.22;      // blocks, at the ring's full distance
    private static final float LOOKED = 1.3F;
    private static final int FLAT = 110;          // GUI pixels to a block of the ring, on the screen

    /** One fan. {@code eye}, {@code ahead}, {@code right} and {@code up} are as they were when it opened. */
    private record Open(int number, boolean flat, FanRing ring, Vec3 eye, Vec3 ahead, Vec3 right, Vec3 up, double far, Vec3 feet, TargetIdentity target, FanHand hand) {

        Vec3 middle() {
            return eye.add(ahead.scale(far));
        }

        double scale() {
            return far / FanRing.REACH;
        }
    }

    /** Where the crosshair meets the ring's plane. */
    private record Aim(double right, double up) {
    }

    private Open open;
    private List<Offered> choices = List.of();
    private Aim aim;
    private int away;
    /** The last fan that is over here: news of it may still be on its way. */
    private int over;
    /** The button is down since a fan took it: until it comes up, it must not work what is behind. */
    private boolean taken;
    /** The ring as Heddle has it. */
    private Scene placed;

    boolean isOpen() {
        return open != null;
    }

    void show(final FanMessages.ShowFan m) {
        if (m.number() <= over) return;
        choices = m.choices();
        if (open != null && open.number() == m.number()) return;
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        away();
        final Vec3 eye = p.getEyePosition();
        final Vec3 view = p.getViewVector(1);
        final Vec3 to = m.about().subtract(eye);
        final double off = to.normalize().dot(view);
        final Vec3 ahead = m.flat() || to.length() < 0.01 || off > BESIDE || off < OUT ? view : to.normalize();
        final double yaw = Math.toRadians(p.getYRot());
        final boolean steep = ahead.horizontalDistance() < 0.1;
        final Vec3 right = steep ? new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)) : new Vec3(-ahead.z, 0, ahead.x).normalize();
        final Vec3 up = right.cross(ahead);
        int middle = -1;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).choice().middle()) middle = i;
        final FanRing ring = new FanRing(choices.size(), middle);
        double far = FanRing.REACH;
        // Nothing may hide it: with a plant or a wall in the way, the whole ring comes nearer and is made as much smaller.
        if (!m.flat()) for (final FanRing.Spot s : ring.spots()) for (final double part : PARTS) {
            final Vec3 end = eye.add(ahead.scale(FanRing.REACH)).add(right.scale(s.right() * part)).add(up.scale(s.up() * part));
            final HitResult hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS) far = Math.min(far, FanRing.REACH * 0.9 * hit.getLocation().distanceTo(eye) / end.distanceTo(eye));
        }
        far = Math.max(far, NEAREST);
        final TargetIdentity target = TargetIdentity.of(KIND, mc.level.dimension(), new TargetId.AtBlock(BlockPos.containing(eye.add(ahead.scale(far)))));
        open = new Open(m.number(), m.flat(), ring, eye, ahead, right, up, far, p.position(), target, new FanHand(mc.options.keyUse.isDown(), taken));
        away = 0;
        look(p);
    }

    void gone(final FanMessages.GoneFan m) {
        if (open != null && open.number() <= m.number()) away();   // a later one took its place, and is gone before it was shown
        over = Math.max(over, m.number());
    }

    /** Puts it away here. The server is told by whoever calls this, or knows. */
    private void away() {
        if (open == null) return;
        over = Math.max(over, open.number());
        taken = Minecraft.getInstance().options.keyUse.isDown();
        if (placed != null) HeddleClientApi.scenes().remove(Helve.FAN, open.target());
        placed = null;
        open = null;
        aim = null;
    }

    private void close() {
        PacketDistributor.sendToServer(new FanMessages.CloseFan(open.number()));
        away();
    }

    void clear() {
        open = null;
        aim = null;
        placed = null;
        taken = false;
        over = 0;   // another server counts anew
    }

    /** A flat ring turns with the eye and stays put as the player walks; one in the world stands where it is. */
    private void look(final LocalPlayer p) {
        final Vec3 view = p.getViewVector(1);
        final Vec3 to = open.flat() ? open.ahead().scale(FanRing.REACH) : open.middle().subtract(p.getEyePosition());
        final double facing = view.dot(open.ahead());
        final double along = to.dot(open.ahead());
        if (facing < 0.1 || along <= 0.05) {
            aim = null;
            return;
        }
        final Vec3 at = view.scale(along / facing).subtract(to).scale(open.flat() ? 1 : 1 / open.scale());
        aim = new Aim(at.dot(open.right()), at.dot(open.up()));
    }

    /** The choice under the crosshair, or null. */
    private Offered looked() {
        final int i = open == null || aim == null ? -1 : open.ring().at(aim.right(), aim.up());
        return i < 0 || i >= choices.size() ? null : choices.get(i);
    }

    private FanHand.Under under() {
        final Offered c = looked();
        return c == null ? null : new FanHand.Under(c.choice().key(), c.revision(), c.choice().grey(), c.choice().hold());
    }

    private void act(final FanHand.Act a, final LocalPlayer p) {
        final Offered at = looked();
        if (a == FanHand.Act.CLOSE) close();
        else if (a == FanHand.Act.PICK && at != null) {
            p.swing(InteractionHand.MAIN_HAND);
            PacketDistributor.sendToServer(new FanMessages.PickFan(open.number(), at.choice().key(), at.revision()));
            away();
        }
    }

    /** The left button went down, whatever it then does: a mod may make a blow of its own of it, and a button held on a block is no new press. */
    void attack(final int action) {
        if (action == InputConstants.PRESS && open != null && Minecraft.getInstance().screen == null) close();   // and the blow lands where it was aimed
    }

    /** Before anything else hears of a click. */
    void clicked(final InputEvent.InteractionKeyMappingTriggered e) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        if (!e.isUseItem() || open == null && !taken) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (open == null) return;
        look(p);
        act(open.hand().press(under()), p);
    }

    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        final boolean down = mc.options.keyUse.isDown();
        if (!down) taken = false;
        if (open == null) return;
        if (p == null || mc.level == null) {
            clear();
            return;
        }
        look(p);
        final boolean off = aim == null || Math.hypot(aim.right(), aim.up()) > FanRing.AWAY;
        away = off ? away + 1 : 0;
        if (mc.screen != null || away >= AWAY_TICKS || p.position().distanceTo(open.feet()) > WALK) {
            close();
            return;
        }
        act(open.hand().tick(down, under()), p);
        if (open != null && !open.flat()) place();
    }

    private void place() {
        final Offered at = looked();
        final Vec3 back = open.ahead().reverse();
        final Vector3f turn = new Vector3f((float) -Math.toDegrees(Math.asin(Mth.clamp(back.y, -1, 1))), (float) Math.toDegrees(Math.atan2(back.x, back.z)), 0);
        if (back.horizontalDistance() < 0.1) turn.y = (float) Math.toDegrees(Math.atan2(open.up().x, open.up().z)) + (back.y > 0 ? 180 : 0);
        final Anchor on = new Anchor.Point(Minecraft.getInstance().level.dimension(), open.middle());
        final List<PropLine> props = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++) {
            final Offered c = choices.get(i);
            final FanRing.Spot s = open.ring().spots().get(i);
            final Vec3 offset = open.right().scale(s.right() * open.scale()).add(open.up().scale(s.up() * open.scale()));
            final float size = (float) (SIZE * open.scale()) * (c == at ? LOOKED : 1);
            props.add(PropLine.of(c.choice().key(), c.choice().icon(), on, new PropPose(offset, turn, size, MIDDLE), "").withAlpha(c.choice().grey() ? 0.35F : 1));
        }
        final Scene scene = Scene.of(open.target()).withProps(props);
        if (!scene.equals(placed) || HeddleClientApi.scenes().get(Helve.FAN, open.target()).isEmpty()) HeddleClientApi.scenes().put(Helve.FAN, scene);
        placed = scene;
    }

    // ---- what is read ----------------------------------------------------------------------------------------------------------

    /** The words of the choice looked at. What can't be had carries a mark, not only a colour. */
    List<Component> words() {
        final Offered at = looked();
        if (at == null) return List.of();
        final List<Component> out = new ArrayList<>(at.choice().words());
        if (at.choice().grey()) out.set(0, Component.translatable("helve.fan.grey", out.get(0)).withStyle(ChatFormatting.GRAY));
        else if (at.choice().hold() > 0) out.add(Component.translatable(open.hand().ready() ? "helve.fan.let_go" : "helve.fan.hold").withStyle(ChatFormatting.GRAY));
        return out;
    }

    float bar(final float partial) {
        return open == null ? -1 : open.hand().bar(partial);
    }

    /** Whether the words stand to the left: on the outer side of the choice, where no other choice is. */
    boolean left() {
        return aim != null && aim.right() < -0.05;
    }

    /** GUI pixels from the crosshair to the ring's outer edge on the side the words stand. */
    int beside(final int screenHigh) {
        final double pixels = pixels(screenHigh);
        final double from = open.flat() || aim == null ? 0 : Math.abs(aim.right());
        return (int) Math.ceil(Math.max(0.2, FanRing.RADIUS + 0.2 - from) * pixels);
    }

    private double pixels(final int screenHigh) {
        return open.flat() ? FLAT : screenHigh / 2.0 / (FanRing.REACH * Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get()) / 2));
    }

    /** The flat ring, with a dot for where the player points. The look is a placeholder. */
    void screen(final GuiGraphics g) {
        if (open == null || !open.flat()) return;
        final int x = g.guiWidth() / 2;
        final int y = g.guiHeight() / 2;
        final Offered at = looked();
        for (int i = 0; i < choices.size(); i++) {
            final Offered c = choices.get(i);
            final FanRing.Spot s = open.ring().spots().get(i);
            final int cx = x + (int) Math.round(s.right() * FLAT);
            final int cy = y - (int) Math.round(s.up() * FLAT);
            final int half = c == at ? 12 : 10;
            g.fill(cx - half, cy - half, cx + half, cy + half, c == at ? 0xD0505050 : 0x90000000);
            g.renderItem(c.choice().icon().stack(), cx - 8, cy - 8);
            if (!c.choice().grey()) continue;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);   // over the item
            g.fill(cx - half, cy - half, cx + half, cy + half, 0x90303030);
            g.drawCenteredString(Minecraft.getInstance().font, "✖", cx, cy - 4, 0xFFFF7070);
            g.pose().popPose();
        }
        if (aim == null) return;
        final double far = Math.max(1, Math.hypot(aim.right(), aim.up()) / (FanRing.RADIUS + 0.2));
        final int dx = x + (int) Math.round(aim.right() / far * FLAT);
        final int dy = y - (int) Math.round(aim.up() / far * FLAT);
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        g.fill(dx - 2, dy - 2, dx + 2, dy + 2, 0xFF000000);
        g.fill(dx - 1, dy - 1, dx + 1, dy + 1, 0xFFFFFFFF);
        g.pose().popPose();
    }
}
