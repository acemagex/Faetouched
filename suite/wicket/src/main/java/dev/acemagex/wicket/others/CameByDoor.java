package dev.acemagex.wicket.others;

import dev.acemagex.wicket.Wicket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The answer to {@link ByDoor}, and no more than that: where they stand and how they look the server knows itself. */
public record CameByDoor(boolean yes) implements CustomPacketPayload {

    public static final Type<CameByDoor> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "came_by_door"));

    static final StreamCodec<FriendlyByteBuf, CameByDoor> CODEC = ByteBufCodecs.BOOL.<FriendlyByteBuf>cast().map(CameByDoor::new, CameByDoor::yes);

    @Override
    public Type<CameByDoor> type() {
        return TYPE;
    }
}
