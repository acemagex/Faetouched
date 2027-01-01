package net.faetouched.fixes.mixin.lithostitched;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.worldgen.lithostitched.impl.LithostitchedInternalHooks;
import net.faetouched.fixes.fix.lithostitched.StandInSeed;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_own_land}: a stand-in leaves the seed of the running world alone. */
@Mixin(value = LithostitchedInternalHooks.class, remap = false)
public abstract class WorldSeedMixin {

    @WrapWithCondition(method = "applyModifiersAndInjections", at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
            target = "Ldev/worldgen/lithostitched/impl/LithostitchedInternalHooks;WORLD_SEED:J"))
    private static boolean faetouched_fixes$onlyForAWorld(long seed) {
        return StandInSeed.current() == null;
    }
}
