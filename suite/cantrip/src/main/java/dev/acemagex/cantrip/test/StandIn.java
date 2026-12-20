package dev.acemagex.cantrip.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.StaffData;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A player with no client for the server rows, as the game's own test helper makes one
 * ({@code GameTestHelper.makeMockServerPlayerInLevel}): a real {@link ServerPlayer} that logs in, is saved, dies and leaves
 * as any does, on a connection that goes nowhere and keeps what it was sent. In survival. NeoForge's {@code FakePlayer}
 * joins no level, so nothing of that would be tested.
 *
 * <p>Its connection is in no list the server ticks, so {@link #tick} does the half of a player's tick that its connection does.
 */
public final class StandIn {

    /** A pack's own tests may use one too, on a server started with {@code -Dcantrip.standin=true}: the mod's test switch would
     *  add the test slice's data beside the pack's. */
    private static final boolean ALLOWED = Cantrip.TEST || Boolean.getBoolean("cantrip.standin");

    public final ServerPlayer player;
    private final EmbeddedChannel channel;

    private StandIn(final ServerPlayer player, final EmbeddedChannel channel) {
        this.player = player;
        this.channel = channel;
    }

    static GameProfile profile(final String name) {
        return new GameProfile(UUID.nameUUIDFromBytes(("cantrip-test-" + name).getBytes(StandardCharsets.UTF_8)), name);
    }

    /** Logs a player of this name in and stands them here; one who was here before comes back with what was saved. */
    public static StandIn join(final ServerLevel level, final String name, final double x, final double y, final double z) {
        if (!ALLOWED) throw new IllegalStateException("the server runs without -Dcantrip.standin=true");
        final CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile(name), false);
        final ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, x, y, z, 0, 0);
        return new StandIn(p, channel);
    }

    /** The spells on a staff's faces by their paths, joined by commas ("none" for a face without a cut gem, "" for no staff).
     *  Read here for a pack's test, since a script cannot read the item holders: on Java 25 Rhino fails on NeoForge's
     *  {@code DeferredHolder} ("Type T not present"; B-220). */
    public static String spells(final ItemStack stack) {
        final StaffData staff = stack.get(CantripItems.STAFF.get());
        if (staff == null) return "";
        final List<String> out = new ArrayList<>();
        for (final StaffData.Face f : staff.faces()) out.add(CantripItems.spellOf(f.gem().stack()).map(ResourceLocation::getPath).orElse("none"));
        return String.join(",", out);
    }

    /** Turns to a point. */
    public void aim(final double x, final double y, final double z) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(x, y, z));
    }

    /** Presses a face's key (1 to 4) as a client would, looking where it looks: the last answer's name, "none" for silence. */
    public String press(final int face) {
        sent(Messages.CastAnswer.class);
        Cantrip.casting().request(player, new Messages.CastRequest(++presses, face - 1, InteractionHand.MAIN_HAND, false, player.getYRot(), player.getXRot()));
        final List<Messages.CastAnswer> a = sent(Messages.CastAnswer.class);
        return a.isEmpty() ? "none" : a.get(a.size() - 1).answer().name();
    }

    private int presses;

    public void leave() {
        if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) player.server.getPlayerList().remove(player);
    }

    public void tick() {
        if (!player.isRemoved()) player.doTick();
    }

    /** What it has been sent of one kind of Cantrip's messages since last asked; everything else is let go. */
    <T extends CustomPacketPayload> List<T> sent(final Class<T> kind) {
        final List<T> out = new ArrayList<>();
        for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) {
            if (m instanceof ClientboundCustomPayloadPacket c && kind.isInstance(c.payload())) out.add(kind.cast(c.payload()));
        }
        return out;
    }

    /** Every packet since last asked, for counting. */
    List<Object> all() {
        final List<Object> out = new ArrayList<>();
        for (Object m = channel.readOutbound(); m != null; m = channel.readOutbound()) out.add(m);
        return out;
    }
}
