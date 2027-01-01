package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.newworld.Land;
import dev.acemagex.wicket.client.newworld.Making;
import dev.acemagex.wicket.client.newworld.Typing;
import dev.acemagex.wicket.doorway.Bloom;
import dev.acemagex.wicket.doorway.Board;
import dev.acemagex.wicket.doorway.Board.Part;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Line;
import dev.acemagex.wicket.doorway.Stand;
import dev.acemagex.wicket.doorway.Wish;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The menu for a new world. The wheel shrinks into its middle and this grows out of it, with everything in one look about a map
 * of the land: the name and the seed are typed in place, and each click on the kind of game, the difficulty or the commands
 * goes on to the next. All of it can be picked while the game still reads what a new world needs.
 */
final class NewWorld {

    /** Stand-ins, until the castle has its own look. */
    private static final int GOLD = 0xF0E6B04A, GOLD_DIM = 0x90806A40, DARK = 0xFF23262C, UNDERLINE = 0xB0AAB2BD, MARKED = 0xA03C6EA5, NIGHT = 0xFF14161C;
    /** The size of one point of the letters, in metres. */
    private static final double NAME = 0.0125, VALUE = 0.0092, LABEL = 0.0085, MAKE = 0.0115;
    private static final double ICON = 0.066;
    /** A seed that is typed counts once nothing was typed for so long: each new one has all of the land worked out anew. */
    private static final long PAUSE_MS = 900;
    private static final int LONGEST = 32;

    private final Beyond beyond;
    private final Making making;
    /** The wheel shrinks away and this grows, as the orb does for the wheel. */
    private final Bloom turn = new Bloom();
    private final Map<Part, Bloom.Hover> hovers = new EnumMap<>(Part.class);
    private @Nullable Board board;

    private Wish wish = new Wish();
    private @Nullable EditBox name, seed;
    /** What the game's own page began with has been taken over from this one. */
    private @Nullable CreateWorldScreen heard;
    private @Nullable Land land;
    /** The seed that the land was asked for last, as it stood in its line, and when that line was changed last. */
    private String told = "", typed = "";
    private long typedAt;
    private boolean dragging, pressed;
    private Board.@Nullable Spot looked;

    NewWorld(final Beyond beyond) {
        this.beyond = beyond;
        making = new Making(beyond::closed, Land::reads);
        for (final Part p : Part.values()) hovers.put(p, new Bloom.Hover());
    }

    // ---------------------------------------------------------------- coming and going

    boolean isOpen() {
        return turn.isOpen();
    }

    /** How much of the wheel is left, 0 to 1. */
    double wheel() {
        return turn.orb();
    }

    double there() {
        return turn.wheel();
    }

    /** In the wheel's place. What waits behind the door is given up: the game's data can only be read with no world open. */
    void open(final Stand stand, final Vec3 eye) {
        if (name == null) {
            heard = null;
            name = line("selectWorld.enterName");
            name.setValue(Component.translatable("selectWorld.newWorld").getString());
            seed = line("selectWorld.enterSeed");
        }
        // a page that was heard and has no map gets none any more
        if (turn.wheel() == 0) board = Board.before(stand, eye, Land.mayBeShown() && (heard == null || land != null));
        beyond.cancel();
        making.begin();
        turn.open(true);
    }

    private static EditBox line(final String what) {
        final EditBox b = new EditBox(Minecraft.getInstance().font, 200, 20, Component.translatable(what));
        b.setMaxLength(LONGEST);
        return b;
    }

    /** Back to the wheel. What was picked and read stays for the next time. */
    void close() {
        if (!turn.isOpen()) return;
        rest();
        making.leave();
        turn.open(false);
    }

    private void rest() {
        Typing.end();
        dragging = false;
        if (land != null) land.letGo();
    }

    /** Something else is chosen: it opens once nothing is read any more. */
    void letGo(final Runnable then) {
        rest();
        putAway();
        turn.open(false);
        making.letGo(then);
    }

