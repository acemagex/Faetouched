package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.ApiStatus;

/**
 * The entry point to Heddle's services. Register types, mergers and sync channels in {@link RegisterHeddleEvent};
 * reach the rest here.
 */
public final class HeddleApi {

    private static volatile Services services;

    private HeddleApi() {
    }

    /**
     * A reader bound to the running server's registries.
     *
     * @throws IllegalStateException when no server is running: inside a reload listener use
     *         {@link #rules(HolderLookup.Provider)} with {@code event.getServerResources().getRegistryLookup()}
     */
    public static RuleReader rules() {
        return services().rules();
    }

    /**
     * A reader bound to these registries: the one to use inside a reload listener.
     *
     * @param registries in {@code AddReloadListenerEvent}, {@code event.getServerResources().getRegistryLookup()}: the lookup the
     *        game reads its recipes with, which takes a tag's name before the tag is filled. With {@code event.getRegistryAccess()}
     *        a rule that names a tag inline is refused at a server's first start ({@code Missing tag}), unless another file
     *        of the same load happened to name that tag before it
     */
    public static RuleReader rules(final HolderLookup.Provider registries) {
        return services().rules(Objects.requireNonNull(registries, "registries"));
    }

    /** What is registered now. */
    public static RuleTypes types() {
        return services().types();
    }

    public static Mergers mergers() {
        return services().mergers();
    }

    /** The medium interface: emit at a cell and be told how much was taken. Never null; with no engine it vents all. */
    public static Medium medium() {
        return services().medium();
    }

    /** One arbiter of what a player is doing, and the player's own clock (since 0.7.0). */
    public static Activities activities() {
        return services().activities();
    }

    /** Timed input: a beat with an owner, judged on the client, bounded and scored by the server (since 0.7.0). Server thread. */
    public static TimedInputs timedInputs() {
        return services().timedInputs();
    }

    /** Acting on the world as a player (since 0.7.0). Server thread only. */
    public static PlayerActions actions() {
        return services().actions();
    }

    /** A tool's rules, asked of the stack (since 0.7.0). Either side. */
    public static ToolRules tools() {
        return services().tools();
    }

    /** The describers per data component type, for lines in another mod's words and colours (since 0.9.0). Either side. */
    public static Describers describers() {
        return services().describers();
    }

    /** Watching a held zone: told when a watched block stops being what the holder expects (since 0.9.0). Server thread. */
    public static ZoneWatches zoneWatches() {
        return services().zoneWatches();
    }

    /** Kinds of target: reading a target file, finding an entity, placing an anchor (since 0.9.0). */
    public static Targets targets() {
        return services().targets();
    }

    /** The effect slot: an effect played at an anchor, sent to every player tracking the place (since 0.10.0). */
    public static Effects effects() {
        return services().effects();
    }

    /** What a living entity wears: armour, and Curios slots when Curios is installed (since 0.11.0). Either side. */
    public static Worn worn() {
        return services().worn();
    }

    /** Claims on places for a player's input, asked on either side (since 0.11.0). */
    public static InputClaims inputClaims() {
        return services().inputClaims();
    }

    /** Keeping a place loaded and ticking while something runs in it, within the server's caps (since 0.22.0). Server thread. */
    public static ChunkHolds chunkHolds() {
        return services().chunkHolds();
    }

    /** What a stack is put together from: the named stacks in it, read only. Since 0.24.0. */
    public static StackParts parts() {
        return services().parts();
    }

    /**
     * Called once by Heddle itself, from its constructor. Refuses any caller outside Heddle's module and
     * {@code dev.acemagex.heddle}, and refuses a second call.
     */
    @ApiStatus.Internal
    public static synchronized void install(final Services impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HeddleApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.heddle")) {
            throw new IllegalStateException("HeddleApi.install is Heddle's own");
        }
        if (services != null) throw new IllegalStateException("Heddle's services are already installed");
        services = Objects.requireNonNull(impl, "services");
    }

    private static Services services() {
        final Services s = services;
        if (s == null) throw new IllegalStateException("Heddle is not loaded yet (HeddleApi was used before Heddle's constructor ran)");
        return s;
    }

    /** What Heddle installs. Implemented by Heddle only; no other mod implements it. */
    @ApiStatus.Internal
    public interface Services {
        /** @throws IllegalStateException when no server is running */
        RuleReader rules();

        RuleReader rules(HolderLookup.Provider registries);

        RuleTypes types();

        Mergers mergers();

        Medium medium();

        /** Since 0.7.0. */
        ToolRules tools();

        /** Since 0.7.0. */
        PlayerActions actions();

        /** Since 0.7.0. */
        Activities activities();

        /** Since 0.7.0. */
        TimedInputs timedInputs();
        /** Since 0.9.0. */
        Targets targets();
        /** Since 0.9.0. */
        Describers describers();
        /** Since 0.9.0. */
        ZoneWatches zoneWatches();
        /** Since 0.10.0. */
        Effects effects();
        /** Since 0.11.0. */
        InputClaims inputClaims();
        /** Since 0.11.0. */
        Worn worn();
        /** Since 0.22.0. */
        ChunkHolds chunkHolds();
        /** Since 0.24.0. */
        StackParts parts();
    }
}
