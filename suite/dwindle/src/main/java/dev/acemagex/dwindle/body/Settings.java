package dev.acemagex.dwindle.body;

import dev.acemagex.dwindle.net.NumbersMessage;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.dwindle.rules.Numbers;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * {@code config/dwindle-server.toml}: the numbers of taste. NeoForge reads the file again once it is another, but tells players only as
 * they join, so Dwindle sends them itself, whoever changed them. A client goes by what it was sent and never by its own file.
 */
public final class Settings {

    /** The one setting that is no number: its name in the file and in the command. */
    public static final String STAYS_KEY = "stay_tiny_after_death";

    private static final ModConfigSpec SPEC;
    private static final Map<Num, ModConfigSpec.DoubleValue> VALUES = new EnumMap<>(Num.class);
    private static final ModConfigSpec.BooleanValue STAYS;

    /** What the server goes by. */
    private static volatile Numbers server = Numbers.SHIPPED;
    /** What this computer's own player goes by: what the server sent last. */
    private static volatile Numbers client = Numbers.SHIPPED;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("How a small body moves, reaches and sees. Each number holds for a body of a sixteenth and for smaller ones; sizes between", "that and a normal body follow evenly. /dwindle try <number> <value> changes one while playing.").push("body");
        for (final Num n : Num.values()) VALUES.put(n, b.comment(n.says()).defineInRange(n.key(), n.shipped(), n.least(), n.most()));
        STAYS = b.comment("Whether one who dies small wakes small.").define(STAYS_KEY, false);
        b.pop();
        SPEC = b.build();
    }

    private Settings() {
    }

    public static void register(final ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "dwindle-server.toml");
    }

    public static Numbers server() {
        return server;
    }

    public static Numbers client() {
        return client;
    }

    public static Numbers of(final boolean clientSide) {
        return clientSide ? client : server;
    }

    /** A client was told. */
    public static void told(final Numbers numbers) {
        client = numbers;
    }

    /** Writes other numbers into the file; everybody goes by them at once. */
    public static void change(final MinecraftServer on, final Numbers numbers) {
        VALUES.forEach((n, v) -> v.set(numbers.get(n)));
        STAYS.set(numbers.staysAfterDeath());
        SPEC.save();
        take(on);
    }

    /** The file was read, on whatever thread that was. The server takes it over on its own. */
    public static void read(final ModConfig config) {
        final MinecraftServer on = ServerLifecycleHooks.getCurrentServer();
        if (config.getSpec() == SPEC && on != null) on.execute(() -> take(on));
    }

    /** The server goes by the file as it is now, and tells everybody if that is something else. */
    public static void take(final MinecraftServer on) {
        final Numbers now = file();
        if (now.equals(server)) return;
        server = now;
        for (final ServerPlayer p : on.getPlayerList().getPlayers()) tell(p);
    }

    public static void tell(final ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new NumbersMessage(server));
    }

    /** What the file says, for whoever wants to know whether it was written. */
    public static Numbers file() {
        if (!SPEC.isLoaded()) return Numbers.SHIPPED;
        final double[] values = new double[Num.values().length];
        VALUES.forEach((n, v) -> values[n.ordinal()] = v.getAsDouble());
        return Numbers.of(values, STAYS.getAsBoolean());
    }
}