    /**
     * One of the game's pages comes up. From some of them a world is opened, made or joined without the door, and that waits as
     * {@link #letGo} does. The castle is seen meanwhile, with the line over the door.
     */
    void opening(final ScreenEvent.Opening e) {
        final Minecraft mc = Minecraft.getInstance();
        final Screen next = e.getNewScreen();
        if (next == null) return;
        if (next == making.page()) {
            if (making.mayBeSeen()) return;
            // where World Preview keeps its maps in files, it puts a page of its own before this one while it does, and then this one back
            e.setCanceled(true);
            mc.setScreen(null);
            return;
        }
        if (!making.holds() || !(next instanceof SelectWorldScreen || next instanceof JoinMultiplayerScreen || next instanceof CreateWorldScreen)) return;
        e.setCanceled(true);
        mc.setScreen(null);
        letGo(() -> {
            if (mc.screen == null) mc.setScreen(next);
        });
    }

    /** Whether there is something to be said over the door. */
    boolean speaks() {
        return turn.isOpen() || making.holdsUp() || making.stage() == Making.Stage.FAILED;
    }

    /** Whether the new world was asked for and waits for a map's reading to end. */
    boolean isWanted() {
        return making.isWanted();
    }

    void forget() {
        rest();
        putAway();
        making.forget();
        turn.open(false);
        turn.step(10);
        name = null;
        seed = null;
        wish = new Wish();
        looked = null;
    }

    private void putAway() {
        if (land != null) land.stop();
        land = null;
        heard = null;
    }

    // ---------------------------------------------------------------- time

    /** Whether any of it is what the eye looks at. */
    boolean before(final Vec3 eye, final Vec3 look) {
        return board != null && turn.wheel() > 0 && board.spot(eye, look) != null;
    }

    Board.@Nullable Spot spot(final Vec3 eye, final Vec3 look) {
        return board != null && turn.isOpen() && turn.wheel() > 0.5 ? board.spot(eye, look) : null;
    }

    /**
     * Before each picture.
     *
     * @param spot what of it is looked at, if anything
     * @param down whether a button of the mouse is held
     */
    void frame(final Minecraft mc, final Vec3 eye, final Vec3 look, final Board.@Nullable Spot spot, final boolean down, final double seconds) {
        turn.step(seconds);
        looked = spot;
        final boolean press = down && !pressed;
        pressed = down;
        hovers.forEach((p, h) -> h.step(!dragging && spot != null && spot.part() == p, seconds));
        making.step(mc);
        if (making.page() != heard) hear(making.page());
        if (!turn.isOpen()) return;
        if (making.stage() == Making.Stage.NOTHING) {
            // a world was opened in another way, and the menu has nothing left behind it
            rest();
            turn.open(false);
            return;
        }
        seed();
        if (land == null || board == null) return;
        final boolean on = spot != null && spot.part() == Part.MAP;
        if (press && on) {
            land.grab();
            dragging = true;
        }
        final Board.Spot at = dragging || on ? board.on(Part.MAP, eye, look) : null;
        if (dragging) {
            if (down && at != null) land.drag(right(at), under(at));
            else {
                land.letGo();
                dragging = false;
            }
        }
        if (turn.wheel() > 0) land.paint(mc, at == null ? Double.NaN : right(at), at == null ? Double.NaN : under(at));
        if (land.isBroken()) noLand();
    }

    /** The menu goes on without a map, and has no gap for one. */
    private void noLand() {
        dragging = false;
        if (land != null) land.stop();
        land = null;
        if (board != null) board = board.withoutMap();
    }

    private static double right(final Board.Spot s) {
        return (1 + s.right()) / 2;
    }

    private static double under(final Board.Spot s) {
        return (1 - s.up()) / 2;
    }

