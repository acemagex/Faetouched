package dev.acemagex.dwindle.body;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.rules.Num;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

/**
 * How small the game lets a body be. Its size attribute stops at a sixteenth, on the server and on each player's own computer alike, so
 * both must have the lower floor, or one would draw a sixteenth where the other counts less. The attribute doesn't know whose size it
 * holds: the floor is lower for every creature, and only one that something else makes smaller than a sixteenth is any different for it.
 */
public final class Floor {

    private static final Logger LOG = LogUtils.getLogger();

    private Floor() {
    }

    /** Lets a body be as small as our own smallest. Never raises the floor. After the mods that set the attributes' ranges from a file. */
    public static void lower() {
        final RangedAttribute scale = (RangedAttribute) Attributes.SCALE.value();
        final double was = scale.getMinValue();
        if (was <= Num.SIZE.least()) return;
        ObfuscationReflectionHelper.setPrivateValue(RangedAttribute.class, scale, Num.SIZE.least(), "minValue");
        LOG.info("Dwindle: a body may be as small as {} now, instead of {}", scale.getMinValue(), was);
    }
}
