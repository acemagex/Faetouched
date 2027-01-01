package dev.acemagex.wicket.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.flight.Air;
import dev.acemagex.wicket.client.flight.Passage;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * The boat at the castle's shore, by which one leaves the game. Whoever sits down in it drifts out onto the lake, it gets dark, and
 * the game ends. Until then they can step out again, and nothing has happened.
 */
final class Ferry {

    private static final Logger LOG = LogUtils.getLogger();
    /** In ticks: when it begins to get dark, when the game ends, and how much quicker the light comes back. */
    private static final int DARKENS = 20, LEAVES = 100, BACK = 5;
    /** What the boat gains in a tick. The water takes a tenth of its speed, so it ends at ten times this. */
    private static final double DRIFT = 0.012;

    private int sat, before;

    Ferry(final BooleanSupplier visiting) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick(visiting.getAsBoolean()));
    }

    private void tick(final boolean visiting) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        before = sat;
        // whoever is pulled out of it goes into their world, and the game goes on. A boat in that world is only a boat
        if (!visiting || p == null || !Air.isHere() || Passage.isPulling()) {
            sat = 0;
            return;
        }
        // the menu holds everything
        if (mc.screen != null) return;
        if (!(p.getVehicle() instanceof Boat b)) {
            if (sat > 0) mc.gui.setOverlayMessage(Component.empty(), false);
            sat = Math.max(0, sat - BACK);
            return;
        }
        final Component words = Component.translatable("wicket.boat.leaves", mc.options.keyShift.getTranslatedKeyMessage());
        // in place of the game's own words about the key, which it says and shows as one sits down
        if (sat == 0) mc.getNarrator().sayNow(words);
        mc.gui.setOverlayMessage(words, false);
        b.setDeltaMovement(b.getDeltaMovement().add(Vec3.directionFromRotation(0, b.getYRot()).scale(DRIFT)));
        if (++sat < LEAVES) return;
        LOG.info("Wicket: the player leaves the game by the boat");
        mc.stop();
    }

    boolean isLeaving() {
        return sat > 0;
    }

    /** The dark, over the land and under the words. */
    void paint(final GuiGraphics g, final float partialTick) {
        final double k = Math.clamp((before + (sat - before) * (double) partialTick - DARKENS) / (LEAVES - DARKENS - 5), 0, 1);
        if (k > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) Math.round(255 * k) << 24);
    }
}
