package dev.acemagex.helve.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneLook;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.surface.FanMessages;
import dev.acemagex.helve.surface.FanMessages.Offered;
import dev.acemagex.helve.client.OpenFan.Aim;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The fan this player has open: where it stands, which choice they look at, and what their buttons do to it. */
final class ClientFan {

    private static final int AWAY_TICKS = 10;
    private static final double WALK = 2;         // blocks
    private static final int FLAT = 110;          // GUI pixels to a block of the ring, on the screen

    private OpenFan open;
    private List<Offered> choices = List.of();
    private Aim aim;
    /** Ticks since it opened. */
    private int age;
    private int away;
    /** The last fan that is over here: news of it may still be on its way. */
    private int over;
    private final FanButton button = new FanButton();
    /** The ring as Heddle has it, and what it was made from. */
    private Scene placed;
    private List<Offered> placedOf;
    private int placedLooked;

    boolean isOpen() {
        return open != null;
    }

    boolean pressTaken() {
        return button.used();
    }

    void show(final FanMessages.ShowFan m) {
        if (m.number() <= over) return;
        choices = m.choices();
        if (open != null && open.number() == m.number()) return;
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        away();
        int middle = -1;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).choice().middle()) middle = i;
        open = OpenFan.at(m.number(), m.flat(), new FanRing(choices.size(), middle), m.about(), mc.level.dimension(), p.getEyePosition(), step(p), p.getViewVector(1), p.getYRot(),
                p.position(), button.hand(mc.options.keyUse.isDown()));
        away = 0;
        age = 0;
        aim = Aim.MIDDLE;
    }

    void gone(final FanMessages.GoneFan m) {
        if (open != null && open.number() <= m.number()) away();   // a later one took its place, and is gone before it was shown
        over = Math.max(over, m.number());
    }

    /** Puts it away here. The server is told by whoever calls this, or knows. */
    private void away() {
        if (open == null) return;
        over = Math.max(over, open.number());
        button.over(Minecraft.getInstance().options.keyUse.isDown());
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
        if (placed != null) HeddleClientApi.scenes().removeAll(Helve.FAN);   // another server behind the same connection may have a level of that name
        open = null;
        aim = null;
        placed = null;
        button.clear();
        over = 0;   // another server counts anew
    }

    private void look(final LocalPlayer p) {
        aim = open.aimed(age, p.getEyePosition(), step(p), p.getViewVector(1));
    }

    /** How far they have come in the last tick. */
    private static Vec3 step(final LocalPlayer p) {
        return p.getEyePosition().subtract(p.getEyePosition(0));
    }

    /** Which choice is under the crosshair, or -1. */
    private int which(final Aim a) {
        final int i = open == null || a == null ? -1 : open.ring().at(a.right(), a.up());
        return i < choices.size() ? i : -1;
    }

    /** The choice under the crosshair, or null. */
    private Offered looked() {
        final int i = which(aim);
        return i < 0 ? null : choices.get(i);
    }

    private FanHand.Under under() {
        final Offered c = looked();
        return c == null ? null : new FanHand.Under(c.choice().key(), c.revision(), c.choice().grey(), c.choice().hold());
    }

    private void act(final FanHand.Act a, final LocalPlayer p) {
        if (a == FanHand.Act.NONE) return;
        button.use();
        final Offered at = looked();
        if (a == FanHand.Act.CLOSE) {
            close();
        } else if (a == FanHand.Act.PICK && at != null) {
            p.swing(InteractionHand.MAIN_HAND);
            PacketDistributor.sendToServer(new FanMessages.PickFan(open.number(), at.choice().key(), at.revision()));
            away();
        }
    }

    /** The left button went down, whatever it then does: a mod may make a blow of its own of it, and a button held on a block is no new press. */
    void attack(final int action) {
        if (action == InputConstants.PRESS && open != null && Minecraft.getInstance().screen == null) close();   // and the blow lands where it was aimed
    }

    /** The right button went down, maybe before a tick has seen it up. */
    void pressed(final int action) {
        if (action != InputConstants.PRESS) return;
        button.pressed();
        if (open != null) open.hand().again();
    }

    /** Before anything else hears of a click. */
    void clicked(final InputEvent.InteractionKeyMappingTriggered e) {
        final LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !e.isUseItem()) return;
        button.clicked();
        if (open == null && !button.taken()) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (open == null) return;
        look(p);
        act(open.hand().press(under(), OpenFan.early(age)), p);
    }

    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        final boolean down = mc.options.keyUse.isDown();
        button.tick(down);
        if (open == null) return;
        age++;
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

    /** In front of the world and in full light: grass, walls and the night hide nothing of it. */
    private void place() {
        final int looked = which(aim);
        if (placed != null && placedOf == choices && placedLooked == looked && HeddleClientApi.scenes().get(Helve.FAN, open.target()).isPresent()) return;
        final List<FanScene.Thing> things = choices.stream().map(c -> new FanScene.Thing(c.choice().icon(), c.choice().tag(), c.choice().grey())).toList();
        final Scene scene = FanScene.of(open.target(), new Anchor.Point(Minecraft.getInstance().level.dimension(), open.middle()), new FanScene.Facing(open.ahead(), open.right(), open.up()),
                open.ring(), things, looked);
        HeddleClientApi.scenes().put(Helve.FAN, scene, SceneLook.FRONT);
        placed = scene;
        placedOf = choices;
        placedLooked = looked;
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
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);   // over the item
            if (c.choice().grey()) {
                g.fill(cx - half, cy - half, cx + half, cy + half, 0x90303030);
                g.drawCenteredString(Minecraft.getInstance().font, "✖", cx, cy - 4, 0xFFFF7070);
            }
            g.drawCenteredString(Minecraft.getInstance().font, c.choice().tag(), cx, cy + half - 2, 0xFFFFFFFF);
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
