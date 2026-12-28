package dev.acemagex.dwindle.client;

import com.mojang.blaze3d.platform.Window;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.dwindle.rules.Numbers;
import dev.acemagex.heddle.api.BodySize;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** What the camera's numbers are for the player whose eyes it uses. For one of normal size or larger they are the game's own. */
public final class Eyes {

    /** A full-size walk's sway, which the game never goes beyond. */
    private static final float MOST = 0.1F;

    private Eyes() {
    }

    private static double size() {
        return Minecraft.getInstance().getCameraEntity() instanceof Player player ? player.getScale() : 1;
    }

    /** What a length beside the eyes is multiplied by. */
    public static double length() {
        return BodySize.length(size());
    }

    /**
     * How far from the eyes the picture begins.
     *
     * @param view what is seen from top to bottom, in degrees
     */
    public static double near(final double view, final double own) {
        final double size = size();
        if (size >= 1) return own;
        final Minecraft game = Minecraft.getInstance();
        // from behind, the picture must not reach farther to the sides than the camera's feelers
        if (!game.options.getCameraType().isFirstPerson()) return own * BodySize.length(size);
        final Window window = game.getWindow();
        return Settings.client().near(size, view, (double) window.getWidth() / window.getHeight(), own);
    }

    /** The way walked, by which the view sways: one sway to as many of a small player's own steps. */
    public static float way(final float own) {
        final double size = size();
        return size >= 1 ? own : (float) (own / Settings.client().walk(size));
    }

    /** How strongly the view sways: for a small player as on a full-size walk. */
    public static float strength(final float own) {
        final double size = size();
        if (size >= 1) return own;
        final Numbers n = Settings.client();
        return (float) (n.get(Num.BOB) * Math.min(MOST, own / n.walk(size)));
    }

    /** How far the sway shifts the world: by a small player's own measure. */
    public static float shift(final float own) {
        final double size = size();
        return size >= 1 ? own : (float) (own * size);
    }

    /** The game widens the view with speed, and narrows it for a slow player. A small one is slow by nature: only what else changes their speed counts. */
    static void widens(final ComputeFovModifierEvent event) {
        final Player player = event.getPlayer();
        final double ours = Body.held(player, Attributes.MOVEMENT_SPEED);
        final float normal = player.getAbilities().getWalkingSpeed();
        if (ours == 1 || ours <= 0 || normal == 0) return;
        final double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) / normal;
        final double wide = event.getFovModifier() * (speed / ours + 1) / (speed + 1);
        event.setNewFovModifier((float) Mth.lerp(Minecraft.getInstance().options.fovEffectScale().get(), 1, wide));
    }
}
