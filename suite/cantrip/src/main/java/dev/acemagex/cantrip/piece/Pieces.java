package dev.acemagex.cantrip.piece;

import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceKind;
import dev.acemagex.cantrip.api.RegisterCantripEvent;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The registry of effect pieces and species behaviours: Cantrip's built-ins and any other mod's, fixed once {@link RegisterCantripEvent} has been
 * posted (sketch 4). A second piece under one ID throws; a delivery from a namespace other than cantrip is refused in
 * 0.1.x, since deliveries reach the world through Cantrip's engine, which is not public.
 */
public final class Pieces implements RegisterCantripEvent.Registrar {

    private final Map<ResourceLocation, EffectPiece<?>> pieces = new TreeMap<>();
    private final Map<ResourceLocation, SpeciesBehaviour<?>> behaviours = new TreeMap<>();
    private boolean frozen;

    public Pieces() {
        Builtins.register(this::builtin);
        Behaviours.register(behaviours::put);
    }

    private void builtin(final ResourceLocation id, final EffectPiece<?> piece) {
        pieces.put(id, piece);
    }

    @Override
    public void piece(final ResourceLocation id, final EffectPiece<?> piece) {
        if (frozen) throw new IllegalStateException("Cantrip's pieces are fixed after RegisterCantripEvent: " + id);
        if (pieces.containsKey(id)) throw new IllegalArgumentException("a second Cantrip piece under " + id);
        if (piece.kind() == PieceKind.DELIVERY && !"cantrip".equals(id.getNamespace())) {
            throw new IllegalArgumentException("a delivery piece from another mod is not allowed in Cantrip yet: " + id + " (register an effect)");
        }
        pieces.put(id, piece);
    }

    @Override
    public void behaviour(final ResourceLocation id, final SpeciesBehaviour<?> behaviour) {
        if (frozen) throw new IllegalStateException("Cantrip's behaviours are fixed after RegisterCantripEvent: " + id);
        if (behaviours.putIfAbsent(id, behaviour) != null) throw new IllegalArgumentException("a second Cantrip behaviour under " + id);
    }

    public void freeze() {
        frozen = true;
    }

    public Optional<EffectPiece<?>> get(final ResourceLocation id) {
        return Optional.ofNullable(pieces.get(id));
    }

    public Map<ResourceLocation, EffectPiece<?>> all() {
        return Collections.unmodifiableMap(pieces);
    }

    public Map<ResourceLocation, SpeciesBehaviour<?>> behaviours() {
        return Collections.unmodifiableMap(behaviours);
    }
}
