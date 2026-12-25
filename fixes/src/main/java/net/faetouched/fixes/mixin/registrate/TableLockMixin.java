package net.faetouched.fixes.mixin.registrate;

import java.util.Collection;
import java.util.function.Consumer;

import com.google.common.collect.Multimap;
import com.google.common.collect.Table;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tterrag.registrate.AbstractRegistrate;
import com.tterrag.registrate.util.nullness.NonNullConsumer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code registrate_table_lock}: a registrate's tables are plain maps, yet two mods constructed at once can fill
 * those of one registrate, as Create Deco does by loading Create's {@code AllItems}. An entry whose write is lost is
 * never registered. Every way into the tables it registers from now holds one lock while mods are constructed.
 *
 * <p>Guava's synchronized wrappers would not do: their {@code forEach} runs the callbacks of other mods under the
 * lock. Here nothing but the maps' own reads and writes happens inside it. The event handlers that run callbacks
 * ({@code onRegister}, {@code onRegisterLate}, {@code onBuildCreativeModeTabContents}) are left alone: they come after
 * every mod is constructed. {@code TableUsersTest} knows every method that uses a table.
 */
@Mixin(value = AbstractRegistrate.class, remap = false)
public abstract class TableLockMixin {

    /** The table is also the lock: no other class can reach it. */
    @Shadow
    @Final
    private Table<?, ?, ?> registrations;

    @Shadow
    @Final
    private Multimap<Pair<String, ResourceKey<? extends Registry<?>>>, NonNullConsumer<?>> registerCallbacks;

    @WrapOperation(method = "getRegistrationUnchecked", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Table;get(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object faetouched_fixes$lockedGet(Table<?, ?, ?> table, Object type, Object name, Operation<Object> original) {
        synchronized (this.registrations) {
            return original.call(table, type, name);
        }
    }

    /**
     * A callback that another thread left for this entry since {@code accept} last looked is handed over here, or
     * nobody would ever run it.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Table;put(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object faetouched_fixes$lockedPut(Table<?, ?, ?> table, Object type, Object name, Object registration,
            Operation<Object> original) {
        synchronized (this.registrations) {
            Object before = original.call(table, type, name, registration);
            for (NonNullConsumer<?> callback : this.registerCallbacks.removeAll(Pair.of(name, type))) {
                ((AbstractRegistrate) (Object) this).addRegisterCallback((String) name, (ResourceKey) type, callback);
            }
            return before;
        }
    }

    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Multimap;removeAll(Ljava/lang/Object;)Ljava/util/Collection;"))
    private Collection<?> faetouched_fixes$lockedTake(Multimap<?, ?> callbacks, Object entry,
            Operation<Collection<?>> original) {
        synchronized (this.registrations) {
            return original.call(callbacks, entry);
        }
    }

    @WrapMethod(method = "getAll")
    private Collection<?> faetouched_fixes$lockedList(ResourceKey<?> type, Operation<Collection<?>> original) {
        synchronized (this.registrations) {
            return original.call(type);
        }
    }

    /** Looks for the entry, then leaves the callback with it or for it: one step, or the entry can arrive in between. */
    @WrapMethod(method = "addRegisterCallback(Ljava/lang/String;Lnet/minecraft/resources/ResourceKey;Lcom/tterrag/registrate/util/nullness/NonNullConsumer;)Lcom/tterrag/registrate/AbstractRegistrate;")
    private AbstractRegistrate<?> faetouched_fixes$lockedCallback(String name, ResourceKey<?> type,
            NonNullConsumer<?> callback, Operation<AbstractRegistrate<?>> original) {
        synchronized (this.registrations) {
            return original.call(name, type, callback);
        }
    }

    @WrapMethod(method = "addRegisterCallback(Lnet/minecraft/resources/ResourceKey;Ljava/lang/Runnable;)Lcom/tterrag/registrate/AbstractRegistrate;")
    private AbstractRegistrate<?> faetouched_fixes$lockedAfterwards(ResourceKey<?> type, Runnable callback,
            Operation<AbstractRegistrate<?>> original) {
        synchronized (this.registrations) {
            return original.call(type, callback);
        }
    }

    @WrapMethod(method = "modifyCreativeModeTab")
    private AbstractRegistrate<?> faetouched_fixes$lockedTab(ResourceKey<?> tab, Consumer<?> modifier,
            Operation<AbstractRegistrate<?>> original) {
        synchronized (this.registrations) {
            return original.call(tab, modifier);
        }
    }
}
