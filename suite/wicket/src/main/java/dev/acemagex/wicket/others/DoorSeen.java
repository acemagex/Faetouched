package dev.acemagex.wicket.others;

import dev.acemagex.wicket.Wicket;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What happens to somebody else's door, for one player near it. Whose it is isn't said.
 *
 * @param door the same for as long as it stands
 * @param sill the middle of its threshold
 * @param yaw  the way one looks who comes out of it
 */
public record DoorSeen(int door, Turn turn, ResourceKey<Level> land, Vec3 sill, float yaw) implements CustomPacketPayload {

    public static final Type<DoorSeen> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "door_seen"));

    static final StreamCodec<RegistryFriendlyByteBuf, DoorSeen> CODEC = StreamCodec.of((b, m) -> {
        b.writeVarInt(m.door());
        b.writeEnum(m.turn());
        b.writeResourceKey(m.land());
        b.writeVec3(m.sill());
        b.writeFloat(m.yaw());
    }, b -> new DoorSeen(b.readVarInt(), b.readEnum(Turn.class), b.readResourceKey(Registries.DIMENSION), b.readVec3(), b.readFloat()));

    @Override
    public Type<DoorSeen> type() {
        return TYPE;
    }
}
