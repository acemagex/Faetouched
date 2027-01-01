package dev.acemagex.wicket.client.doorway.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the pointer is, for a map in the room that asks for it while it draws itself. It is put back at once. */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Accessor("xpos")
    void wicket$x(double x);

    @Accessor("ypos")
    void wicket$y(double y);
}
