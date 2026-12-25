package dev.acemagex.snag.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.acemagex.snag.Recorder;
import dev.acemagex.snag.judge.Diary;
import dev.acemagex.snag.look.Beat;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/** {@code /snag}: the last hitches in the chat and the page. {@code /snag costs}: what each mod costs. {@code /snag on|off}. */
final class SnagCommand {

    private static final int SHOWN = 5;
    private static final int USUAL_SECONDS = 30;

    private SnagCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> dispatcher, final Recorder recorder, final Pages pages) {
        dispatcher.register(Commands.literal("snag")
                .executes(c -> show(c.getSource(), recorder, pages))
                .then(Commands.literal("costs")
                        .executes(c -> costs(c.getSource(), recorder, pages, USUAL_SECONDS, null))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 600)).executes(c -> costs(c.getSource(), recorder, pages, IntegerArgumentType.getInteger(c, "seconds"), null))
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> costs(c.getSource(), recorder, pages, IntegerArgumentType.getInteger(c, "seconds"), StringArgumentType.getString(c, "name"))))))
                .then(Commands.literal("on").executes(c -> rest(c.getSource(), recorder, false)))
                .then(Commands.literal("off").executes(c -> rest(c.getSource(), recorder, true))));
    }

    private static int show(final CommandSourceStack source, final Recorder recorder, final Pages pages) {
        final Diary diary = recorder.diary();
        final List<Diary.Entry> entries = diary.entries();
        if (recorder.broken() != null) source.sendFailure(Component.translatable("snag.broken", recorder.broken()));
        else if (recorder.resting()) say(source, Component.translatable("snag.is_off"));
        if (recorder.stutter().seconds() >= 1) say(source, Component.translatable("snag.late", recorder.stutter().aMinute(), pages.words().most(recorder.stutter())));
        if (entries.isEmpty()) {
            say(source, Component.translatable("snag.none"));
        } else {
            say(source, Component.translatable("snag.count", diary.hitches(Beat.Kind.PICTURE), diary.hitches(Beat.Kind.WORLD)));
            for (final Diary.Entry entry : entries.subList(Math.max(0, entries.size() - SHOWN), entries.size())) say(source, Component.literal(pages.words().line(entry)).withStyle(ChatFormatting.GRAY));
        }
        // Not on the drawing thread: writing a file there could be a hitch of its own.
        CompletableFuture.supplyAsync(pages::write).thenAcceptAsync(page -> link(source, page), Minecraft.getInstance());
        return entries.size();
    }

    private static int costs(final CommandSourceStack source, final Recorder recorder, final Pages pages, final int seconds, final String name) {
        if (recorder.broken() != null) {
            source.sendFailure(Component.translatable("snag.broken", recorder.broken()));
            return 0;
        }
        if (recorder.resting()) {
            source.sendFailure(Component.translatable("snag.is_off"));
            return 0;
        }
        final boolean looks = recorder.costs(seconds, name, table -> {
            final Path page = pages.costs(table);
            Minecraft.getInstance().execute(() -> {
                say(source, Component.translatable("snag.costs.done"));
                link(source, page);
            });
        });
        say(source, looks ? Component.translatable("snag.costs.start", seconds) : Component.translatable("snag.costs.running"));
        return looks ? seconds : 0;
    }

    private static int rest(final CommandSourceStack source, final Recorder recorder, final boolean rest) {
        recorder.rest(rest);
        say(source, Component.translatable(rest ? "snag.off" : "snag.on"));
        return 1;
    }

    private static void link(final CommandSourceStack source, final Path page) {
        if (Minecraft.getInstance().player == null) return;
        if (page == null) source.sendFailure(Component.translatable("snag.page.failed"));
        else say(source, Component.translatable("snag.page").withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, page.toAbsolutePath().toString()))));
    }

    /** The answer can come after the player has left the world; it is on the page then. */
    private static void say(final CommandSourceStack source, final Component text) {
        if (Minecraft.getInstance().player != null) source.sendSuccess(() -> text, false);
    }
}
