package dev.acemagex.cantrip.api;

import dev.acemagex.heddle.api.RuleReader;
import net.minecraft.resources.ResourceLocation;

/**
 * What a piece may ask while it reads its settings at load: which stats, elements, statuses and spells exist (every
 * file's ID is known before any body is read), and Heddle's reader for rules inside its settings.
 *
 * <p><b>Implemented by Cantrip only;</b> may gain methods in any release.
 */
public interface PieceReadEnv {

    boolean isStat(ResourceLocation id);

    boolean isElement(ResourceLocation id);

    boolean isStatus(ResourceLocation id);

    boolean isSpell(ResourceLocation id);

    RuleReader rules();
}
