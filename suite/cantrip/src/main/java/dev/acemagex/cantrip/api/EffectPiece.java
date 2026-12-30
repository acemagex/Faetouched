package dev.acemagex.cantrip.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import java.util.Set;

/**
 * One kind of effect piece: Java, registered at startup in {@link RegisterCantripEvent}, tuned by data (the contract,
 * section 3.5). A spell is a tree of pieces: a delivery (a bolt, a line, a burst) and the effects it runs on what it
 * reaches (damage, a status, a ward).
 *
 * <p><b>Implemented by mods:</b> this interface may only gain {@code default} methods.
 *
 * @param <S> what the piece reads from its settings at load and is handed back each time it runs
 */
public interface EffectPiece<S> {

    PieceKind kind();

    /** Setting keys that a pair's design and a curio source may change; any other key in their {@code settings} is refused
     *  at load. A pair with no line of its own shows such a setting as its file writes it: open none whose value is an ID. */
    default Set<String> openSettings() {
        return Set.of();
    }

    /** The child lists this piece runs ({@code on_hit}, {@code each_pulse}, {@code on_end}); others are refused at load. */
    default Set<String> children() {
        return Set.of();
    }

    /** The child lists a pair's design may add pieces to ({@code add_children}) and a named effect may put its worn
     *  results in ({@code results}). */
    default Set<String> openChildren() {
        return Set.of();
    }

    /** Reads and checks the piece's settings (the piece call without {@code piece} and its child lists), once, at load. */
    DataResult<S> read(JsonObject settings, PieceReadEnv env);

    /** Runs the piece once, on the server, inside Cantrip's engine. */
    void run(S settings, PieceRun run);
}