    /** The game's own page is there, and other mods have had their say on it. Null: it is gone, with what was picked there. */
    private void hear(final @Nullable CreateWorldScreen page) {
        heard = page;
        if (land != null) land.stop();
        land = null;
        if (page == null || name == null) return;
        final WorldCreationUiState s = making.picked();
        wish.usual(switch (s.getGameMode()) {
            case CREATIVE -> Wish.Mode.CREATIVE;
            case HARDCORE -> Wish.Mode.HARDCORE;
            default -> Wish.Mode.SURVIVAL;
        }, Wish.Difficulty.values()[s.getDifficulty().ordinal()], s.isAllowCommands());
        if (name.getValue().equals(Component.translatable("selectWorld.newWorld").getString())) name.setValue(s.getName());
        told = seed.getValue();
        if (!told.isBlank()) s.setSeed(told);
        if (!Land.mayBeShown()) return;
        // the land that is shown is the land that is made, also where the player asks for none in particular
        if (told.isBlank()) s.setSeed(any());
        land = Land.of(page);
        if (land != null) land.start();
        if (land == null || land.isBroken()) noLand();
    }

    private static String any() {
        return Long.toString(WorldOptions.randomSeed());
    }

    /** The land changes with the seed, once the player has done typing it. */
    private void seed() {
        final String now = seed.getValue();
        if (!now.equals(typed)) {
            typed = now;
            typedAt = Util.getMillis();
        }
        if (heard == null || now.equals(told) || Typing.line() == seed && Util.getMillis() - typedAt < PAUSE_MS) return;
        told = now;
        making.picked().setSeed(now.isBlank() ? any() : now);
    }

    // ---------------------------------------------------------------- what the player does

    /** Whether it is to be heard. */
    boolean click(final Board.Spot s) {
        final EditBox was = Typing.line();
        final EditBox to = s.part() == Part.NAME ? name : s.part() == Part.SEED ? seed : null;
        if (to == null) Typing.end();
        if (s.part() == null) return was != null;
        return switch (s.part()) {
            case NAME, SEED -> {
                if (to == was) yield false;
                Typing.into(to);
                yield true;
            }
            case MODE -> {
                wish.nextMode();
                yield true;
            }
            case DIFFICULTY -> wish.nextDifficulty();
            case COMMANDS -> wish.turnCommands();
            case ROLL -> {
                seed.setValue(any());
                yield true;
            }
            case BACK -> {
                close();
                yield true;
            }
            case MAKE -> make();
            case MORE -> more();
            // held, it is dragged: see frame()
            case MAP -> false;
        };
    }

    /** Whether one of the two lines takes the letters. */
    boolean typing() {
        return Typing.line() != null;
    }

    private boolean make() {
        if (making.stage() != Making.Stage.READY) return false;
        tell();
        making.make();
        done();
        return true;
    }

    /** For all that isn't here the game has its own page, with what is picked so far. */
    private boolean more() {
        if (making.stage() != Making.Stage.READY && making.stage() != Making.Stage.FAILED) return false;
        if (making.stage() == Making.Stage.READY) tell();
        if (!making.show(Minecraft.getInstance())) return false;
        done();
        return true;
    }

    private void done() {
        rest();
        turn.open(false);
        wish = new Wish();
        name = null;
        seed = null;
    }

    /** Writes what is picked into the game's own page. The map goes first: it would have all data read anew for each of these. */
    private void tell() {
        final WorldCreationUiState s = making.picked();
        if (land != null) land.stop();
        land = null;
        s.setName(name.getValue());
        s.setGameMode(switch (wish.mode()) {
            case SURVIVAL -> WorldCreationUiState.SelectedGameMode.SURVIVAL;
            case CREATIVE -> WorldCreationUiState.SelectedGameMode.CREATIVE;
            case HARDCORE -> WorldCreationUiState.SelectedGameMode.HARDCORE;
        });
        if (wish.free()) s.setDifficulty(Difficulty.values()[wish.difficulty().ordinal()]);
        if (wish.commandsPicked() != null) s.setAllowCommands(wish.commandsPicked());
        if (!seed.getValue().equals(told)) s.setSeed(seed.getValue());
        told = seed.getValue();
    }

    // ---------------------------------------------------------------- what is said

    /** One line over the door, or null. */
    @Nullable Component line() {
        if (making.holdsUp()) return Component.translatable("wicket.new.reading");
        return switch (making.stage()) {
            case CLOSING, READING -> Component.translatable("wicket.new.reading");
            case FAILED -> Menu.red(Component.translatable("wicket.new.failed"));
            default -> null;
        };
    }

