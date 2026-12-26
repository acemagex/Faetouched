package dev.acemagex.pollard.item;

import dev.acemagex.pollard.Pollard;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Pollard's sounds: each names its own event, and {@code sounds.json} points every one at a sound of the game's for now. */
public final class PollardSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Pollard.MOD_ID);

    /** The axe in the notch. */
    public static final Supplier<SoundEvent> CHOP = sound("chop");
    /** The saw going through the back cut. */
    public static final Supplier<SoundEvent> SAW = sound("saw");
    /** The trunk when little of the hinge is left: let go. */
    public static final Supplier<SoundEvent> CREAK = sound("creak");
    /** A wedge that is set or struck, higher the tighter it sits. */
    public static final Supplier<SoundEvent> WEDGE = sound("wedge");

    /** A log lifted, or put down. */
    public static final Supplier<SoundEvent> HEAVE = sound("heave");
    /** The far end of a log that is pulled along. */
    public static final Supplier<SoundEvent> DRAG = sound("drag");

    private PollardSounds() {
    }

    private static Supplier<SoundEvent> sound(final String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Pollard.MOD_ID, name)));
    }

    public static void register(final IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
