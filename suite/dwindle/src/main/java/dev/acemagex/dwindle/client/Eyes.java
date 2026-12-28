package dev.acemagex.dwindle.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

    /**
     * The sway of a small player's view: as strong as on a full-size walk, one sway to as many of their own steps, and shifting the world
     * by their own measure. The hand is drawn as large as ever, so it shifts as ever.
     *
     * @return false if the game's own will do
     */
    public static boolean sway(final PoseStack pose, final float partial, final boolean hand) {
        if (!(Minecraft.getInstance().getCameraEntity() instanceof Player player) || player.getScale() >= 1) return false;
        final Numbers n = Settings.client();
        final double size = player.getScale();
        final double walk = n.walk(size);
        final double way = -(player.walkDist + (player.walkDist - player.walkDistO) * partial) / walk * Math.PI;
        final double strength = n.get(Num.BOB) * Math.min(MOST, Mth.lerp(partial, player.oBob, player.bob) / walk);
        final double shift = strength * (hand ? 1 : size);
        pose.translate(Math.sin(way) * shift * 0.5, -Math.abs(Math.cos(way) * shift), 0);
        pose.mulPose(Axis.ZP.rotationDegrees((float) (Math.sin(way) * strength * 3)));
        pose.mulPose(Axis.XP.rotationDegrees((float) (Math.abs(Math.cos(way - 0.2) * strength) * 5)));
        return true;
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
