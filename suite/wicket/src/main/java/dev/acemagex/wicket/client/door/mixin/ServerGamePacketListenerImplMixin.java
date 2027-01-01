package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Watch;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A server moves each player as it does any creature, and then puts them back to where their own game says they are. Whoever waits behind the door has no game that says so. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayer player;
    @Shadow
    private double firstGoodX;
    @Shadow
    private double firstGoodY;
    @Shadow
    private double firstGoodZ;

    @Shadow
    public abstract void resetPosition();

    /** Right after their tick and not at the call that puts them back: the numbers of that one are read before it. */
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V", shift = At.Shift.AFTER))
    private void wicket$carried(final CallbackInfo ci) {
        if (Watch.isCarried(player, firstGoodX, firstGoodY, firstGoodZ)) resetPosition();
    }
}
