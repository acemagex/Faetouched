package dev.acemagex.knack.api.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

/** Where to draw one knack's element: its query, the frame's graphics and time, and the top-left corner. Since 0.1.0. */
public record KnackHudFrame<S>(KnackHudQuery<S> query, GuiGraphics graphics, DeltaTracker delta, int x, int y) { }
