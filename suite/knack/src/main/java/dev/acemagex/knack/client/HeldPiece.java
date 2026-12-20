package dev.acemagex.knack.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.HudFrame;
import dev.acemagex.heddle.api.client.HudPiece;
import dev.acemagex.heddle.api.client.HudQuery;
import dev.acemagex.knack.Knack;
import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.SlotKind;
import dev.acemagex.knack.api.client.KnackClientBehaviour;
import dev.acemagex.knack.api.client.KnackHudFrame;
import dev.acemagex.knack.api.client.KnackHudQuery;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;

/**
 * {@code knack:held}: Knack's one Heddle HUD piece, laying out the visible elements of the held stack's knacks left to
 * right, active first, 4 GUI pixels apart; nothing outside survival. Heddle asks a piece {@code visible} first each frame
 * and {@code width}, {@code height} and {@code render} only while it is visible, so the elements are worked out in
 * {@code visible} and reused by the other three. As Heddle's own HUD layer does, a behaviour whose client half throws, or
 * leaves the pose stack unbalanced while drawing, is logged once and left out for the session, and each element is
 * drawn inside its own pushed transform. After a throw Knack pops only that entry; if the stack is anywhere else (the
 * element pushed or popped too many), Knack stops drawing for the frame and leaves the stack to Heddle's HudLayer,
 * whose clean-up knows its own entries and NeoForge's.
 */
public final class HeldPiece implements HudPiece {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int GAP = 4;
    private final ClientBehaviours behaviours;
    private final Set<ResourceLocation> broken = ConcurrentHashMap.newKeySet();
    private List<Element<?>> elements = List.of();

    private record Element<S>(ResourceLocation behaviourId, KnackClientBehaviour<S> behaviour, KnackHudQuery<S> query, int width, int height) { }

    public HeldPiece(final ClientBehaviours behaviours) {
        this.behaviours = behaviours;
    }

    private void fail(final ResourceLocation behaviour, final String where, final Throwable e) {
        if (broken.add(behaviour)) LOG.error("Knack: the client half of {} threw in {}; it is left out of the HUD until the game restarts", behaviour, where, e);
    }

    private void unbalanced(final ResourceLocation behaviour) {
        if (broken.add(behaviour)) LOG.error("Knack: the client half of {} left the pose stack unbalanced in renderHud (pushed or popped without its pair); it is left out of the HUD until the game restarts", behaviour);
    }

    private List<Element<?>> work(final LocalPlayer player) {
        final Minecraft mc = Minecraft.getInstance();
        final List<Element<?>> out = new ArrayList<>();
        if (mc.gameMode != null && mc.gameMode.getPlayerMode() == GameType.SURVIVAL) {
            final List<KnackContext<?>> held = new ArrayList<>(Knack.knacks().held(player));
            held.sort(Comparator.comparing(k -> k.carried().map(c -> c.slot().kind() == SlotKind.ACTIVE ? 0 : 1).orElse(1)));
            for (final KnackContext<?> k : held) element(player, k).ifPresent(out::add);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private <S> Optional<Element<?>> element(final LocalPlayer player, final KnackContext<S> k) {
        final ResourceLocation id = k.knack().behaviourId();
        if (broken.contains(id)) return Optional.empty();
        final Optional<KnackClientBehaviour<?>> b = behaviours.get(id);
        if (b.isEmpty()) return Optional.empty();
        try {
            // registered under the same ID as the server half, with the same settings type (a wrong one throws here)
            final KnackClientBehaviour<S> behaviour = (KnackClientBehaviour<S>) b.get();
            final KnackHudQuery<S> q = new KnackHudQuery<>(player, k, Knack.running().view(player, k.id()));
            if (!behaviour.hudVisible(q)) return Optional.empty();
            return Optional.of(new Element<>(id, behaviour, q, Math.max(0, behaviour.hudWidth(q)), Math.max(0, behaviour.hudHeight(q))));
        } catch (final RuntimeException e) {
            fail(id, "hudVisible, hudWidth or hudHeight", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean visible(final HudQuery query) {
        elements = work(query.player());
        return !elements.isEmpty();
    }

    @Override
    public int width(final HudQuery query) {
        int w = 0;
        for (final Element<?> x : elements) w += x.width();
        return w + GAP * Math.max(0, elements.size() - 1);
    }

    @Override
    public int height(final HudQuery query) {
        int h = 0;
        for (final Element<?> x : elements) h = Math.max(h, x.height());
        return h;
    }

    @Override
    public void render(final HudFrame frame) {
        int x = frame.x();
        for (final Element<?> e : elements) {
            if (!broken.contains(e.behaviourId()) && !draw(e, frame, x)) return;
            x += e.width() + GAP;
        }
    }

    /** Draws one element; false when the stack was left where Knack cannot safely put it back (stop drawing this frame). */
    private <S> boolean draw(final Element<S> e, final HudFrame frame, final int x) {
        final GuiGraphics g = frame.graphics();
        g.pose().pushPose();
        final PoseStack.Pose ours = g.pose().last();
        boolean threw = false;
        try {
            e.behaviour().renderHud(new KnackHudFrame<>(e.query(), g, frame.delta(), x, frame.y()));
        } catch (final RuntimeException ex) {
            threw = true;
            fail(e.behaviourId(), "renderHud", ex);
        }
        final boolean kept = restore(g.pose(), ours);
        // an element that leaves the stack unbalanced without throwing is left out too, so it costs one frame only
        if (!kept && !threw) unbalanced(e.behaviourId());
        return kept;
    }

    /**
     * Pops this element's own entry when it is on top, and answers true; otherwise pops nothing and answers false: the
     * element left extra entries or took some of the ones below, which only Heddle's HudLayer (which knows its own and
     * NeoForge's entries) can put right, so Knack draws nothing more this frame.
     */
    static boolean restore(final PoseStack pose, final PoseStack.Pose ours) {
        if (pose.last() != ours) return false;
        pose.popPose();
        return true;
    }
}
