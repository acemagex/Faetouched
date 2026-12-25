package dev.acemagex.heddle.scene;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.slf4j.Logger;

/**
 * A stroke held while its player crosses into another dimension (0.25.0), under the test switch:
 * {@code /heddle test row stroke-crossing}. It must end with one cancel to its handler. From the console a stand-in player
 * crosses at once, the game's own way. Run as a player ({@code execute as}), it opens a stroke for that player and waits
 * for a crossing of any kind, so a mod's own way of moving players can be tried too. It answers
 * {@code [heddle-test] stroke-crossing ok} or {@code [heddle-test] stroke-crossing FAIL <why>}.
 * {@code /heddle test row stroke-refused} (0.26.2): a stand-in lets go with a time the server refuses; the handler must hear
 * one cancel all the same.
 * {@code /heddle test row stroke-late} (0.26.3): a stroke of three seconds that the server reads in one moment, as after a
 * hitch; the handler must hear all of it. Internal: test only.
 */
public final class StrokeRows implements PickHandler {

    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("heddle", "test_stroke");
    private static final String ROW = "stroke-crossing";
    private static final String REFUSED = "stroke-refused";
    private static final String LATE = "stroke-late";
    private static final Logger LOG = LogUtils.getLogger();
    /** How long a player has to cross. */
    private static final int WAIT_TICKS = 1200;

    private final PickService picks;
    private Watch watch = new Watch();
    /** The row that runs. */
    private String row = ROW;
    /** The player the row runs for, or null when none runs. */
    private ServerPlayer player;
    private ResourceKey<Level> from;
    private int age;

    public StrokeRows(final PickService picks) {
        this.picks = picks;
    }

    /** What the handler heard of one run's stroke, and what it says of the crossing. Plain, tested without a game. */
    static final class Watch {
        private final List<PickPhase> heard = new ArrayList<>();
        /** Whether the player had crossed when the stroke ended; null while it is held. */
        private Boolean endedAcross;

        void heard(final PickPhase phase, final boolean across) {
            heard.add(phase);
            if (endedAcross == null && (phase == PickPhase.CANCEL || phase == PickPhase.RELEASE)) endedAcross = across;
        }

        boolean held() {
            return endedAcross == null && heard.contains(PickPhase.PRESS);
        }

        /** Whether there is something to judge: the stroke ended, or the player is across. At the first look, so that an end some ticks later does not pass for the crossing's; another one in the crossing's own tick still would. */
        boolean decided(final boolean across) {
            return endedAcross != null || across;
        }