    /** What the game's own reader says of a part. */
    Component said(final Part p) {
        return switch (p) {
            case NAME -> CommonComponents.optionNameValue(name.getMessage(), Component.literal(name.getValue()));
            case SEED -> CommonComponents.optionNameValue(seed.getMessage(), seedNow());
            case MAP -> land == null || land.name().isEmpty() ? Component.translatable("wicket.new.map") : Component.literal(land.name());
            case MODE -> CommonComponents.optionNameValue(Component.translatable("selectWorld.gameMode"), value(p));
            case DIFFICULTY -> CommonComponents.optionNameValue(Component.translatable("options.difficulty"), value(p));
            case COMMANDS -> value(p);
            case ROLL -> Component.translatable("wicket.new.roll");
            case MAKE -> Component.translatable("wicket.new.make");
            case BACK -> CommonComponents.GUI_BACK;
            case MORE -> Component.translatable("wicket.new.more");
        };
    }

    private Component seedNow() {
        return seed.getValue().isBlank() ? Component.translatable("wicket.new.any") : Component.literal(seed.getValue());
    }

    private Component value(final Part p) {
        return switch (p) {
            case MODE -> switch (wish.mode()) {
                case SURVIVAL -> WorldCreationUiState.SelectedGameMode.SURVIVAL.displayName;
                case CREATIVE -> WorldCreationUiState.SelectedGameMode.CREATIVE.displayName;
                case HARDCORE -> WorldCreationUiState.SelectedGameMode.HARDCORE.displayName;
            };
            case DIFFICULTY -> Difficulty.values()[wish.difficulty().ordinal()].getDisplayName();
            default -> Component.translatable(wish.commands() ? "wicket.new.commands" : "wicket.new.no_commands");
        };
    }

    // ---------------------------------------------------------------- how it looks

    void draw(final Ink ink) {
        final double there = turn.wheel();
        if (there == 0 || board == null || name == null || seed == null) return;
        if (board.map()) map(ink, there);
        part(ink, Part.NAME, there, false, () -> text(ink, Part.NAME, name, null, NAME, 0, there));
        for (final Part p : new Part[] {Part.MODE, Part.DIFFICULTY, Part.COMMANDS}) part(ink, p, there, true, () -> choice(ink, p, there));
        part(ink, Part.SEED, there, false, () -> text(ink, Part.SEED, seed, Component.translatable("wicket.new.any"), VALUE, 1, there));
        part(ink, Part.ROLL, there, true, () -> die(ink, Part.ROLL.wide * 0.72, colour(Part.ROLL, there)));
        part(ink, Part.MAKE, there, true, () -> make(ink, there));
        part(ink, Part.BACK, there, true, () -> ink.back(Part.BACK.wide * 0.8, 0, colour(Part.BACK, there)));
        part(ink, Part.MORE, there, true, () -> dots(ink, colour(Part.MORE, there)));
        for (final Part p : new Part[] {Part.ROLL, Part.BACK, Part.MORE}) under(ink, p, there);
    }

    private void part(final Ink ink, final Part p, final double there, final boolean grows, final Runnable drawing) {
        ink.sheet(board.middle(p, there), board.stand().yaw(), 0, (grows ? hovers.get(p).size() : 1) * there * board.size(), drawing);
    }

    private int colour(final Part p, final double there) {
        return Ink.faint(Ink.between(hovers.get(p).now(), Menu.GLASS, Menu.GREEN), there);
    }

