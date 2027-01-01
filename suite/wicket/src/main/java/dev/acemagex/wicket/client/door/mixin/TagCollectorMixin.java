package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.client.multiplayer.TagCollector;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A server on another computer tells the game its tags, and the game puts them to its own blocks and items, which a world of one's own
 * shares. So with such a world open the castle's go only to the castle's own registries, as if it were the same program.
 */
@Mixin(TagCollector.class)
public abstract class TagCollectorMixin {

    @ModifyVariable(method = "updateTags", at = @At("HEAD"), argsOnly = true)
    private boolean wicket$itsOwnOnly(final boolean sameProgram) {
        return sameProgram || Sessions.sparesTheWorld();
    }

    @Redirect(method = "updateTags", at = @At(value = "INVOKE", target = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;"))
    private Event wicket$untold(final IEventBus bus, final Event e) {
        return Sessions.sparesTheWorld() ? e : bus.post(e);
    }
}
