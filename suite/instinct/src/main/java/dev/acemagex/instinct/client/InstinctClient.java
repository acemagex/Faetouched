package dev.acemagex.instinct.client;

import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.way.View;
import dev.acemagex.instinct.world.GuardNet;
import dev.acemagex.instinct.world.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/** What a player's own game does while a creature holds them in its hand: it turns their look to it, and lets them strike it. It shows the {@link Edge} of guarded land too. */
@Mod(value = Instinct.MOD_ID, dist = Dist.CLIENT)
public final class InstinctClient {
    /** The share of a full swing below which a blow waits. */
    private static final float READY = 0.9f;
    /** Blocks from its hand beyond which they were not let go or thrown, but taken elsewhere. */
    private static final double ELSEWHERE = 16;

    private final View view = new View();
    /** Whose look it is: another world gives them another body, and so does a death. */
    @Nullable private LocalPlayer seer;
    /** Where they were when it last held them. */
    private Vec3 hand = Vec3.ZERO;
    /** Whether it held them in the last frame. */
    private boolean held;
    /** Whether the button that struck the holder is still down. */
    private boolean strikes;
    private final Edge edge = new Edge();

    public InstinctClient() {
        GuardNet.client = edge;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> edge.tick());
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(edge.command()));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, this::onKey);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> strikeOn());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, this::onFrame);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            view.forget();
            seer = null;
            held = false;
        });
    }

    /** Who has them in its hand, or null. */
    @Nullable
    private static Entity holder(final LocalPlayer me) {
        final Entity e = me.getRootVehicle();
        return e == me || me.isDeadOrDying() || !Look.grips(e) ? null : e;
    }

    // ---- the look ----

    /**
     * Before each frame. It is their look itself that turns, not the picture alone, as if their own hand had moved the mouse: so what
     * they shoot, cast and use goes where they see it go, and everyone sees them face it. Their mouse has been read by now. A new
     * body, and one who was taken elsewhere, keep the look they arrive with: a teleport may have turned them as it wants.
     */
    private void onFrame(final RenderFrameEvent.Pre e) {
        final Minecraft game = Minecraft.getInstance();
        final LocalPlayer me = game.player;
        if (me == null || game.isPaused() || game.screen instanceof ReceivingLevelScreen) return; // there their look is not told yet
        if (me != seer) {
            view.forget();
            seer = me;
        }
        final Entity holder = holder(me);
        if (holder != null && !held) hush(game);
        held = holder != null;
        if (holder != null) hand = me.position();
        else if (view.busy() && !me.position().closerThan(hand, ELSEWHERE)) view.forget();
        if (holder == null && !view.busy()) return;
        final double ticks = e.getPartialTick().getRealtimeDeltaTicks();
        if (holder == null) {
            view.giveBack(ticks, me.getYRot(), me.getXRot());
        } else {
            final float part = e.getPartialTick().getGameTimeDeltaPartialTick(true);
            final Vec3 to = holder.getEyePosition(part).subtract(me.getEyePosition(part));
            view.hold(ticks, me.getYRot(), me.getXRot(), to.x, to.y, to.z);
        }
        final float turn = view.yaw() - me.getYRot();
        final float tilt = view.pitch() - me.getXRot();
        me.setYRot(view.yaw());
        me.setXRot(view.pitch());
        me.yRotO += turn; // as the mouse does it: the game draws between the two
        me.xRotO += tilt;
    }

    /**
     * The game tells whoever begins to ride which key gets them off, on the screen and to the narrator. In a hand that key does
     * nothing. It has only just been told, and this frame is the first that would show it.
     */
    private static void hush(final Minecraft game) {
        game.gui.setOverlayMessage(Component.empty(), false);
        game.getNarrator().clear();
    }

    // ---- the blow ----

    /** The game lets no rider hit what they ride: it never finds it under the crosshair. */
    private void onKey(final InputEvent.InteractionKeyMappingTriggered e) {
        final Minecraft game = Minecraft.getInstance();
        final LocalPlayer me = game.player;
        if (!e.isAttack() || me == null || game.gameMode == null) return;
        final Entity holder = holder(me);
        if (holder == null) return;
        e.setCanceled(true);
        strikes = true;
        final boolean ready = me.getAttackStrengthScale(0.5f) >= READY;
        e.setSwingHand(ready);
        if (ready) game.gameMode.attack(me, holder);
    }

    /** The game asks again for a button held down only while there is a block under the crosshair. */
    private void strikeOn() {
        if (!strikes) return;
        final Minecraft game = Minecraft.getInstance();
        final LocalPlayer me = game.player;
        final Entity holder = me == null ? null : holder(me);
        strikes = holder != null && game.gameMode != null && game.screen == null && game.options.keyAttack.isDown();
        if (!strikes || me.isUsingItem() || me.getAttackStrengthScale(0.5f) < READY) return;
        game.gameMode.attack(me, holder);
        me.swing(InteractionHand.MAIN_HAND);
    }
}
