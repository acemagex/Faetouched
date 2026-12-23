package dev.acemagex.effluvia.api;

/**
 * What a cloud block needs to know about its gas when the block is registered.
 *
 * @param rising true: the layers hang from the top of the cell; false: they lie on its floor
 * @param tint   the colour laid over the model's tint index 0, as 0xRRGGBB
 * @param light  the light the cloud gives, 0 to 15
 */
public record CloudLook(boolean rising, int tint, int light) {

    public CloudLook {
        if (tint < 0 || tint > 0xFFFFFF) {
            throw new IllegalArgumentException("tint must be 0x000000 to 0xFFFFFF, not " + tint);
        }
        if (light < 0 || light > 15) {
            throw new IllegalArgumentException("light must be 0 to 15, not " + light);
        }
    }
}