        /** What is wrong, or null. */
        String wrong() {
            if (endedAcross == null) return "the stroke is still held after the crossing";
            if (!endedAcross) return "the stroke ended before the crossing: the handler heard " + heard;
            return heard.equals(List.of(PickPhase.PRESS, PickPhase.CANCEL)) ? null : "the handler heard " + heard;
        }
    }

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2))
                        .then(Commands.literal(ROW).executes(c -> run(c.getSource(), ROW)))
                        .then(Commands.literal(REFUSED).executes(c -> run(c.getSource(), REFUSED)))
                        .then(Commands.literal(LATE).executes(c -> run(c.getSource(), LATE))))));
    }

    @Override
    public void picked(final PickEvent event) {
        if (player != null && event.player().getUUID().equals(player.getUUID())) watch.heard(event.report().phase(), across());
    }

    private boolean across() {
        return !player.level().dimension().equals(from);
    }

    private int run(final CommandSourceStack source, final String asked) {
        if (player != null) {
            // no verdict: it would read as the waiting run's
            source.sendFailure(Component.literal("[heddle-test] " + ROW + " already waits for " + player.getScoreboardName() + " to cross"));
            return 0;
        }
        row = asked;
        final ServerPlayer real = source.getPlayer();
        try {
            if (asked.equals(REFUSED)) return refused(source.getServer()) ? 1 : 0;
            if (asked.equals(LATE)) return late(source.getServer()) ? 1 : 0;
            if (real == null) return standIn(source.getServer()) ? 1 : 0;
            open(real);
            if (!watch.held()) return finish("the press was refused; the handler heard " + watch.heard) ? 1 : 0;
            LOG.info("[heddle-test] {} waits for {} to cross", ROW, real.getScoreboardName());
            source.sendSuccess(() -> Component.literal("[heddle-test] Cross into another dimension within " + WAIT_TICKS / 20 + " seconds."), false);
            return 1;
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row {} threw", row, ex);
            finish("threw " + ex);
            return 0;
        }
    }

    /** Presses on the block under the player's feet, as their client would, and holds. */
    private void open(final ServerPlayer p) {
        open(p, System.nanoTime());
    }

    private void open(final ServerPlayer p, final long arrivedNanos) {
        player = p;
        from = p.level().dimension();
        age = 0;
        watch = new Watch();
        send(p, PickPhase.PRESS, 0, arrivedNanos);
    }

    /** One report of the row's stroke, on the block under the player's feet. */
    private void send(final ServerPlayer p, final PickPhase phase, final int millis, final long arrivedNanos) {
        final BlockPos floor = p.blockPosition().below();
        picks.receive(p, new PickReport(SCENE, TestScenes.atBlock(from, floor), "held", PickButton.USE, phase, 1,
                List.of(PickSample.hit(new Anchor.Face(floor, Direction.UP, 0.5F, 0.5F), Direction.UP, 0, millis))), arrivedNanos);
    }

    /** The server stood still for three seconds and reads the whole stroke at once: each report is judged by when it arrived. */
    private boolean late(final MinecraftServer server) {
        final FakePlayer p = standInAt(server, server.overworld());
        final long pressed = System.nanoTime() - 3_000_000_000L;
        open(p, pressed);
        if (!watch.held()) return finish("the press was refused; the handler heard " + watch.heard);
        send(p, PickPhase.SAMPLES, 1_500, pressed + 1_500_000_000L);
        send(p, PickPhase.RELEASE, 3_000, pressed + 3_000_000_000L);
        return finish(watch.heard.equals(List.of(PickPhase.PRESS, PickPhase.SAMPLES, PickPhase.RELEASE)) ? null : "the handler heard " + watch.heard);
    }

    /** Lets go a minute ahead of the server's count, as only a wrong clock or a modified client does: the gate refuses that report, and the stroke is over all the same. */
    private boolean refused(final MinecraftServer server) {
        final FakePlayer p = standInAt(server, server.overworld());
        open(p);
        if (!watch.held()) return finish("the press was refused; the handler heard " + watch.heard);
        send(p, PickPhase.RELEASE, 60_000, System.nanoTime());
        if (watch.held()) return finish("the stroke is still held after its release was refused");
        return finish(watch.heard.equals(List.of(PickPhase.PRESS, PickPhase.CANCEL)) ? null : "the handler heard " + watch.heard);
    }

    /** A new one each time: the game's own store of stand-ins keeps one per level, and the crossing's changes its level. */
    private static FakePlayer standInAt(final MinecraftServer server, final ServerLevel here) {
        final FakePlayer p = new FakePlayer(here, new GameProfile(new UUID(0x4845444C45L, 0x5354524F4BL), "heddle_stroke"));
        new Silent(server, p);
        p.moveTo(0.5, 100, 0.5, 0, 0);
        return p;
    }

    private boolean standIn(final MinecraftServer server) {
        final ServerLevel here = server.overworld();
        ServerLevel there = null;
        for (final ServerLevel l : server.getAllLevels()) if (there == null && l != here) there = l;
        final FakePlayer p = standInAt(server, here);
        open(p);
        if (there == null) return finish("this server has one dimension");
        if (!watch.held()) return finish("the press was refused; the handler heard " + watch.heard);
        try {
            p.changeDimension(new DimensionTransition(there, new Vec3(0.5, 100, 0.5), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
            return finish(p.level() == there ? watch.wrong() : "the stand-in did not cross");
        } finally {
            if (p.level() == there) there.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    /** Each server tick, while a player has yet to cross. */
    public void tick() {
        if (player == null) return;
        if (watch.decided(across())) finish(watch.wrong());
        else if (player.hasDisconnected() || player.isRemoved()) finish("the player left the world first");
        else if (++age > WAIT_TICKS) finish("nobody crossed");
    }

    /** ServerStoppedEvent: a run that still waits is forgotten, not carried into the next world. */
    public void forget() {
        player = null;
    }

    /** Ends the row, and its stroke if that is still held (one the player holds by now for something else is theirs). */
    private boolean finish(final String why) {
        final ServerPlayer p = player;
        final boolean held = watch.held();
        player = null;
        if (p != null && (held || p instanceof FakePlayer)) picks.endStroke(p, p instanceof FakePlayer);
        LOG.info("[heddle-test] {} {}", row, why == null ? "ok" : "FAIL " + why);
        return why == null;
    }

    /**
     * The stand-in's connection: open, with nobody at the other end. A crossing asks the connection what its client
     * understands, and a FakePlayer's own has no channel to ask. The constructor gives it to the player.
     */
    private static final class Silent extends ServerGamePacketListenerImpl {

        Silent(final MinecraftServer server, final ServerPlayer p) {
            super(server, open(), p, CommonListenerCookie.createInitial(p.getGameProfile(), false));
        }

        private static Connection open() {
            final Connection c = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(c);
            return c;
        }

        @Override
        public void send(final Packet<?> packet) { }

        @Override
        public void send(final Packet<?> packet, final PacketSendListener listener) { }
    }
}
