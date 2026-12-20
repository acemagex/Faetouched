package net.faetouched.fixes.mixin.zombieawareness;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.zombieawareness.PersistentDataLock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code zombieawareness_data_lock}: {@code ZombieAwareness.getPersistentData} and
 * {@code setPersistentData} read and write a static {@code HashMap} with no lock, so a mob saved on a
 * world-generation thread could get null back and fail its chunk (see {@link PersistentDataLock}). Both
 * methods now run under one lock; what they do is unchanged. The target is named as a string, so Zombie
 * Awareness isn't needed at compile time.
 */
@Mixin(targets = "com.corosus.zombieawareness.ZombieAwareness", remap = false)
public abstract class PersistentDataLockMixin {

    @WrapMethod(method = "getPersistentData(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/nbt/CompoundTag;")
    private CompoundTag faetouched_fixes$getLocked(Entity entity, Operation<CompoundTag> original) {
        return PersistentDataLock.locked(() -> original.call(entity));
    }

    @WrapMethod(method = "setPersistentData(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;")
    private CompoundTag faetouched_fixes$setLocked(Entity entity, CompoundTag data, Operation<CompoundTag> original) {
        return PersistentDataLock.locked(() -> original.call(entity, data));
    }
}
