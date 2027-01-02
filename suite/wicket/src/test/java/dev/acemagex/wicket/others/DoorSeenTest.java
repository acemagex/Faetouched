package dev.acemagex.wicket.others;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.Test;

class DoorSeenTest {

    @Test
    void whatIsSentIsWhatIsHeard() {
        final RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        for (final Turn t : Turn.values()) {
            final DoorSeen m = new DoorSeen(300, t, ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("some:land")), new Vec3(-1.5, 64.0625, 3e6), -137.5F);
            DoorSeen.CODEC.encode(b, m);
            assertEquals(m, DoorSeen.CODEC.decode(b));
            assertEquals(0, b.readableBytes());
        }
    }

    @Test
    void whoIsAskedSaysYesOrNoAndNothingElse() {
        final RegistryFriendlyByteBuf b = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        for (final boolean yes : new boolean[] {true, false}) {
            CameByDoor.CODEC.encode(b, new CameByDoor(yes));
            assertEquals(1, b.readableBytes());
            assertEquals(new CameByDoor(yes), CameByDoor.CODEC.decode(b));
        }
    }
}
