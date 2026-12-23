package dev.acemagex.haftandhelm.mend;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The tools one player has lying on benches. They are in that player's own save, beside the inventory, from the tick they leave
 * the hand to the tick they are back in it. So a tool is always in exactly one of the two, wherever a crash cuts a save off,
 * and a bench only shows it.
 */
public final class LaidTools {

    private static final Logger LOG = LogUtils.getLogger();

    /** A place in no world: a bench is never there, so what lies there is brought back. */
    private static final int NOWHERE = -100_000;

    /**
     * Each tool by itself: one that cannot be read takes no other with it, and stays in the file as it is until it can. (One
     * that the game reads without a component of it is had without, as in a pack.) One that cannot be written is never laid down ({@link #canKeep}).
     */
    public static final IAttachmentSerializer<ListTag, LaidTools> SAVED = new IAttachmentSerializer<>() {
        @Override
        public LaidTools read(final IAttachmentHolder holder, final ListTag tag, final HolderLookup.Provider registries) {
            final LaidTools out = new LaidTools();
            for (final Tag each : tag) {
                if (!(each instanceof CompoundTag one)) continue;
                final ItemStack tool = readTool(one.getCompound("tool"), registries);
                if (tool.isEmpty()) {
                    LOG.error("A tool lying on a bench cannot be read, so it is left in the file as it is: {}", one);
                    out.unread.add(one);
                    continue;
                }
                final GlobalPos at = GlobalPos.CODEC.parse(NbtOps.INSTANCE, one.getCompound("at"))
                        .resultOrPartial(why -> LOG.error("Where {} lay cannot be read, so it goes back to its owner: {}", tool, why))
                        .orElseGet(out::nowhere);
                out.lying.put(out.lying.containsKey(at) ? out.nowhere() : at, tool);
            }
            return out;
        }

        @Override
        @Nullable
        public ListTag write(final LaidTools tools, final HolderLookup.Provider registries) {
            if (tools.isEmpty()) return null;
            final ListTag out = new ListTag();
            tools.lying.forEach((at, tool) -> {
                final CompoundTag one = new CompoundTag();
                one.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, at).getOrThrow());
                writeTool(tool, registries).ifPresentOrElse(t -> {
                    one.put("tool", t);
                    out.add(one);
                }, () -> LOG.error("The tool lying at {} cannot be written, so it is not saved: {}", at, tool));
            });
            out.addAll(tools.unread);
            return out;
        }
    };

    private final Map<GlobalPos, ItemStack> lying = new LinkedHashMap<>();
    /** What the file holds and the game cannot read now: another mod's component gone wrong, or a mod that is away. */
    private final List<CompoundTag> unread = new ArrayList<>();

    /** Whether the game can write this tool. One with a component that it cannot would be gone from the file it is laid in. */
    static boolean canKeep(final ItemStack tool, final HolderLookup.Provider registries) {
        return writeTool(tool, registries).isPresent();
    }

    /** Nothing when it cannot: a component may throw as well as refuse. */
    private static Optional<Tag> writeTool(final ItemStack tool, final HolderLookup.Provider registries) {
        try {
            return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), tool).result();
        } catch (final RuntimeException threw) {
            return Optional.empty();
        }
    }

    /** Empty when it cannot, likewise. */
    private static ItemStack readTool(final CompoundTag tool, final HolderLookup.Provider registries) {
        try {
            return ItemStack.parseOptional(registries, tool);
        } catch (final RuntimeException threw) {
            return ItemStack.EMPTY;
        }
    }

    /** A free place that no bench is at. */
    private GlobalPos nowhere() {
        int n = 0;
        while (lying.containsKey(GlobalPos.of(Level.OVERWORLD, new BlockPos(n, NOWHERE, 0)))) n++;
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(n, NOWHERE, 0));
    }

    boolean isEmpty() {
        return lying.isEmpty() && unread.isEmpty();
    }

    /** Where they lie, as it is now. */
    List<GlobalPos> places() {
        return List.copyOf(lying.keySet());
    }

    /** The tool itself, not a copy; empty when none lies there. */
    ItemStack at(final GlobalPos at) {
        return lying.getOrDefault(at, ItemStack.EMPTY);
    }

    void lay(final GlobalPos at, final ItemStack tool) {
        lying.put(at, tool);
    }

    ItemStack take(final GlobalPos at) {
        final ItemStack tool = lying.remove(at);
        return tool == null ? ItemStack.EMPTY : tool;
    }
}
