package lobbydoor.mixin;

import lobbydoor.Sessions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Late, so that a task is tagged round whatever another mod makes of it. */
@Mixin(value = Minecraft.class, priority = 2000)
public abstract class MinecraftMixin {
    @Inject(method = "wrapRunnable(Ljava/lang/Runnable;)Ljava/lang/Runnable;", at = @At("RETURN"), cancellable = true)
    private void lobbydoor$tag(Runnable r, CallbackInfoReturnable<Runnable> ci) { ci.setReturnValue(Sessions.tag(ci.getReturnValue())); }

    @Inject(method = "setLevel", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$level(ClientLevel l, ReceivingLevelScreen.Reason why, CallbackInfo ci) { if (Sessions.setLevel(l)) ci.cancel(); }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$screen(Screen s, CallbackInfo ci) { if (Sessions.setScreen(s)) ci.cancel(); }

    @Inject(method = "getSingleplayerServer", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$server(CallbackInfoReturnable<IntegratedServer> ci) { if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenServer()); }

    @Inject(method = "isLocalServer", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$local(CallbackInfoReturnable<Boolean> ci) { if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenLocal()); }

    @Inject(method = "hasSingleplayerServer", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$has(CallbackInfoReturnable<Boolean> ci) { if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenLocal() && Sessions.seenServer() != null); }

    @Inject(method = "getConnection", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$connection(CallbackInfoReturnable<ClientPacketListener> ci) { if (Sessions.askedFromElsewhere()) ci.setReturnValue(Sessions.seenConnection()); }
}
