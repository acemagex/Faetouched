package net.faetouched.fixes.fix.watut;

import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/** Watut's own particle engine. It makes one for the whole game, in the first world. */
public interface ParticleWorld {

    void faetouched_fixes$world(@Nullable ClientLevel level);

    /** Holds the engine once Watut has made it. */
    final class Engine {
        private static @Nullable ParticleWorld engine;

        private Engine() {
        }

        public static void made(ParticleWorld made) {
            engine = made;
        }

        public static void enter(@Nullable ClientLevel level) {
            if (engine != null) {
                engine.faetouched_fixes$world(level);
            }
        }
    }
}
