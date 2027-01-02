package dev.acemagex.dwindle.client;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.entity.Entity;

/** How light it is where somebody stands among tiny blocks (docs/tiny-light.md): the game knows only the real block about them all. For the mixins. */
public final class TinyEyes {

    private TinyEyes() {
    }

    /** The light on a creature or a thing, by where the game asks for it: at its eyes. */
    public static int light(final Entity who, final float partial, final int usual) {
        final int here = TinyLight.at(who.level(), who.getLightProbePosition(partial), usual);
        return who.isOnFire() ? LightTexture.pack(LightTexture.block(LightTexture.FULL_BRIGHT), LightTexture.sky(here)) : here;
    }
}
