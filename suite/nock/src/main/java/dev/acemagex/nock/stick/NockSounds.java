package dev.acemagex.nock.stick;

import dev.acemagex.nock.Nock;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Nock's sounds: each names its own event, and {@code sounds.json} points every one at a sound of the game's for now. */
public final class NockSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Nock.MOD_ID);

    /** The wood is close to its limit. */
    public static final Supplier<SoundEvent> CREAK = sound("creak");
    /** The bow broke. */
    public static final Supplier<SoundEvent> CRACK = sound("crack");
    /** A shaving came off. */
    public static final Supplier<SoundEvent> SCRAPE = sound("scrape");
    /** The string passed a notch: higher for a deeper one. */
    public static final Supplier<SoundEvent> NOTCH = sound("notch");
    /** The limbs hold a full draw. */
    public static final Supplier<SoundEvent> FULL_DRAW = sound("full_draw");
    /** A bow was laid on the stick. */
    public static final Supplier<SoundEvent> LAID = sound("laid");
    /** The loop of its string is in the notch. */
    public static final Supplier<SoundEvent> STRING_ON = sound("string_on");
    /** The loop slipped off. */
    public static final Supplier<SoundEvent> STRING_OFF = sound("string_off");
    /** The string of a longbow gave way as it shot. */
    public static final Supplier<SoundEvent> STRING_GIVES = sound("string_gives");

    /** A part of an arrow was tapped: higher when it came nearer to its line. */
    public static final Supplier<SoundEvent> ARROW_TAP = sound("arrow_tap");
    /** A part of an arrow is true. */
    public static final Supplier<SoundEvent> ARROW_SETTLES = sound("arrow_settles");
    /** An arrow broke in a wall. */
    public static final Supplier<SoundEvent> ARROW_BREAKS = sound("arrow_breaks");

    private NockSounds() {
    }

    private static Supplier<SoundEvent> sound(final String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Nock.id(name)));
    }

    public static void register(final IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** At a block, heard by everyone near (server). */
    public static void play(final Level level, final BlockPos pos, final Supplier<SoundEvent> sound, final float volume, final float pitch) {
        level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, volume, pitch);
    }
}
