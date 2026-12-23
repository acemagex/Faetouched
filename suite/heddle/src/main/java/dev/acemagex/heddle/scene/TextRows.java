package dev.acemagex.heddle.scene;

import com.google.gson.JsonElement;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

/**
 * A text's stored and sent forms on a real server (0.25.0), under the test switch: {@code /heddle test row text}. Styled
 * words need the game's registries, which plain tests don't have. It answers {@code [heddle-test] text ok} or
 * {@code [heddle-test] text FAIL <why>}. Internal: test only.
 */
public final class TextRows {

    private static final Logger LOG = LogUtils.getLogger();

    private TextRows() {
    }

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public static void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2)).then(Commands.literal("text").executes(c -> run(c.getSource().getServer().overworld()))))));
    }

    private static int run(final ServerLevel level) {
        String why;
        try {
            why = wrong(level);
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row text threw", ex);
            why = "threw " + ex;
        }
        LOG.info("[heddle-test] text {}", why == null ? "ok" : "FAIL " + why);
        return why == null ? 1 : 0;
    }

    private static Drawing.Text text(final Component... lines) {
        return new Drawing.Text("page", new Anchor.Face(new BlockPos(1, 2, 3), Direction.NORTH, 0.5F, 0.25F), PropPose.DEFAULT.withOffset(new Vec3(0, 0.5, 0)), List.of(lines),
                1.5F, 0.25F, true, 0xF0FFFFFF, 0xC0101010);
    }

    private static Component shows(final ItemStack item) {
        return Component.literal("this").withStyle(s -> s.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(item))));
    }

    private static Scene sent(final ServerLevel level, final Drawing d) {
        final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            Scene.STREAM_CODEC.encode(buf, Scene.of(TestScenes.atBlock(level.dimension(), new BlockPos(1, 2, 3))).withDrawings(List.of(d)));
            final Scene back = Scene.STREAM_CODEC.decode(buf);
            if (buf.isReadable()) throw new IllegalStateException(buf.readableBytes() + " bytes were left over");
            return back;
        } finally {
            buf.release();
        }
    }

    private static String wrong(final ServerLevel level) {
        final Drawing.Text t = text(
                Component.literal("Oak ").append(Component.literal("staff").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)),
                Component.translatable("commands.give.success.single", "3", Component.translatable("item.minecraft.stick").withStyle(ChatFormatting.AQUA), "you"),
                Component.empty(),
                shows(new ItemStack(Items.STICK, 2)));
        final Tag tag = Drawing.CODEC.encodeStart(NbtOps.INSTANCE, t).getOrThrow();
        final Drawing stored = Drawing.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        if (!stored.equals(t)) return "stored it reads " + stored;
        final JsonElement json = Drawing.CODEC.encodeStart(JsonOps.INSTANCE, t).getOrThrow();
        if (!json.getAsJsonObject().get("type").getAsString().equals("text")) return "its type is stored as " + json;
        final Drawing written = Drawing.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        if (!written.equals(t)) return "written as JSON it reads " + written;
        final List<Drawing> back = sent(level, t).drawings();
        if (!back.equals(List.of(t))) return "sent it reads " + back;

        // the name of an enchanted item, as the game writes it: it shows the whole item to whoever points at it
        final ItemStack sharp = new ItemStack(Items.IRON_SWORD);
        sharp.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 1);
        final Drawing.Text named = text(sharp.getDisplayName());
        final List<Drawing> again = sent(level, named).drawings();
        return again.equals(List.of(named)) ? null : "an enchanted sword's name was sent as " + again;
    }
}
