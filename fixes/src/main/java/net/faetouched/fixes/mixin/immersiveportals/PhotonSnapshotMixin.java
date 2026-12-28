package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.photon.client.gameobject.emitter.renderpipeline.OpaqueDepthCapture;
import net.faetouched.fixes.fix.immersiveportals.PhotonWorlds;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photon keeps one depth snapshot, and a view through a portal takes its own over it: this notes whose it is. */
@Mixin(value = OpaqueDepthCapture.class, remap = false)
public abstract class PhotonSnapshotMixin {

    @Inject(method = "capture", at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
            target = "Lcom/lowdragmc/photon/client/gameobject/emitter/renderpipeline/OpaqueDepthCapture;capturedFrame:J"))
    private static void faetouched_fixes$whoseSnapshot(CallbackInfo ci) {
        PhotonWorlds.snapshotTaken();
    }
}
