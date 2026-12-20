package dev.acemagex.cantrip.piece;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.engine.Pipeline;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * Re-reads a piece call with a pair's or a curio source's settings merged over its own (sketch 6.3): the piece's own {@code read} checks
 * the result again. The loader has already refused a file whose keys the piece does not open, so a failure
 * here keeps the call as it was.
 */
public final class Rereader implements Pipeline.Reread {

    private final Function<ResourceLocation, EffectPiece<?>> pieces;
    private final PieceReadEnv env;

    public Rereader(final Function<ResourceLocation, EffectPiece<?>> pieces, final PieceReadEnv env) {
        this.pieces = pieces;
        this.env = env;
    }

    @Override
    public Model.PieceCall apply(final Model.PieceCall node, final JsonObject extra) {
        final EffectPiece<?> piece = pieces.apply(node.piece());
        if (piece == null) return node;
        final JsonObject merged = node.settings().deepCopy();
        for (final Map.Entry<String, JsonElement> e : extra.entrySet()) merged.add(e.getKey(), e.getValue().deepCopy());
        return piece.read(merged, env).result()
                .map(read -> new Model.PieceCall(node.piece(), merged, read, node.children(), node.path()))
                .orElse(node);
    }
}
