package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Beside;
import dev.acemagex.wicket.client.door.Leaving;
import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Late, so that a task is marked round whatever another mod makes of it. */
@Mixin(value = Minecraft.class, priority = 2000)
public abstract class MinecraftMixin {

    @Inject(method = "doWorldLoad", at = @At("HEAD"), cancellable = true)
    private void wicket$opens(final LevelStorageSource.LevelStorageAccess access, final PackRepository packs, final WorldStem stem, final boolean created, final CallbackInfo ci) {
        if (Beside.take(access, packs, stem, created)) ci.cancel();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"), cancellable = true)
    private void wicket$ends(final Screen s, final boolean transfer, final CallbackInfo ci) {
        if (Sessions.ends()) ci.cancel();
        else Leaving.begins(s);
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;)V"))
    private void wicket$letsGo(final Screen s, final boolean transfer, final CallbackInfo ci) {
        Leaving.letsGo();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("RETURN"))
    private void wicket$ended(final Screen s, final boolean transfer, final CallbackInfo ci) {
        Sessions.ended();
    }

    @Inject(method = "wrapRunnable(Ljava/lang/Runnable;)Ljava/lang/Runnable;", at = @At("RETURN"), cancellable = true)
    private void wicket$task(final Runnable r, final CallbackInfoReturnable<Runnable> ci) {
        ci.setReturnValue(Sessions.tag(ci.getReturnValue()));
    }

    @Inject(method = "setLevel", at = @At("HEAD"), cancellable = true)
    private void wicket$level(final ClientLevel l, final ReceivingLevelScreen.Reason why, final CallbackInfo ci) {
        if (Sessions.setLevel(l)) ci.cancel();
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void wicket$screen(final Screen s, final CallbackInfo ci) {
        if (Sessions.setScreen(s)) ci.cancel();
    }

    @Inject(method = "getSingleplayerServer", at = @At("HEAD"), cancellable = true)
    private void wicket$server(final CallbackInfoReturnable<IntegratedServer> ci) {
        if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenServer());
    }

    @Inject(method = "isLocalServer", at = @At("HEAD"), cancellable = true)
    private void wicket$local(final CallbackInfoReturnable<Boolean> ci) {
        if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenLocal());
    }

    @Inject(method = "hasSingleplayerServer", at = @At("HEAD"), cancellable = true)
    private void wicket$has(final CallbackInfoReturnable<Boolean> ci) {
        if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenLocal() && Sessions.seenServer() != null);
    }

    @Inject(method = "isPaused", at = @At("HEAD"), cancellable = true)
    private void wicket$rests(final CallbackInfoReturnable<Boolean> ci) {
        if (Beside.sleeps()) ci.setReturnValue(true);
    }

    @Inject(method = "getConnection", at = @At("HEAD"), cancellable = true)
    private void wicket$connection(final CallbackInfoReturnable<ClientPacketListener> ci) {
        if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenConnection());
    }
}
