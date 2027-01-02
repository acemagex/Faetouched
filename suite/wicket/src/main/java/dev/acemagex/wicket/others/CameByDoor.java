package dev.acemagex.wicket.others;

import dev.acemagex.wicket.Wicket;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A player has come to a server out of their castle. It carries nothing: where they stand and how they look the server knows itself. */
public record CameByDoor() implements CustomPacketPayload {

    public static final Type<CameByDoor> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "came_by_door"));

    static final StreamCodec<RegistryFriendlyByteBuf, CameByDoor> CODEC = StreamCodec.unit(new CameByDoor());

    @Override
    public Type<CameByDoor> type() {
        return TYPE;
    }
}
