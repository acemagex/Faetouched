package dev.acemagex.cantrip.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * One way a Species answers what is done to it: Java, registered at startup in {@link RegisterCantripEvent}, named by a
 * species file's {@code behaviours} and tuned by the settings beside its name. It answers at once and is done: it never walks
 * a creature, turns it, or chooses whom it hunts, which are its goals' or its mind's.
 *
 * <p>Cantrip reads {@code chance}, {@code cooldown}, {@code elements}, {@code when} and {@code show} for every behaviour and
 * asks it only when those allow it; a behaviour sees the rest.
 *
 * <p><b>Implemented by mods:</b> this interface may only gain {@code default} methods.
 *
 * @param <S> what it reads from its settings at load and is handed back each time it is asked
 */
public interface SpeciesBehaviour<S> {

    /** Reads and checks its own settings, once, at load. */
    DataResult<S> read(JsonObject settings, PieceReadEnv env);

    /** A spell's bolt is about to strike it. The way the bolt goes instead; empty, and it strikes. */
    default Optional<Vec3> bolt(final S settings, final Answering to) {
        return Optional.empty();
    }

    /** Somebody's blow has hurt it, by spell, weapon or bite, and it lives. Asked at the end of that tick. Whether it did anything. */
    default boolean struck(final S settings, final Answering to) {
        return false;
    }
}
