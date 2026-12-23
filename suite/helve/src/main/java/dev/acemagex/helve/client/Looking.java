package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.surface.SurfaceMessages;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the player looks at, what they were told of it, and the press they hold. */
final class Looking {

    private static final int PAUSE = 3;       // ticks of looking before words are asked for
    private static final int ASK_EVERY = 5;   // ticks between questions while the player goes on looking

    private final ClientSurfaces surfaces;
    private SurfaceId surface;
    private String part = "";
    private int ticks;
    private Look look = Look.NOTHING;
    private ItemStack main = ItemStack.EMPTY;
    private ItemStack off = ItemStack.EMPTY;
    private boolean pressing;
    private int holdTicks;
    private int held;

    Looking(final ClientSurfaces surfaces) {
        this.surfaces = surfaces;
    }

    boolean at(final SurfaceId id, final String key) {
        return id.equals(surface) && key.equals(part);
    }

    SurfaceId surface() {
        return surface;
    }

    String part() {
        return part;
    }

    List<Component> words() {
        return look.words();
    }

    ItemStack ghost() {
        return look.ghost();
    }

    /** How full the bar of a running hold is, 0 to 1; below 0 with none. */
    float bar(final float partial) {
        return holdTicks <= 0 ? -1 : Math.min(1, (held + partial) / holdTicks);
    }

    void tick() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        if (mc.level == null || p == null) {
            surface = null;
            part = "";
            look = Look.NOTHING;
            pressing = false;
            holdTicks = 0;
            return;
        }
        final var hover = HeddleClientApi.picks().hovered().filter(h -> h.scene().equals(Helve.SCENE));
        if (hover.isPresent()) turnTo(id(hover.get().target()), hover.get().volume());
        else turnTo(null, "");
        if (pressing && (!mc.options.keyUse.isDown() || mc.screen != null)) letGo();
        if (holdTicks > 0 && held < holdTicks) held++;
        if (surface == null) return;
        ticks++;
        final boolean hands = !ItemStack.matches(main, p.getMainHandItem()) || !ItemStack.matches(off, p.getOffhandItem());
        if (hands) {
            main = p.getMainHandItem().copy();
            off = p.getOffhandItem().copy();
        }
        if (ticks >= PAUSE && (hands || (ticks - PAUSE) % ASK_EVERY == 0)) PacketDistributor.sendToServer(new SurfaceMessages.AskLook(surface, part));
    }

    private static SurfaceId id(final TargetIdentity t) {
        return t.id() instanceof TargetId.AtBlock b ? new SurfaceId(t.kind(), b.pos()) : null;
    }

    /** Looking at another part, or at none, ends a press. */
    private void turnTo(final SurfaceId id, final String key) {
        if (id == null ? surface == null : at(id, key)) return;
        if (pressing) letGo();
        surface = id;
        part = id == null ? "" : key;
        ticks = 0;
        look = Look.NOTHING;
    }

    private void letGo() {
        pressing = false;
        holdTicks = 0;
        PacketDistributor.sendToServer(new SurfaceMessages.EndPress());
    }

    void told(final SurfaceMessages.Looks m) {
        if (at(m.id(), m.part())) look = m.look();
    }

    void holding(final SurfaceMessages.Holding m) {
        holdTicks = pressing ? m.ticks() : 0;
        held = 0;
    }

    void clicked(final ClientPick pick) {
        final SurfaceId id = id(pick.target());
        if (pick.phase() != PickPhase.CLICK || id == null) return;
        turnTo(id, pick.volume());
        final LocalPlayer p = Minecraft.getInstance().player;
        final var seen = surfaces.revision(id, pick.volume());
        if (p == null || seen.isEmpty()) return;
        if (pressing) letGo();
        pressing = true;
        p.swing(InteractionHand.MAIN_HAND);
        PacketDistributor.sendToServer(new SurfaceMessages.PressPart(id, pick.volume(), seen.getAsInt()));
    }
}
