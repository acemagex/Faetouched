package net.faetouched.fixes.fix.flight;

import java.util.EnumMap;
import java.util.Map;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The numbers of {@code flight_speed_limit}, in {@code config/faetouched_fixes-server.toml}. The server's hold for everybody. NeoForge
 * hands a file to players only as they join, so the mod sends the numbers itself, then and at each change, whoever made it.
 */
public final class FlightSettings {

    static final String FILE_NAME = "faetouched_fixes-server.toml";

    private static final ModConfigSpec SPEC;
    private static final Map<FlightNumber, ModConfigSpec.DoubleValue> VALUES = new EnumMap<>(FlightNumber.class);

    /** What the server goes by; null while none runs. */
    private static volatile FlightNumbers server;
    /** What this computer's own player goes by: what the server sent last, or null if it sent nothing. */
    private static volatile FlightNumbers client;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Flight on open wings: Icarus' wings, the elytra and whatever else glides. Speeds are blocks a second.",
                "For a small player every number is as much smaller as they fall more slowly.",
                "A change holds at once, for everybody. Operators change the first four with /faetouched_flight as well.").push("flight");
        for (FlightNumber n : FlightNumber.values()) if (!n.ofServer()) define(b, n);
        b.pop();
        b.comment("What a server does about a player whose own game holds to other numbers: it sets them back, as the game does with",
                "whoever moves too quickly. Whoever opened their own world to others is trusted.").push("server");
        for (FlightNumber n : FlightNumber.values()) if (n.ofServer()) define(b, n);
        b.pop();
        SPEC = b.build();
    }

    private FlightSettings() {
    }

    private static void define(ModConfigSpec.Builder b, FlightNumber n) {
        VALUES.put(n, b.comment(n.says()).defineInRange(n.key(), n.shipped(), n.least(), n.most()));
    }

    public static void setup(IEventBus mods, ModContainer mod) {
        mod.registerConfig(ModConfig.Type.SERVER, SPEC, FILE_NAME);
        mods.addListener(ModConfigEvent.Reloading.class, event -> read(event.getConfig()));
        mods.addListener(RegisterPayloadHandlersEvent.class, FlightMessage::register);
        final IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(ServerStartingEvent.class, event -> take(event.getServer()));
        game.addListener(ServerStoppedEvent.class, event -> server = null);
        game.addListener(RegisterCommandsEvent.class, event -> FlightCommand.register(event.getDispatcher()));
        game.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) tell(player);
        });
        if (FMLEnvironment.dist.isClient()) FlightClient.setup();
    }

    /** What one side goes by. Null where the fix is off or the server doesn't have it: there flight is the game's own. */
    static FlightNumbers of(boolean clientSide) {
        return clientSide ? client : server;
    }

    static FlightNumbers server() {
        return server;
    }

    /** A client was told, or has left (null). */
    static void told(FlightNumbers numbers) {
        client = numbers;
    }

    /** Writes other numbers into the file; everybody goes by them at once. */
    static void change(MinecraftServer on, FlightNumbers to) {
        VALUES.forEach((n, v) -> v.set(to.get(n)));
        SPEC.save();
        take(on);
    }

    /** The file was read again, on whatever thread that was, and also after our own writing. The server takes it over on its own. */
    private static void read(ModConfig config) {
        final MinecraftServer on = ServerLifecycleHooks.getCurrentServer();
        if (config.getSpec() == SPEC && on != null) on.execute(() -> take(on));
    }

    /** The server goes by the file as it is now, and tells everybody if that is something else. */
    private static void take(MinecraftServer on) {
        final FlightNumbers now = file();
        if (now.equals(server)) return;
        server = now;
        FixesMixinPlugin.LOG.info("Flight on open wings goes by: {}", now);
        for (ServerPlayer player : on.getPlayerList().getPlayers()) tell(player);
    }

    /** Whoever plays without the mod isn't told: the game would refuse to send it. */
    private static void tell(ServerPlayer player) {
        final FlightNumbers now = server;
        if (now != null && player.connection.hasChannel(FlightMessage.TYPE)) PacketDistributor.sendToPlayer(player, new FlightMessage(now));
    }

    private static FlightNumbers file() {
        if (!SPEC.isLoaded()) return FlightNumbers.SHIPPED;
        final double[] values = new double[FlightNumber.values().length];
        VALUES.forEach((n, v) -> values[n.ordinal()] = v.get());
        return FlightNumbers.of(values);
    }
}
