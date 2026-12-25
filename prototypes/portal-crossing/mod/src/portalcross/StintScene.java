package portalcross;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.stint.net.Sender;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A player crosses beside a running stint. After each move the server's list of who holds the record must agree with
 * what the client has; a change made while somebody else holds it too must reach the player, and so must its end.
 */
final class StintScene {

    private static final UUID OTHER = new UUID(7, 7);
    private static volatile TargetIdentity stint;

    private StintScene() {
    }

    static void add(final PortalCross t) {
        t.needPortal();
        t.command("gamemode survival @s"); // Heddle refuses a creative player a session
        t.ticks(10);
        final BlockPos pos = new BlockPos(3, 100, 2);
        play(t, "blocks", level -> {
            level.setBlockAndUpdate(pos, Blocks.CUT_SANDSTONE.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.CUT_SANDSTONE.defaultBlockState());
            return StintApi.stints().begin(PortalCross.player(), ResourceLocation.fromNamespaceAndPath("portalcross", "slab"),
                    new Touched.Block(pos, Direction.WEST, Vec3.atCenterOf(pos)));
        }, "3 100 2");
        play(t, "entity", level -> {
            final ArmorStand stand = new ArmorStand(level, -2.5, 100, 2.5);
            stand.addTag("portalcross");
            level.addFreshEntity(stand);
            return StintApi.stints().begin(PortalCross.player(), ResourceLocation.fromNamespaceAndPath("portalcross", "stand"), new Touched.OfEntity(stand));
        }, "entity @e[type=minecraft:armor_stand,tag=portalcross,limit=1]");
    }

    private static void play(final PortalCross t, final String kind, final Function<ServerLevel, StintStart> begin, final String where) {
        t.home();
        t.server(() -> {
            final StintStart s = begin.apply(PortalCross.server().overworld());
            if (!(s instanceof StintStart.Begun b)) throw new IllegalStateException(kind + ": begin answered " + s);
            stint = b.record().identity();
        });
        t.ticks(20);
        tell(t, kind + " begun");
        t.walk(0, 60);
        tell(t, kind + " crossed");
        t.walk(180, 60);
        tell(t, kind + " back");
        t.command("execute in minecraft:the_nether run tp @s 0.5 100 8.5 180 0");
        t.ticks(100);
        tell(t, kind + " ordinary change");
        t.home();
        tell(t, kind + " home");
        t.walk(0, 60);
        t.server(() -> held().computeIfAbsent(OTHER, u -> new HashMap<>()).put(stint.asKey(), 1));
        t.command("execute in minecraft:overworld run stint reset " + where);
        t.ticks(20);
        tell(t, kind + " changed");
        t.server(() -> held().remove(OTHER));
        t.command("execute in minecraft:overworld run stint prune " + where);
        t.ticks(20);
        tell(t, kind + " ended");
    }

    /** "holds": the server's count of the record's chunks for this player; "client": what the client has of it. */
    private static void tell(final PortalCross t, final String name) {
        t.client(() -> {
            final Optional<ClientRecord> r = StintClientApi.records().get(stint);
            final JsonObject o = new JsonObject();
            o.addProperty("stint", name);
            o.addProperty("client", r.map(x -> x.released() ? "released" : "running").orElse("none"));
            o.addProperty("clientIn", PortalCross.name(net.minecraft.client.Minecraft.getInstance().level));
            PortalCross.server().execute(() -> {
                final Optional<RecordView> v = StintApi.records(PortalCross.server()).byKey(stint.asKey());
                o.addProperty("server", v.map(x -> x.released() ? "released" : "running").orElse("none"));
                o.addProperty("holds", held().getOrDefault(PortalCross.player().getUUID(), Map.of()).getOrDefault(stint.asKey(), 0));
                o.addProperty("serverIn", PortalCross.name(PortalCross.player().level()));
                PortalCross.line(o);
            });
        });
        t.ticks(10);
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Map<String, Integer>> held() {
        try {
            final Field f = Sender.class.getDeclaredField("held");
            f.setAccessible(true);
            return (Map<UUID, Map<String, Integer>>) f.get(Stint.senderForTest());
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException("Stint's Sender keeps its holders another way now", e);
        }
    }
}
