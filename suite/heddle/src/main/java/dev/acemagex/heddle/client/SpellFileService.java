package dev.acemagex.heddle.client;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.client.SpellFiles;
import dev.acemagex.heddle.client.effect.SpellEffects;
import dev.acemagex.heddle.effect.SpellFile;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** What the player of spell files tells an editor of them. Internal. */
record SpellFileService(SpellEffects spells, Supplier<List<Path>> liveFolders, Runnable live) implements SpellFiles {

    @Override
    public DataResult<CompoundTag> parse(final String text) {
        return SpellFile.parse(text);
    }

    @Override
    public Optional<String> refusal(final CompoundTag project) {
        return spells.refusal(project);
    }

    @Override
    public Optional<String> unread(final CompoundTag project) {
        return spells.unread(project);
    }

    @Override
    public int colour(final Tag tag, final int gem, final int wood) {
        return spells.colour(tag, gem, wood);
    }

    @Override
    public List<Path> folders() {
        return liveFolders.get();
    }

    @Override
    public void readLive() {
        live.run();
    }
}
