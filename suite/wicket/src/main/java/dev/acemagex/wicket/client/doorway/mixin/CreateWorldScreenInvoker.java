package dev.acemagex.wicket.client.doorway.mixin;

import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's page for a new world is made and its button pressed without anybody seeing it: see {@code Making}. */
@Mixin(CreateWorldScreen.class)
public interface CreateWorldScreenInvoker {

    @Invoker("<init>")
    static CreateWorldScreen wicket$page(final Minecraft mc, @Nullable final Screen before, final WorldCreationContext data, final Optional<ResourceKey<WorldPreset>> kind, final OptionalLong seed) {
        throw new AssertionError("not applied");
    }

    @Invoker("onCreate")
    void wicket$make();
}
