package dev.acemagex.gobo.client;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.ui.View;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.mojang.serialization.DataResult;
import dev.acemagex.gobo.Places;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import java.io.File;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The panel "Spell": the ID that the open file answers to, whether the game can play it and why not, in Heddle's own words, and one
 * moment of the cast alone in the preview.
 */
final class SpellView extends View {

    /** Ticks between two looks at the open project. */
    private static final int EVERY = 20;

    private final SpellEditor editor;
    private final TextElement place = line();
    private final TextElement verdict = line();
    private final TextElement shown = line();
    private int ticks;
    @Nullable
    private CompoundTag asked;
    private Optional<String> refusal = Optional.empty();

    SpellView(final SpellEditor editor) {
        super("gobo.spell");
        this.editor = editor;
        final UIElement moments = new UIElement().layout(l -> {
            l.widthPercent(100);
            l.flexDirection(FlexDirection.ROW);
            l.flexWrap(FlexWrap.WRAP);
            l.gapAll(2);
        });
        moments.addChild(new Button().setText("gobo.preview.all_button").setOnClick(e -> show(null)));
        for (final SpellMoment.Moment m : SpellMoment.Moment.values()) moments.addChild(new Button().setText(m.name(), false).setOnClick(e -> show(m)));
        final UIElement rows = new UIElement().layout(l -> {
            l.widthPercent(100);
            l.paddingAll(3);
            l.gapAll(4);
        }).addChildren(place, verdict, shown, moments);
        final ScrollerView all = new ScrollerView();
        all.scrollerStyle(s -> s.mode(ScrollerMode.VERTICAL));
        all.layout(l -> {
            l.widthPercent(100);
            l.heightPercent(100);
        });
        all.addScrollViewChild(rows);
        addChild(all);
        addEventListener(UIEvents.TICK, e -> {
            if (ticks++ % EVERY == 0) look();
        });
    }

    private static TextElement line() {
        final TextElement t = new TextElement();
        t.textStyle(s -> s.textWrap(TextWrap.WRAP).adaptiveHeight(true)).layout(l -> l.widthPercent(100));
        return t;
    }

    private void show(@Nullable final SpellMoment.Moment moment) {
        editor.showAlone(moment);
        look();
    }

    /** Says how things stand. Heddle is asked only where the project is another than the last time. */
    void look() {
        if (!(editor.getCurrentProject() instanceof final SpellProject project) || editor.runtime == null) {
            asked = null;
            place.setText(Component.translatable(editor.getCurrentProject() == null ? "gobo.nothing_open" : "gobo.no_spell"));
            verdict.setText(Component.empty());
            shown.setText(Component.empty());
            return;
        }
        final CompoundTag now = project.serializeNBT(Platform.getFrozenRegistry());
        if (!now.equals(asked)) {
            asked = now;
            refusal = HeddleClientApi.spellFiles().refusal(now);
        }
        place.setText(where(editor.getCurrentProjectFile()));
        verdict.setText(refusal.<Component>map(why -> Component.translatable("gobo.plays_not", why).withStyle(ChatFormatting.RED)).orElseGet(() -> Component.translatable("gobo.plays").withStyle(ChatFormatting.GREEN)));
        final SpellMoment.Moment alone = SpellMoment.shownAlone(editor.runtime);
        shown.setText(alone == null ? Component.translatable("gobo.preview.all") : Component.translatable("gobo.preview.alone", alone.name()));
    }

    private static MutableComponent where(@Nullable final File file) {
        if (file == null) return Component.translatable("gobo.file.unsaved").withStyle(ChatFormatting.YELLOW);
        final Places places = SpellEditor.places();
        final DataResult<ResourceLocation> id = places.id(file.toPath());
        if (id.isError()) return Component.translatable(id.error().orElseThrow().message(), places.folder()).withStyle(ChatFormatting.YELLOW);
        return Component.translatable(file.exists() ? "gobo.file" : "gobo.file.unsaved_as", id.getOrThrow().toString());
    }
}
