package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import static io.github.gwsheridan.frontierunbound.client.DashboardScreen.label;
import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

public final class FrontierProgressHud {
    private static final int CARD_HEIGHT = 46;
    private static final ProgressOverview PREVIEW =
        new ProgressOverview("Origins", Difficulty.NORMAL, 3, 0, 0, 2, 2, 5, 6, "Survival", 120,
            3, null, 3, false, null, null);

    private FrontierProgressHud() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        if (Minecraft.getInstance().gui.screen() != null) {
            return;
        }
        var settings = OverlaySettings.current(OverlaySettings.Kind.HUD);
        if (settings.enabled()) {
            var data = FrontierDashboardClient.latest();
            if (data != null && data.overview() != null) {
                draw(graphics, settings, data.overview(), 0, 0, graphics.guiWidth(), graphics.guiHeight(), 8);
            }
        }
    }

    static void preview(GuiGraphicsExtractor graphics, OverlaySettings settings, int x, int y, int width, int height) {
        draw(graphics, settings, PREVIEW, x, y, width, height, 4);
    }

    private static void draw(GuiGraphicsExtractor graphics, OverlaySettings settings, ProgressOverview overview,
                             int x, int y, int width, int height, int margin) {
        var font = Minecraft.getInstance().font;
        String territoryWidth = format(overview.width());
        var chunks = overview.chunkMap();
        var territory = chunks == null ? label("width", territoryWidth, format(overview.depth()))
            : chunks.territory().bootstrap() ? label("starting_column")
                : label("chunks_unlocked", format(chunks.size()), format(chunks.rules().maxChunks()));
        var xp = overview.nextWidth() == 0
            ? label("earned", format(overview.earned()))
            : overview.expansionReady() ? label("expansion_ready")
                : label("progress", format(overview.earned()), format(overview.expansionXp()));
        if (chunks != null) {
            xp = chunks.full() ? label("chunk_limit")
                : label("progress", format(overview.spendable()), format(chunks.cost()));
        }
        var displayedXp = xp;
        int cardWidth = Math.max(114, 16 + Math.max(font.width(territory), font.width(xp)));
        var stage = font.plainSubstrByWidth(overview.stage(), cardWidth - 16);
        OverlayPlacement.render(graphics, settings, x, y, width, height, margin, cardWidth, CARD_HEIGHT, () -> {
            graphics.fill(0, 0, cardWidth, CARD_HEIGHT, 0xff637c69);
            graphics.fill(1, 1, cardWidth - 1, CARD_HEIGHT - 1, 0xf51b2622);
            graphics.fill(0, 0, 2, CARD_HEIGHT, 0xffe9bb6b);
            graphics.text(font, stage, 8, 5, 0xfff5e8c5);
            graphics.text(font, territory, 8, 16, 0xffc4d8ca);
            graphics.text(font, displayedXp, 8, 27, 0xffc4d8ca);
            bar(graphics, 8, 39, cardWidth - 16, overview.expansionProgress());
        });
    }

    static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, double progress) {
        graphics.fill(x, y, x + width, y + 3, 0xff42574c);
        int filled = (int) (width * progress);
        if (filled > 0) {
            graphics.fill(x, y, x + filled, y + 3, 0xffe9bb6b);
        }
    }
}
