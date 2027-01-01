package dev.acemagex.stint.client;

import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.work.HalfWorked;
import dev.acemagex.stint.work.Workpiece;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Draws the words beside a piece of work ({@link WorkWords}), and the chip's name for a moment when it changes (0.22.0). They
 * are drawn on the screen, at the place where the work is seen, and not in the world: so nothing there covers them, no wall and
 * no shader pack, as the author asked of all words in the world (knowledge/gameplay/diegetic-ui/index.md). Client only.
 */
final class BesideWork {

    static final ResourceLocation LAYER = dev.acemagex.stint.Stint.id("words");
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BACKING = 0x90000000;
    /** How long the chip's name stands. */
    private static final long NAMED_MILLIS = 2_000;

    private final Function<BlockPos, Optional<ClientRecord>> records;
    private WordPlace.View view;
    /** How far from the player's eye {@link #view} was seen from. */
    private double off;
    /** Whether the view is of a frame already drawn: then the next one is taken whatever it is. */
    private boolean drawn = true;
    private Component chip;
    private long chipUntil;

    BesideWork(final Function<BlockPos, Optional<ClientRecord>> records) {
        this.records = records;
    }

    /** Remembers how this frame is seen. After the sky, which a shader pack's shadows are drawn without. */
    void world(final RenderLevelStageEvent e) {
        final Minecraft mc = Minecraft.getInstance();
        if (!OwnView.drawn()) return;
        final Vec3 eye = e.getCamera().getPosition();
        // a portal into the same dimension is drawn in the same frame from elsewhere: the player's own view is the one from their eye
        final double from = eye.distanceTo(mc.player.getEyePosition(e.getPartialTick().getGameTimeDeltaPartialTick(true)));
        if (view != null && !drawn && from > off) return;
        view = new WordPlace.View(new Matrix4f(e.getProjectionMatrix()).mul(e.getModelViewMatrix()), eye);
        off = from;
        drawn = false;
    }

    /** The player changed the chip: its name, and no more words about how. */
    void chipped(final Component name) {
        final Minecraft mc = Minecraft.getInstance();
        if (WordsConfig.SHOW.get()) {
            chip = name;
            chipUntil = System.currentTimeMillis() + NAMED_MILLIS;
        } else if (mc.player != null) {
            mc.player.displayClientMessage(name, true);
        }
        WordsConfig.sizeKnown();
    }

    /** The work in the crosshair and what is said of it; null when there is none. */
    private record Looked(AABB box, Component words) { }

    private Looked looked() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer p = mc.player;
        // a stint is for survival alone, not for adventure either: nobody else is told to start one
        if (p == null || mc.level == null || mc.gameMode == null || mc.gameMode.getPlayerMode() != GameType.SURVIVAL) return null;
        // 0.31.0: a piece on a tracing table is no block, so the crosshair passes it
        final Optional<TableClient.Words> table = TableClient.INSTANCE.words(p, use());
        if (table.isPresent()) return new Looked(table.get().box(), table.get().text());
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return null;
        final BlockPos at = hit.getBlockPos();
        final Optional<Workpiece.Entity> piece = Workpiece.at(mc.level, at);
        final Optional<ClientRecord> record = records.apply(at);
        final WorkWords.Work work = WorkWords.Work.of(piece.map(Workpiece.Entity::next), record, p.getUUID());
        final Optional<Component> tool = ToolInHand.INSTANCE.lacks(WorkWords.tool(piece.map(Workpiece.Entity::tool), record));
        final Component words = tool.isEmpty() && work.mine() && chip != null && System.currentTimeMillis() < chipUntil ? chip
                : text(WorkWords.of(work, WordsConfig.SIZE_KNOWN.get(), piece.filter(Workpiece.Entity::liftable).isPresent() && HalfWorked.lifting(p), tool.isPresent()), tool);
        if (words == null) return null;
        final BlockPos foot = piece.map(e -> e.getBlockPos()).orElse(at);
        return new Looked(new AABB(foot).expandTowards(0, piece.filter(e -> CarveStep.tall(e.grid())).isPresent() ? 1 : 0, 0), words);
    }

    /** {@code tool}: why what the player holds will not do, in the words of the rule that asks for the tool. */
    private static Component text(final WorkWords.Say say, final Optional<Component> tool) {
        return switch (say) {
            case NOTHING -> null;
            case START -> Component.translatable("stint.words.start", use());
            case GO_ON -> Component.translatable("stint.words.go_on", use());
            case SIZE -> Component.translatable("stint.words.size");
            case TOOL -> tool.orElseThrow();
        };
    }

    /** "Right-click", or the name of the key this player uses instead. */
    private static Component use() {
        final KeyMapping key = Minecraft.getInstance().options.keyUse;
        return key.isDefault() ? Component.translatable("stint.words.right_click") : key.getTranslatedKeyMessage();
    }

    void screen(final GuiGraphics g, final DeltaTracker delta) {
        final Minecraft mc = Minecraft.getInstance();
        drawn = true;
        if (view == null || mc.options.hideGui || mc.screen != null || !WordsConfig.SHOW.get()) return;
        final Looked l = looked();
        if (l == null) return;
        final Font font = mc.font;
        final List<FormattedCharSequence> rows = font.split(l.words(), WordPlace.room(g.guiWidth()));
        final int widest = rows.stream().mapToInt(font::width).max().orElse(0);
        final WordPlace b = WordPlace.of(g.guiWidth(), g.guiHeight(), widest, rows.size(), WordPlace.besideOf(view, l.box(), g.guiWidth(), g.guiHeight()));
        g.fill(b.x() - 3, b.y() - 2, b.x() + b.wide() + 3, b.y() + b.high(), BACKING);
        for (int i = 0; i < rows.size(); i++) g.drawString(font, rows.get(i), b.x(), b.y() + i * WordPlace.ROW, WHITE);
    }

    void clear() {
        view = null;
        chip = null;
    }

    /** What stands beside the work in the crosshair, for {@code /stint client}. */
    String describe() {
        final Looked l = looked();
        return l == null ? "nothing" : l.words().getString() + (WordsConfig.SHOW.get() ? "" : " (switched off)");
    }
}
