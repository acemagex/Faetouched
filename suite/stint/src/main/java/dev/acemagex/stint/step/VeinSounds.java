package dev.acemagex.stint.step;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The sounds a vein worked by ear answers with (0.15.0), each its own event so it has its own subtitle; the game's own sounds stand in. */
public final class VeinSounds {

    private VeinSounds() {
    }

    public static final ResourceLocation RING = id("vein.ring");
    public static final ResourceLocation DULL = id("vein.dull");
    public static final ResourceLocation HOLLOW = id("vein.hollow");
    public static final ResourceLocation WEDGE = id("vein.wedge");
    public static final ResourceLocation STRAIN = id("vein.strain");

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("stint", path);
    }

    public static void register(final IEventBus modBus) {
        final DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, "stint");
        for (final ResourceLocation s : List.of(RING, DULL, HOLLOW, WEDGE, STRAIN)) sounds.register(s.getPath(), () -> SoundEvent.createVariableRangeEvent(s));
        sounds.register(modBus);
    }
}
