package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.KeybindResolver;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** When a text is laid out again, and when its last layout stands (0.26.1). */
class KeptLayoutsTest {

    private static final Anchor WALL = new Anchor.Face(new BlockPos(10, 20, 30), Direction.NORTH, 0.5F, 0.5F);
    private static final String BASIS = "the font as it was read";

    private final KeptLayouts<String> kept = new KeptLayouts<>();
    private int made;
    /** What the key that is asked for is called now. */
    private String key = "R";

    @BeforeEach
    void keys() {
        KeybindResolver.setKeyResolver(name -> () -> Component.literal(key));
    }

    @AfterEach
    void keysAsTheyWere() {
        KeybindResolver.setKeyResolver(name -> () -> Component.literal(name));
    }

    private static Drawing.Text text(final Component... lines) {
        return Drawing.Text.of("words", WALL, List.of(lines), 1, 0.1F);
    }

    private TextLayout<String> lay(final Drawing.Text t) {
        made++;
        return TextLayout.of(t, (line, room) -> List.of(line.getString()), String::length, "");
    }

    private TextLayout<String> ask(final Drawing.Text t) {
        return kept.of(t, BASIS, this::lay);
    }

    @Test
    void wordsThatStayAreLaidOutOnce() {
        final Drawing.Text t = text(Component.literal("Oak staff"), Component.translatable("mymod.price", 4, Component.literal("gems")));
        final TextLayout<String> first = ask(t);
        for (int frame = 0; frame < 5; frame++) assertSame(first, ask(t));
        assertEquals(1, made);
    }

    @Test
    void aTextThatOnlyMovesOrIsRecolouredKeepsItsRows() {
        final Drawing.Text t = text(Component.literal("Oak staff")).withBacking(0xC0101010);
        final TextLayout<String> first = ask(t);
        final PropPose turned = PropPose.DEFAULT.withOffset(new Vec3(0, 1, 0)).withScale(2);
        assertSame(first, ask(t.withPose(turned)));
        assertSame(first, ask(t.withArgb(0xFF00FF00)));
        assertSame(first, ask(t.withBacking(0x40FFFFFF)));
        assertSame(first, ask(text(Component.literal("Oak staff")).withBacking(0xC0101010)), "the same words in new objects");
        assertEquals(1, made);
    }

    @Test
    void anotherLayoutIsMadeForWhateverMovesARow() {
        final Drawing.Text t = text(Component.literal("Oak staff"));
        final List<Drawing.Text> others = List.of(text(Component.literal("Oak stave")), text(Component.literal("Oak staff").withStyle(s -> s.withBold(true))),
                Drawing.Text.of("words", WALL, t.lines(), 2, 0.1F), Drawing.Text.of("words", WALL, t.lines(), 1, 0.2F), t.withCentred(true), t.withBacking(0xC0101010));
        for (final Drawing.Text other : others) {
            final TextLayout<String> first = ask(t);
            final int before = made;
            assertNotSame(first, ask(other), other.toString());
            assertEquals(before + 1, made, other.toString());
        }
    }

    @Test
    void anotherFontOrLanguageLaysEverythingOutAgain() {
        final Drawing.Text t = text(Component.literal("Oak staff"));
        ask(t);
        kept.of(t, "another font", this::lay);
        kept.of(t, "another font", this::lay);
        assertEquals(2, made);
    }

    @Test
    void aKeysNameIsFollowed() {
        final List<Component> hints = List.of(Component.keybind("key.use"), Component.literal("Press ").append(Component.keybind("key.use")),
                Component.translatableWithFallback("mymod.press", "Press %s", Component.keybind("key.use")));
        for (final Component hint : hints) {
            key = "R";
            made = 0;
            final Drawing.Text t = text(Component.literal("Oak staff"), hint);
            ask(t);
            ask(t);
            assertEquals(1, made, "the key is the same: " + hint);
            key = "Right Shift";
            ask(t);
            ask(t);
            assertEquals(2, made, "the key is another: " + hint);
        }
    }

    /** The same words may come from plain text first and from a key's name later. */
    @Test
    void aKeysNameIsFollowedInATextThatReadTheSameBefore() {
        final TextLayout<String> first = ask(text(Component.literal("Press ").append(Component.literal("R"))));
        final Drawing.Text hint = text(Component.literal("Press ").append(Component.keybind("key.use")));
        assertSame(first, ask(hint));
        key = "Right Shift";
        assertNotSame(first, ask(hint));
    }