    private void map(final Ink ink, final double there) {
        final double half = Part.MAP.wide;
        final ResourceLocation at = land == null ? null : land.at();
        part(ink, Part.MAP, there, false, () -> {
            ink.plate(-half, -half, half, half, -0.004, Ink.faint(NIGHT, there));
            if (at != null) ink.image(at, -half, -half, half, half, 0, Ink.faint(Menu.WHITE, there), land.high(), land.low());
            else {
                final Component c = line();
                if (c != null) ink.words(ink.font.split(c, (int) (2 * half * 0.9 / LABEL)), 0, -ink.high(1, LABEL) / 2, 0.002, LABEL, Ink.faint(Menu.PALE, there), 0);
            }
            ink.band(half, half + Feel.GOLD_LIT, -0.002, r -> Ink.faint(GOLD, there), r -> Ink.faint(GOLD, there));
            // the name of what is looked at, as World Preview has it
            if (at != null && !land.name().isEmpty()) ink.words(ink.cut(Component.literal(land.name()), (int) (2 * half / VALUE), 1), 0, half + 0.035, 0, VALUE, Ink.faint(Menu.WHITE, there), 0);
        });
    }

    private void choice(final Ink ink, final Part p, final double there) {
        final double seen = there * (p == Part.MODE || wish.free() ? 1 : 0.45), up = -0.05;
        final int white = Ink.faint(Menu.WHITE, seen);
        final double plate = ICON * 1.35;
        ink.plate(-plate, up - plate, plate, up + plate, -0.004, Ink.faint(Ink.between(hovers.get(p).now(), Menu.BACK, 0xA0306838), seen));
        if (p == Part.COMMANDS) ink.words(List.of(Component.literal("/").getVisualOrderText()), 0, up - ICON * 0.9, 0, ICON * 0.24, wish.commands() ? Ink.faint(GOLD, seen) : Ink.faint(Menu.DULL, seen), 0);
        else ink.image(icon(p), -ICON, up - ICON, ICON, up + ICON, 0, white);
        ink.words(ink.cut(value(p), (int) (2 * Part.MODE.wide / LABEL), 2), 0, up + plate + 0.018, 0, LABEL, Ink.faint(Ink.between(hovers.get(p).now(), Menu.WHITE, Menu.GREEN), seen), 0);
    }

    /** The game's own pictures. */
    private ResourceLocation icon(final Part p) {
        return ResourceLocation.withDefaultNamespace("textures/" + (p == Part.MODE ? switch (wish.mode()) {
            case SURVIVAL -> "item/iron_pickaxe";
            case CREATIVE -> "block/grass_block_side";
            case HARDCORE -> "gui/sprites/hud/heart/hardcore_full";
        } : switch (wish.difficulty()) {
            case PEACEFUL -> "block/poppy";
            case EASY -> "item/wooden_sword";
            case NORMAL -> "item/iron_sword";
            case HARD -> "item/netherite_sword";
        }) + ".png");
    }

    /**
     * A line that can be typed into.
     *
     * @param none what stands there while it is empty and nobody types
     * @param side 0: about its middle, 1: from its left edge on, behind the word for a seed
     */
    private void text(final Ink ink, final Part p, final EditBox box, final @Nullable Component none, final double size, final int side, final double there) {
        final boolean typed = Typing.line() == box;
        final double label = side == 0 ? 0 : ink.font.width(Component.translatable("wicket.new.seed")) * size + 0.03, left = -p.wide + label, wide = 2 * p.wide - label;
        final double high = ink.high(1, size), top = -high / 2;
        final int colour = Ink.faint(Ink.between(typed ? 0 : hovers.get(p).now(), Menu.WHITE, Menu.GREEN), there);
        if (side != 0) ink.words(List.of(Component.translatable("wicket.new.seed").getVisualOrderText()), -p.wide, top, 0, size, Ink.faint(Menu.PALE, there), 1);
        ink.plate(left, high / 2 + 0.008, p.wide, high / 2 + 0.014, 0, Ink.faint(typed ? GOLD : UNDERLINE, there));
        final String all = box.getValue();
        if (all.isEmpty() && !typed && none != null) {
            ink.words(List.of(none.getVisualOrderText()), left, top, 0, size, Ink.faint(Menu.PALE, there), 1);
            return;
        }
        final int cursor = typed ? box.getCursorPosition() : 0;
        final Line.Seen s = Line.seen(all, cursor, (int) (wide / size), ink.font::width);
        final String seen = all.substring(s.from(), s.to());
        final double from = side == 0 ? -ink.font.width(seen) * size / 2 : left;
        if (typed) {
            final String marked = box.getHighlighted();
            if (!marked.isEmpty()) {
                // the cursor stands at one end of what is marked
                final int start = cursor >= marked.length() && all.startsWith(marked, cursor - marked.length()) ? cursor - marked.length() : cursor;
                final double a = from + upTo(ink, all, s, start) * size, b = from + upTo(ink, all, s, start + marked.length()) * size;
                ink.plate(a, top - 0.006, b, high / 2, -0.002, Ink.faint(MARKED, there));
            }
            if (Util.getMillis() / 300 % 2 == 0) {
                final double at = from + upTo(ink, all, s, cursor) * size;
                ink.plate(at, top - 0.004, at + size, high / 2, 0.002, Ink.faint(GOLD, there));
            }
        }
        final FormattedCharSequence letters = Component.literal(seen).getVisualOrderText();
        ink.words(List.of(letters), from, top, 0, size, colour, 1);
    }

