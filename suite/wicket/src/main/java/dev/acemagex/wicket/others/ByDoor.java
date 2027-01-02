package dev.acemagex.wicket.others;

import dev.acemagex.wicket.Wicket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A server asks whoever is about to join it whether they come out of their castle. Asked before, so that nobody sees them without their door. */
public record ByDoor() implements CustomPacketPayload {

    public static final Type<ByDoor> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "by_door"));

    static final StreamCodec<FriendlyByteBuf, ByDoor> CODEC = StreamCodec.unit(new ByDoor());

    @Override
    public Type<ByDoor> type() {
        return TYPE;
    }
}
