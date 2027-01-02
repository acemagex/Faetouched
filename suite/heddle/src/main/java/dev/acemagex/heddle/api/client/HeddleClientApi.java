package dev.acemagex.heddle.api.client;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.resources.model.BakedModel;
import org.jetbrains.annotations.ApiStatus;

/**
 * The entry point to Heddle's client services. Reach it only from client code (a class under a {@code client}
 * package, loaded only on a physical client).
 *
 * <p>Since 0.7.0 (suite/heddle/docs/client-cues-and-hud.md).
 */
public final class HeddleClientApi {

    private static volatile Services services;

    private HeddleClientApi() {
    }

    /** Cues on block faces. */
    public static BlockCues cues() {
        return services().cues();
    }

    /** Outlines of blocks, seen through everything when asked (since 0.12.0). */
    public static BlockOutlines outlines() {
        return services().outlines();
    }

    /** Listeners on the client for a {@code PlayerData}'s value. */
    public static PlayerDataClient playerData() {
        return services().playerData();
    }

    /** Scenes drawn and picked on this client (since 0.10.0). */
    public static Scenes scenes() {
        return services().scenes();
    }

    /** The effect slot on this client (since 0.10.0). */
    public static ClientEffects effects() {
        return services().effects();
    }

    /** The spell files, for an editor that makes them (since 0.29.0). */
    public static SpellFiles spellFiles() {
        return services().spellFiles();
    }

    /** The crosshair's pick (since 0.10.0). */
    public static Picks picks() {
        return services().picks();
    }

    /**
     * A model whose {@link OwnFace}s are drawn with their own light and the material of what they show (since 0.39.0). For
     * {@code ModelEvent.ModifyBakingResult}. Without Sodium, or when it has changed, the faces carry their darkness in their colour; without
     * Iris and a shader pack there are no materials to tell apart.
     */
    public static BakedModel withOwnFaces(final BakedModel model) {
        return services().withOwnFaces(model);
    }

    /** The client player's running (unpaused) timed input, if any. */
    public static Optional<ClientTimedInput> timedInput() {
        return services().timedInput();
    }

    /**
     * Called once by Heddle's client side. Refuses any caller outside Heddle's module and
     * {@code dev.acemagex.heddle.client}, and refuses a second call.
     */
    @ApiStatus.Internal
    public static synchronized void install(final Services impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HeddleClientApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle.client")) {
            throw new IllegalStateException("HeddleClientApi.install is Heddle's own");
        }
        if (services != null) throw new IllegalStateException("Heddle's client services are already installed");
        services = Objects.requireNonNull(impl, "services");
    }

    private static Services services() {
        final Services s = services;
        if (s == null) throw new IllegalStateException("Heddle's client services are not installed (not a client, or used before Heddle's constructor ran)");
        return s;
    }

    /** What Heddle's client side installs. Implemented by Heddle only. */
    @ApiStatus.Internal
    public interface Services {
        BlockCues cues();

        PlayerDataClient playerData();

        Optional<ClientTimedInput> timedInput();

        /** Since 0.10.0. */
        Scenes scenes();

        /** Since 0.10.0. */
        ClientEffects effects();

        /** Since 0.10.0. */
        Picks picks();

        /** Since 0.12.0. */
        BlockOutlines outlines();

        /** Since 0.29.0. */
        SpellFiles spellFiles();

        /** Since 0.39.0. */
        BakedModel withOwnFaces(BakedModel model);
    }
}
