package dev.acemagex.haftandhelm.form;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** The running world's {@link Forms}: their files in {@code data/haftandhelm/forms/}, and its players as those who lay and take. */
public final class WorldForms {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String TEMP = ".neoforge-tmp";

    private final Supplier<AttachmentType<Long>> moves;
    @Nullable
    private Forms open;

    /** {@code moves}: how often a player has laid and taken, kept in their own save beside the pack. */
    public WorldForms(final Supplier<AttachmentType<Long>> moves) {
        this.moves = moves;
    }

    public void starts(final ServerAboutToStartEvent e) {
        open = read(e.getServer());
    }

    public void saves(final LevelEvent.Save e) {
        if (open != null && e.getLevel() instanceof Level level && level.dimension() == Level.OVERWORLD) open.save();
    }

    public void stopped(final ServerStoppedEvent e) {
        open = null;
    }

    public Forms forms() {
        if (open == null) throw new IllegalStateException("no world is open");
        return open;
    }

    /** As the world opens; a row asks again for what a restart would find. */
    public Forms read(final MinecraftServer server) {
        return new Forms(new OnDisk(server), server.registryAccess());
    }

    /** One of what this hand holds, at a free place of a form. */
    public boolean lay(final ServerPlayer player, final GlobalPos form, final String place, final InteractionHand hand) {
        final ItemStack held = player.getItemInHand(hand);
        return forms().lay(mover(player), form, place, held.copyWithCount(1), () -> held.shrink(1), () -> held.grow(1));
    }

    /** Into a free slot of whoever takes it. A slot of its own, since the game's own way of adding lets a full creative pack swallow it. */
    public boolean take(final ServerPlayer player, final GlobalPos form, final String place) {
        final int slot = player.getInventory().getFreeSlot();
        return slot >= 0 && forms().take(mover(player), form, place, piece -> player.getInventory().setItem(slot, piece));
    }

    private Forms.Mover mover(final ServerPlayer player) {
        return new Forms.Mover() {
            @Override
            public UUID id() {
                return player.getUUID();
            }

            @Override
            public long moves() {
                return player.getData(moves);
            }

            @Override
            public void moves(final long count) {
                player.setData(moves, count);
            }

            /**
             * Their file, and in a world of one's own the world's file too: the game reads its owner from that one. Read again,
             * since the game says nothing when it could not write.
             */
            @Override
            public boolean save() {
                final MinecraftServer server = player.server;
                server.playerDataStorage.save(player);
                final OptionalLong saved;
                if (server.isSingleplayerOwner(player.getGameProfile())) {
                    server.storageSource.saveDataTag(server.registryAccess(), server.getWorldData(), player.saveWithoutId(new CompoundTag()));
                    saved = WorldForms.read(server.getWorldPath(LevelResource.LEVEL_DATA_FILE)).map(w -> count(w.getCompound("Data").getCompound("Player"))).orElse(OptionalLong.empty());
                } else saved = inFile(server, player.getUUID());
                return saved.isPresent() && saved.getAsLong() == moves();
            }
        };
    }

    /** What a player's file says: the one before it when the newest is gone or broken, as the game reads them. */
    private OptionalLong inFile(final MinecraftServer server, final UUID player) {
        final Path files = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        return read(files.resolve(player + ".dat")).or(() -> read(files.resolve(player + ".dat_old"))).map(this::count).orElse(OptionalLong.empty());
    }

    private OptionalLong count(final CompoundTag save) {
        final ResourceLocation key = NeoForgeRegistries.ATTACHMENT_TYPES.getKey(moves.get());
        return OptionalLong.of(save.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getLong(String.valueOf(key)));
    }

    private static Optional<CompoundTag> read(final Path file) {
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            return Optional.of(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        } catch (final IOException | RuntimeException cannot) {
            LOG.error("{} cannot be read: {}", file, cannot.toString());
            return Optional.empty();
        }
    }

    /** {@code <namespace>/<dimension>/<x>.<y>.<z>.dat}: the name says where, so that a file that cannot be read still does. */
    private final class OnDisk implements Forms.Disk {
        private final MinecraftServer server;
        private final Path root;

        OnDisk(final MinecraftServer server) {
            this.server = server;
            this.root = server.getWorldPath(LevelResource.ROOT).resolve("data/haftandhelm/forms").normalize();
        }

        @Override
        public Map<GlobalPos, Optional<CompoundTag>> all() {
            final Map<GlobalPos, Optional<CompoundTag>> out = new HashMap<>();
            if (!Files.isDirectory(root)) return out;
            final List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(Files::isRegularFile).toList();
            } catch (final IOException cannot) {
                throw new UncheckedIOException("the forms' files cannot be listed", cannot);
            }
            for (final Path file : files) {
                try {
                    if (file.toString().endsWith(TEMP)) Files.delete(file);                // a crash cut its writing off; the one before it stands
                    else at(file).ifPresentOrElse(at -> out.put(at, WorldForms.read(file)), () -> LOG.warn("{} is no form's file", file));
                } catch (final IOException cannot) {
                    LOG.warn("{} is left over and could not be deleted: {}", file, cannot.toString());
                }
            }
            return out;
        }

        private Optional<GlobalPos> at(final Path file) {
            final Path path = root.relativize(file);
            final String[] name = path.getFileName().toString().split("\\.");
            if (path.getNameCount() < 3 || name.length != 4 || !name[3].equals("dat")) return Optional.empty();
            final ResourceLocation level = ResourceLocation.tryBuild(path.getName(0).toString(), path.subpath(1, path.getNameCount() - 1).toString().replace('\\', '/'));
            try {
                return Optional.ofNullable(level).map(l -> ResourceKey.create(Registries.DIMENSION, l))
                        .map(l -> GlobalPos.of(l, new BlockPos(Integer.parseInt(name[0]), Integer.parseInt(name[1]), Integer.parseInt(name[2]))));
            } catch (final NumberFormatException no) {
                return Optional.empty();
            }
        }

        @Override
        public void write(final GlobalPos form, @Nullable final CompoundTag file) throws IOException {
            final ResourceLocation level = form.dimension().location();
            final BlockPos at = form.pos();
            final Path path = root.resolve(level.getNamespace()).resolve(level.getPath()).resolve(at.getX() + "." + at.getY() + "." + at.getZ() + ".dat");
            if (file == null) {
                Files.deleteIfExists(path);
                return;
            }
            Files.createDirectories(path.getParent());
            IOUtilities.writeNbtCompressed(file, path);
        }

        @Override
        public OptionalLong moves(final UUID player) {
            final CompoundTag owner = server.getSingleplayerProfile() == null ? null : server.getWorldData().getLoadedPlayerTag();
            if (owner != null && owner.hasUUID("UUID") && owner.getUUID("UUID").equals(player)) return count(owner);
            return inFile(server, player);
        }
    }
}
