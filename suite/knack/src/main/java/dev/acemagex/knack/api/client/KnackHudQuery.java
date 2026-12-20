package dev.acemagex.knack.api.client;

import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackView;
import net.minecraft.client.player.LocalPlayer;

/** A HUD question about one knack the held stack carries, with its state as the client holds it. Since 0.1.0. */
public record KnackHudQuery<S>(LocalPlayer player, KnackContext<S> knack, KnackView view) { }