    /** How far to the right of the line's beginning a letter is, in the letters' points. */
    private static int upTo(final Ink ink, final String all, final Line.Seen s, final int letter) {
        return ink.font.width(all.substring(s.from(), Math.clamp(letter, s.from(), s.to())));
    }

    private void make(final Ink ink, final double there) {
        final boolean ready = making.stage() == Making.Stage.READY;
        final double w = Part.MAKE.wide, h = Part.MAKE.high;
        ink.plate(-w, -h, w, h, -0.002, Ink.faint(ready ? Ink.between(hovers.get(Part.MAKE).now(), GOLD, Menu.GREEN) : GOLD_DIM, there));
        ink.words(ink.cut(Component.translatable("wicket.new.make"), (int) (2 * w / MAKE), 1), 0, -ink.high(1, MAKE) / 2 + 0.006, 0.002, MAKE, Ink.faint(DARK, there), 0);
    }

    /** What a sign means, under it, while it is looked at. */
    private void under(final Ink ink, final Part p, final double there) {
        final double seen = hovers.get(p).now() * there;
        if (seen > 0) part(ink, p, there, false, () -> ink.words(ink.font.split(said(p), 90), 0, p.high * 1.25, 0.004, LABEL, Ink.faint(Menu.WHITE, seen), 0));
    }

    /** A die with five points. */
    private static void die(final Ink ink, final double half, final int colour) {
        final double edge = half * 0.18, dot = half * 0.17, aside = half * 0.45;
        ink.plate(-half, -half, half, -half + edge, 0, colour);
        ink.plate(-half, half - edge, half, half, 0, colour);
        ink.plate(-half, -half + edge, -half + edge, half - edge, 0, colour);
        ink.plate(half - edge, -half + edge, half, half - edge, 0, colour);
        for (final double[] at : new double[][] {{0, 0}, {-aside, -aside}, {aside, -aside}, {-aside, aside}, {aside, aside}}) ink.plate(at[0] - dot, at[1] - dot, at[0] + dot, at[1] + dot, 0, colour);
    }

    private static void dots(final Ink ink, final int colour) {
        final double dot = Part.MORE.wide * 0.17, aside = Part.MORE.wide * 0.6;
        for (final double x : new double[] {-aside, 0, aside}) ink.plate(x - dot, -dot, x + dot, dot, 0, colour);
    }

    /** For a trial: how it stands, in one line. */
    @Override
    public String toString() {
        return (turn.isOpen() ? "open" : "shut") + ", there " + turn.wheel() + ", " + making.stage() + ", " + wish.mode() + " " + wish.difficulty() + (wish.commands() ? " with commands" : " without commands")
                + ", name '" + (name == null ? "" : name.getValue()) + "', seed '" + (seed == null ? "" : seed.getValue()) + "'" + (Typing.line() == null ? "" : Typing.line() == name ? ", typing the name" : ", typing the seed")
                + ", land " + (land == null ? "none" : land.at() == null ? "coming" : "'" + land.name() + "'") + ", looks at " + looked;
    }
}
