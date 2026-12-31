package lobbydoor;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TrackingEmitter;

/** The game has one list of particles. Immersive Portals ticks and draws only those of the world in place, so both sessions share it. */
final class Particles {
    private Particles() {}

    @SuppressWarnings("unchecked")
    static void forget(ClientLevel gone) {
        try {
            Field level = Particle.class.getDeclaredField("level"), all = ParticleEngine.class.getDeclaredField("particles"), added = ParticleEngine.class.getDeclaredField("particlesToAdd"),
                    emitters = ParticleEngine.class.getDeclaredField("trackingEmitters");
            for (Field f : new Field[] {level, all, added, emitters}) f.setAccessible(true);
            ParticleEngine e = Sessions.mc.particleEngine;
            for (Queue<Particle> q : ((Map<?, Queue<Particle>>) all.get(e)).values()) q.removeIf(p -> of(level, p) == gone);
            ((Queue<Particle>) added.get(e)).removeIf(p -> of(level, p) == gone);
            ((Queue<TrackingEmitter>) emitters.get(e)).removeIf(p -> of(level, p) == gone);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    private static Object of(Field f, Particle p) {
        try { return f.get(p); } catch (IllegalAccessException x) { throw new IllegalStateException(x); }
    }
}
