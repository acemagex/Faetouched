package net.faetouched.fixes.fix.patchouli;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import net.faetouched.fixes.FaetouchedFixes;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import vazkii.patchouli.common.book.BookRegistry;
import vazkii.patchouli.xplat.IXplatAbstractions;

/**
 * The pack's guide book, handed to Patchouli as a mod's own book. Patchouli reads the pages of a book in the pack's folder only
 * from that folder, and those of a mod's book from every resource pack, so only such a one can have pages that a script makes.
 *
 * <p>The title file lies outside {@code data/<mod>/patchouli_books}, where Patchouli would find it by itself and no switch would
 * hold it back. Its words are keys; the pack has the words.
 */
public final class GuideBook {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("faetouched", "guide");
    static final String TITLE_FILE = "/guide_book.json";

    private GuideBook() {
    }

    /** Patchouli gathers its books in its own setup, beside the other mods' threads: this waits until all are through. */
    public static void setup(IEventBus mods) {
        mods.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(GuideBook::add));
    }

    private static void add() {
        try (InputStream title = GuideBook.class.getResourceAsStream(TITLE_FILE)) {
            BookRegistry.INSTANCE.loadBook(IXplatAbstractions.INSTANCE.getModContainer(FaetouchedFixes.MOD_ID), ID, title, false);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FixesMixinPlugin.LOG.info("Faetouched Fixes: the guide book {} is in Patchouli", ID);
    }
}
