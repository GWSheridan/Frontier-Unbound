package io.github.gwsheridan.frontierunbound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class OverlayPlacement {
    private OverlayPlacement() {
    }

    static void render(GuiGraphicsExtractor graphics, OverlaySettings settings, int left, int top, int width,
                       int height, int margin, int cardWidth, int cardHeight, Runnable draw) {
        int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        int wantedPixels = Math.max(1, Math.round(guiScale * settings.scale() / 100.0f));
        int safeWidth = Math.max(1, width - 2 * margin);
        int safeHeight = Math.max(1, height - 2 * margin);
        int fittingPixels = Math.min(safeWidth * guiScale / cardWidth, safeHeight * guiScale / cardHeight);
        if (fittingPixels == 0) {
            return;
        }
        // Each glyph unit covers an integer number of framebuffer pixels at any configured size.
        float scale = Math.min(wantedPixels, fittingPixels) / (float) guiScale;
        int x = left + margin + Math.round((safeWidth - cardWidth * scale) * settings.horizontal() / 100);
        int y = top + margin + Math.round((safeHeight - cardHeight * scale) * settings.vertical() / 100);
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(scale, scale);
            draw.run();
        } finally {
            pose.popMatrix();
        }
    }
}
