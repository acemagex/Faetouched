package net.faetouched.fixes.mixin.alexscaves;

import java.util.Map;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fix {@code alexscaves_closed_worlds}: the running sounds of creatures (by number) and of blocks. */
@Mixin(targets = "com.github.alexmodguy.alexscaves.client.ClientProxy", remap = false)
public interface SoundTablesAccess {

    @Accessor("ENTITY_SOUND_INSTANCE_MAP")
    static Int2ObjectMap<?> faetouched_fixes$ofCreatures() {
        throw new AssertionError();
    }

    @Accessor("BLOCK_ENTITY_SOUND_INSTANCE_MAP")
    static Map<?, ?> faetouched_fixes$ofBlocks() {
        throw new AssertionError();
    }
}
