package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Beside;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Whoever comes into a server has the game write the list of servers anew, with what that server says of itself. The castle stands on no
 * list, so nothing changes in it. But for a moment the file isn't there, and the wheel reads it just then: it found no server at all, and
 * somebody who added one in that moment would have lost the others.
 */
@Mixin(ServerList.class)
public abstract class ServerListMixin {

    @Inject(method = "saveSingleServer", at = @At("HEAD"), cancellable = true)
    private static void wicket$notTheCastle(final ServerData d, final CallbackInfo ci) {
        if (Beside.isTheCastle(d)) ci.cancel();
    }
}
