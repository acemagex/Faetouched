package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * {@code /heddle cue}, a client command (a client branch of {@code /heddle} since 0.18.0, was {@code /heddlecue}, a root
 * of its own; NeoForge runs the client's tree first and merges it with the server's, and Qualia's {@code /qualia look} is
 * the precedent): {@code test [AARRGGBB]} shows a beat cue on
 * the looked-at block, drawn on the face looked at ({@link CueFaces.LookedAt}, so it shows only while that block is
 * looked at), {@code test all [AARRGGBB]} the same on every face ({@link CueFaces.Fixed#all()}, the service's promise of
 * any face a caller names; 0.7.1, the author's check), {@code miss} flashes it red, {@code clear} removes it. (0.7.1's
 * temporary {@code draw own|shared} went in 0.7.2: the draw path is the client setting {@code cue_draw}.) It exists so a person can look at
 * the cue under the pack's renderers (Sodium, Iris, Highlight) before any mod uses it (api-sketch-0.7.md, section 8).
 */
final class CueCommand {

    /** The test cue's beat: every 8 ticks, a window of 2 either side (the Knack contract's starting values). */
    static final Beat TEST_BEAT = new Beat(8, 2);
    /** Blue fading in, gold in the window, red on a miss (the author's Tempo striking, as the Knack contract quotes it). */
    static final int BLUE = 0xCC2255FF;
    static final int GOLD = 0xE0FFC400;
    static final int RED = 0xE0FF2020;

    private final CueService cues;
    private CueHandle test;
    private BeatCue colour;

    CueCommand(final CueService cues) {
        this.cues = cues;
    }

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, "heddlecue", Commands.literal("cue")
                .then(Commands.literal("test").executes(c -> test(c, BLUE, new CueFaces.LookedAt()))
                        .then(Commands.literal("all").executes(c -> test(c, BLUE, CueFaces.Fixed.all()))
                                .then(Commands.argument("argb", StringArgumentType.word()).executes(c -> testWith(c, CueFaces.Fixed.all()))))
                        .then(Commands.argument("argb", StringArgumentType.word()).executes(c -> testWith(c, new CueFaces.LookedAt()))))
                .then(Commands.literal("miss").executes(this::miss))
                .then(Commands.literal("clear").executes(this::clear)));
    }

    private int testWith(final CommandContext<CommandSourceStack> ctx, final CueFaces faces) {
        final String text = StringArgumentType.getString(ctx, "argb");
        final Integer argb = parseArgb(text);
        if (argb == null) {
            ctx.getSource().sendFailure(Component.translatable("heddle.cue.bad_colour", text));
            return 0;
        }
        return test(ctx, argb, faces);
    }

    private int test(final CommandContext<CommandSourceStack> ctx, final int fadeTo, final CueFaces faces) {
        final Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || mc.level == null) {
            ctx.getSource().sendFailure(Component.translatable("heddle.cue.no_block"));
            return 0;
        }
        if (test != null) test.remove();
        colour = new BeatCue(partial -> {
            final var level = Minecraft.getInstance().level;
            return level == null ? 0 : (level.getGameTime() + partial) / TEST_BEAT.periodTicks();
        }, TEST_BEAT, new BeatCueColours(fadeTo, GOLD, RED, 6));
        final BlockPos pos = b.getBlockPos();
        test = cues.show(new BlockCue(pos, faces, colour));
        final String key = faces instanceof CueFaces.LookedAt ? "heddle.cue.test" : "heddle.cue.test_all";
        ctx.getSource().sendSuccess(() -> Component.translatable(key, pos.toShortString(), String.format(Locale.ROOT, "%08X", fadeTo)), false);
        return 1;
    }

    private int miss(final CommandContext<CommandSourceStack> ctx) {
        if (test == null || !test.shown()) {
            ctx.getSource().sendFailure(Component.translatable("heddle.cue.none"));
            return 0;
        }
        colour.miss();
        return 1;
    }

    private int clear(final CommandContext<CommandSourceStack> ctx) {
        final boolean had = test != null && test.shown();
        if (test != null) test.remove();
        test = null;
        colour = null;
        ctx.getSource().sendSuccess(() -> Component.translatable(had ? "heddle.cue.cleared" : "heddle.cue.none"), false);
        return had ? 1 : 0;
    }

    /** Eight hex digits, AARRGGBB, with or without a leading # or 0x; null for anything else. */
    static Integer parseArgb(final String text) {
        String t = text.trim();
        if (t.startsWith("#")) t = t.substring(1);
        else if (t.startsWith("0x") || t.startsWith("0X")) t = t.substring(2);
        if (t.length() != 8) return null;
        for (int i = 0; i < t.length(); i++) {
            final char c = t.charAt(i);                                    // ASCII hex digits only: no sign, no other scripts' digits
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F')) return null;
        }
        return (int) Long.parseLong(t, 16);
    }
}