    /** NeoForge lets a language file give a whole component for a key. */
    @Test
    void aKeysNameInALanguageFileIsFollowed() {
        final Language before = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public Component getComponent(final String name) {
                return name.equals("mymod.press") ? Component.keybind("key.use") : null;
            }

            @Override
            public String getOrDefault(final String name, final String other) {
                return other;
            }

            @Override
            public boolean has(final String name) {
                return name.equals("mymod.press");
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(final FormattedText words) {
                throw new UnsupportedOperationException();
            }
        });
        try {
            final Drawing.Text t = text(Component.translatable("mymod.press"));
            ask(t);
            ask(t);
            assertEquals(1, made);
            key = "Right Shift";
            ask(t);
            assertEquals(2, made);
        } finally {
            Language.inject(before);
        }
    }

    /** Contents of a mod's making may change their style and keep their words: another font has other widths. */
    @Test
    void anotherStyleOfTheSameWordsIsSeen() {
        final boolean[] bold = {false};
        final Drawing.Text t = text(MutableComponent.create(new ComponentContents() {
            @Override
            public <R> Optional<R> visit(final FormattedText.StyledContentConsumer<R> to, final Style style) {
                return to.accept(style.withBold(bold[0]), "Oak staff");
            }

            @Override
            public Type<?> type() {
                return null;
            }
        }));
        ask(t);
        ask(t);
        assertEquals(1, made);
        bold[0] = true;
        ask(t);
        assertEquals(2, made);
    }

    /** A mod that holds on to a line can append to it: the next put shows it, whatever object it comes in. */
    @Test
    void aLineThatWasAppendedToIsReadAgainAtThePut() {
        final MutableComponent line = Component.literal("Oak staff");
        final Drawing.Text t = text(line);
        final TextLayout<String> first = ask(t);
        kept.put(name -> true);
        assertSame(first, ask(t), "a put alone changes nothing");
        line.append("!");
        kept.put(name -> true);
        final TextLayout<String> second = ask(t);
        assertNotSame(first, second);
        line.append("!");
        kept.readAgain(t.key());
        assertNotSame(second, ask(t));
        line.append("!");
        assertEquals(3, made);
        ask(text(line));
        assertEquals(4, made, "the same line in another text");
    }

    @Test
    void onlyWordsAndTranslationsAreTakenAsTheyWere() {
        assertTrue(KeptLayouts.steady(Component.empty().append(Component.translatable("a", "b", 3, Component.literal("c")))));
        assertFalse(KeptLayouts.steady(Component.translatable("a", Component.literal("b").append(Component.keybind("key.use")))));
        assertFalse(KeptLayouts.steady(MutableComponent.create(() -> null)), "contents a mod made may say anything");
    }

    @Test
    void aLayoutThatFailsIsNotKept() {
        final Drawing.Text t = text(Component.literal("Oak staff"));
        assertThrows(IllegalStateException.class, () -> kept.of(t, BASIS, x -> {
            throw new IllegalStateException();
        }));
        ask(t);
        assertEquals(1, made);
    }

    @Test
    void aSceneThatIsPutAgainKeepsTheRowsOfTheTextsItStillHas() {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("heddle", "bench");
        final SceneService scenes = new SceneService();
        scenes.register(id, new SceneListener() { });
        final TargetIdentity at = TargetIdentity.of(id, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(BlockPos.ZERO));
        final Drawing.Text stays = text(Component.literal("Oak staff"));
        final Drawing.Text goes = Drawing.Text.of("price", WALL, stays.lines(), 1, 0.1F);
        final SceneService.Shown first = (SceneService.Shown) scenes.put(id, new Scene(at, List.of(), List.of(stays, goes), List.of(), Optional.empty()));
        assertEquals(0, first.texts.size());
        final SceneService.FontBasis font = new SceneService.FontBasis(null, false, false, 0);
        final var rows = new TextLayout<FormattedCharSequence>(List.of(), 0, 0, 0);
        first.texts.of(stays, font, x -> rows);
        first.texts.of(goes, font, x -> rows);
        final SceneService.Shown second = (SceneService.Shown) scenes.put(id, new Scene(at, List.of(), List.of(stays), List.of(), Optional.empty()));
        assertEquals(1, second.texts.size(), "the text that is gone is forgotten");
        assertSame(rows, second.texts.of(stays, font, x -> new TextLayout<>(List.of(), 1, 1, 1)));
        final Drawing.Text stamp = Drawing.Text.of("stamp", WALL, stays.lines(), 1, 0.1F);
        second.putDrawing(stamp);
        second.texts.of(stamp, font, x -> rows);
        final MutableComponent line = Component.literal("Oak");
        final Drawing.Text again = Drawing.Text.of("stamp", WALL, List.of(line), 1, 0.1F);
        final var others = new TextLayout<FormattedCharSequence>(List.of(), 2, 2, 2);
        second.putDrawing(again);
        second.texts.of(again, font, x -> rows);
        line.append(" staff");
        second.putDrawing(again);
        assertSame(others, second.texts.of(again, font, x -> others), "a stamp that is put again is read again");
        second.removeDrawing("stamp");
        assertEquals(1, second.texts.size(), "a stamp that is taken away is forgotten");
    }

    @Test
    void anOptionOrAReloadMakesAnotherBasis() {
        assertEquals(new SceneService.FontBasis(null, true, false, 3), new SceneService.FontBasis(null, true, false, 3));
        for (final SceneService.FontBasis other : List.of(new SceneService.FontBasis(null, false, false, 3), new SceneService.FontBasis(null, true, true, 3), new SceneService.FontBasis(null, true, false, 4))) {
            assertFalse(other.equals(new SceneService.FontBasis(null, true, false, 3)));
        }
    }
}
