package dev.acemagex.dwindle.client;

import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyFlame;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The flame on a tiny candle or torch: as the game's own small one, but as large as the candle asks for, and it stays on its wick. */
final class Flame extends TextureSheetParticle {

    /** A candle's flame beside a torch's, as the game has it. */
    private static final float SMALL = 0.5f;

    private Flame(final ClientLevel level, final double x, final double y, final double z, final float size) {
        super(level, x, y, z);
        quadSize *= SMALL * size / TinyCells.SIDE;
        lifetime = (int) (8 / (random.nextFloat() * 0.8 + 0.2)) + 4;
        hasPhysics = false;
    }

    static void register(final IEventBus modBus) {
        // in the place of a speed, which it has none of, it is told how large its candle is, and whether it burns blue
        modBus.addListener(RegisterParticleProvidersEvent.class, e -> e.registerSpriteSet(TinyFlame.KIND.get(), sprites ->
                (final SimpleParticleType kind, final ClientLevel level, final double x, final double y, final double z, final double size, final double blue, final double none) -> lit(level, x, y, z, (float) size, sprites.get((int) blue, 1))));
    }

    private static Flame lit(final ClientLevel level, final double x, final double y, final double z, final float size, final TextureAtlasSprite looks) {
        final Flame out = new Flame(level, x, y, z, size);
        out.setSprite(looks);
        return out;
    }

    /** It is small already, also where somebody tiny stands beside it ({@link Specks}). */
    @Override
    public Particle scale(final float by) {
        return this;
    }

    @Override
    public float getQuadSize(final float partial) {
        final float gone = (age + partial) / lifetime;
        return quadSize * (1 - gone * gone * 0.5f);
    }

    @Override
    protected int getLightColor(final float partial) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
