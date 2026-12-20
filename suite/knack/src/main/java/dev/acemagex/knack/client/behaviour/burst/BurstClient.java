package dev.acemagex.knack.client.behaviour.burst;

import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.knack.api.KnackApi;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.client.KnackClientBehaviour;
import dev.acemagex.knack.api.client.KnackHudFrame;
import dev.acemagex.knack.api.client.KnackHudQuery;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import dev.acemagex.knack.behaviour.burst.Burst;
import dev.acemagex.knack.behaviour.burst.BurstWatch;
import dev.acemagex.knack.client.behaviour.shared.HudBar;
import dev.acemagex.knack.client.behaviour.speed.SpeedGuardClient;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The burst's client half: its element in Knack's HUD piece (the run's time left as an emptying bar in the cue
 * {@code timer}, then the cooldown as a filling bar in {@code cooldown}, each with the seconds left), the guard on the
 * fall (shared with the ramp), and its own client tick that plays {@code end} at the stated end and {@code ready} when the
 * cooldown runs out, whatever is held (the HUD is asked only while the held stack carries the knack).
 */
public final class BurstClient implements KnackClientBehaviour<Burst.Settings> {

    public static final int TIMER = 0xFFFF8040;
    public static final int COOLDOWN = 0x80FFFFFF;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int GAP = 3;
    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final Map<ResourceLocation, BurstWatch> WATCHES = new HashMap<>();
    private static LocalPlayer watched;

    private BurstClient() {
    }

    public static void register(final RegisterKnackClientEvent e) {
        e.behaviour(Burst.ID, new BurstClient());
        SpeedGuardClient.register();
        if (REGISTERED.compareAndSet(false, true)) NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e2 -> tick());
    }

    public static void registerHeddle(final RegisterHeddleClientEvent e) {
    }

    /** Each client tick: the burst knacks of the client's set, watched for their end and their cooldown's end. */
    private static void tick() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player != watched) {
            WATCHES.clear();
            watched = player;
        }
        if (player == null) return;
        for (final KnackDefinition<?> d : KnackApi.knacks().all(LogicalSide.CLIENT)) {
            if (d.behaviour() != Burst.INSTANCE) continue;
            final KnackView view = KnackApi.running().view(player, d.id());
            for (final BurstWatch.Sound s : WATCHES.computeIfAbsent(d.id(), x -> new BurstWatch()).observe(view)) {
                KnackApi.knacks().playSound(player, d, s == BurstWatch.Sound.END ? "end" : "ready");
            }
        }
    }

    private static boolean timing(final KnackView v) {
        return v.run().isPresent() && v.timeLeft().orElse(0) > 0;
    }

    @Override
    public boolean hudVisible(final KnackHudQuery<Burst.Settings> q) {
        return timing(q.view()) || q.view().cooldownLeft() > 0;
    }

    @Override
    public int hudWidth(final KnackHudQuery<Burst.Settings> q) {
        // wide enough for the knack's longest number, so the layout never jumps and the text never overflows
        final Burst.Settings s = q.knack().settings();
        // an early end (a death, a stop) shows the cooldown started over the duration and the cooldown together
        final String widest = "0".repeat(Long.toString(Burst.seconds((long) s.durationTicks() + s.cooldownTicks())).length());
        return HudBar.OUTER_WIDTH + GAP + Minecraft.getInstance().font.width(Component.translatable("knack.burst.seconds", widest));
    }

    @Override
    public int hudHeight(final KnackHudQuery<Burst.Settings> q) {
        return Math.max(HudBar.OUTER_HEIGHT, Minecraft.getInstance().font.lineHeight);
    }

    @Override
    public void renderHud(final KnackHudFrame<Burst.Settings> f) {
        final KnackView v = f.query().view();
        final Burst.Settings s = f.query().knack().settings();
        final Map<String, Integer> cues = f.query().knack().knack().cues();
        final boolean timing = timing(v);
        final long ticks = timing ? v.timeLeft().orElse(0) : v.cooldownLeft();
        final double share = timing ? Burst.share(v.timeLeft(), s.durationTicks()) : Burst.cooledShare(v.cooldownLeft(), s.cooldownTicks());
        final int colour = timing ? cues.getOrDefault("timer", TIMER) : cues.getOrDefault("cooldown", COOLDOWN);
        final int height = hudHeight(f.query());
        HudBar.draw(f.graphics(), f.x(), f.y() + (height - HudBar.OUTER_HEIGHT) / 2, share, colour);
        final Minecraft mc = Minecraft.getInstance();
        f.graphics().drawString(mc.font, Component.translatable("knack.burst.seconds", Burst.seconds(ticks)),
                f.x() + HudBar.OUTER_WIDTH + GAP, f.y() + (height - mc.font.lineHeight) / 2 + 1, TEXT, true);
    }
}
