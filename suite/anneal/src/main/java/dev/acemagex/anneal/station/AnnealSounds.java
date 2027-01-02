package dev.acemagex.anneal.station;

import dev.acemagex.anneal.Anneal;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Anneal's sounds: each names its own event, and {@code sounds.json} points every one at a sound of the game's for now. */
public final class AnnealSounds {

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Anneal.MOD_ID);

    /** A blow that shapes: rings, higher the hotter the piece. */
    public static final Supplier<SoundEvent> STRIKE_HOT = sound("strike_hot");
    /** A blow too cold: dull, and the piece cracks. */
    public static final Supplier<SoundEvent> STRIKE_COLD = sound("strike_cold");
    /** The piece burns. */
    public static final Supplier<SoundEvent> SPARKS = sound("sparks");
    public static final Supplier<SoundEvent> BELLOWS = sound("bellows");
    /** The piece turned from one colour to the next: higher for a hotter one. */
    public static final Supplier<SoundEvent> COLOUR = sound("colour");
    /** A piece was lost. */
    public static final Supplier<SoundEvent> RUINED = sound("ruined");
    /** A piece was laid down. */
    public static final Supplier<SoundEvent> LAID = sound("laid");
    /** Fuel was laid into a fire, or taken out. */
    public static final Supplier<SoundEvent> FUEL = sound("fuel");
    /** A pattern was stood at an anvil, or taken away. */
    public static final Supplier<SoundEvent> PATTERN = sound("pattern");
    /** The last blow it needed. */
    public static final Supplier<SoundEvent> FINISHED = sound("finished");

    /** A plate: a blow on its mark, one beside it, a mark done, and the last of them. */
    public static final Supplier<SoundEvent> SHEET_HIT = sound("sheet_hit");
    public static final Supplier<SoundEvent> SHEET_DENT = sound("sheet_dent");
    public static final Supplier<SoundEvent> MARK_DONE = sound("mark_done");
    public static final Supplier<SoundEvent> PLATE_DONE = sound("plate_done");

    /** A plunge into water, and into oil; a bath file names its own. */
    public static final Supplier<SoundEvent> QUENCH_WATER = sound("quench_water");
    public static final Supplier<SoundEvent> QUENCH_OIL = sound("quench_oil");

    /** The bloomery: a roar while metal forms, a rumble as a layer sinks, a ring when all are done, and the light put to it. */
    public static final Supplier<SoundEvent> BLOOMERY_FORMS = sound("bloomery_forms");
    public static final Supplier<SoundEvent> BLOOMERY_SINKS = sound("bloomery_sinks");
    public static final Supplier<SoundEvent> BLOOMERY_READY = sound("bloomery_ready");
    public static final Supplier<SoundEvent> BLOOMERY_LIT = sound("bloomery_lit");

    private AnnealSounds() {
    }

    private static Supplier<SoundEvent> sound(final String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, name)));
    }

    public static void register(final IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    /** At a station, heard by everyone near (server). */
    public static void play(final Level level, final BlockPos pos, final Supplier<SoundEvent> sound, final float volume, final float pitch) {
        level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, volume, pitch);
    }
}
