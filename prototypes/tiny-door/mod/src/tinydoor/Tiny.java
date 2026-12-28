package tinydoor;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** A stand-in for the potion: what makes the player 1/16, what goes with it, and the camera's mend. */
public final class Tiny {

    static final double SIZE = 1 / 16.0;
    private static final ResourceLocation SHRUNK = id("shrunk"), PACE = id("pace");
    private static final List<Holder<Attribute>> FOLLOW = List.of(Attributes.MOVEMENT_SPEED, Attributes.GRAVITY, Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT);

    /** Speed, fall, jump and step follow the size, worked out anew each tick. Off: today's full-size ones. */
    static volatile boolean inProportion = true;
    /** The camera draws things nearer than 0.05 blocks while the player is tiny. */
    static volatile boolean cameraMend;

    private Tiny() {}

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("tinydoor", path);
    }

    /** On the server; the game tells the client. */
    static void drink(final LivingEntity who, final boolean tiny) {
        final AttributeInstance scale = who.getAttribute(Attributes.SCALE);
        if (tiny) scale.addOrReplacePermanentModifier(new AttributeModifier(SHRUNK, SIZE - 1, Operation.ADD_MULTIPLIED_TOTAL));
        else scale.removeModifier(SHRUNK);
    }

    /** Before each tick of a player, on both sides, so that neither waits for the other after a crossing. */
    static void follow(final Player p) {
        final double size = p.getScale();
        final boolean wanted = inProportion && size < 0.999;
        for (final Holder<Attribute> a : FOLLOW) {
            final AttributeInstance i = p.getAttribute(a);
            final AttributeModifier has = i.getModifier(PACE);
            if (!wanted) {
                if (has != null) i.removeModifier(PACE);
            } else if (has == null || has.amount() != size - 1) {
                i.addOrUpdateTransientModifier(new AttributeModifier(PACE, size - 1, Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** The nearest distance the camera draws: 0.00625 at 1/16, the game's own 0.05 from half size on. */
    public static float near() {
        final Player p = Minecraft.getInstance().player;
        return cameraMend && p != null ? Math.min(0.05F, 0.1F * p.getScale()) : 0.05F;
    }
}
