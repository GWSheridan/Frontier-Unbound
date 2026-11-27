package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.progression.SurveyUpgrade;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;
import static io.github.gwsheridan.frontierunbound.client.NexusScreen.label;

final class SurveyUpgradeScreen extends Screen {
    private final NexusScreen parent;
    private int left;
    private int top;
    private int panelWidth;
    private Button purchase;
    private long quotedCost;
    private int pendingTicks;

    SurveyUpgradeScreen(NexusScreen parent) {
        super(label("upgrades"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(312, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 190) / 2);
        int half = (panelWidth - 6) / 2;
        purchase = addRenderableWidget(Button.builder(label("review"), button -> purchase())
            .bounds(left, top + 160, half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left + half + 6, top + 160, panelWidth - half - 6, 20).build());
        tick();
    }

    @Override
    public void tick() {
        if (pendingTicks > 0) {
            pendingTicks--;
        }
        var data = FrontierDashboardClient.latest();
        var survey = data == null ? null : data.survey();
        purchase.active = pendingTicks == 0 && canPurchase(data);
        if (!purchase.active || quotedCost != survey.definition().price()) {
            quotedCost = 0;
        }
        purchase.setMessage(label(quotedCost == 0 ? "review" : "confirm"));
    }

    private static boolean canPurchase(FrontierDashboardPayload data) {
        return data != null && data.survey() != null && data.survey().status() == SurveyUpgrade.Status.AVAILABLE
            && data.overview().spendable() >= data.survey().definition().price() && FrontierDashboardClient.hasCommand("upgrade");
    }

    private void purchase() {
        var data = FrontierDashboardClient.latest();
        if (!canPurchase(data)) {
            return;
        }
        long currentCost = data.survey().definition().price();
        if (quotedCost != currentCost) {
            quotedCost = currentCost;
            purchase.setMessage(label("confirm"));
            return;
        }
        minecraft.getConnection().sendCommand("frontier upgrade " + SurveyUpgrade.ID + " " + quotedCost);
        quotedCost = 0;
        pendingTicks = 40;
        purchase.active = false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, NexusScreen.BACKGROUND);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 6, NexusScreen.GOLD);
        graphics.fill(left, top + 25, left + panelWidth, top + 152, NexusScreen.PANEL);
        drawLine(graphics, label("expansion"), top + 34, NexusScreen.MUTED);
        drawLine(graphics, label("survey_lines"), top + 48, NexusScreen.GOLD);
        var data = FrontierDashboardClient.latest();
        var survey = data == null ? null : data.survey();
        if (survey != null) {
            var definition = survey.definition();
            drawLine(graphics, label("discount", definition.discountPercent()), top + 66, NexusScreen.TEXT);
            if (survey.status() != SurveyUpgrade.Status.WRONG_MODE) {
                drawLine(graphics, label("chunk_prices", format(survey.standardCost()),
                    format(definition.discountedCost(survey.standardCost()))), top + 87, NexusScreen.TEXT);
            }
            drawLine(graphics, label("purchase_price", format(definition.price()), format(data.overview().spendable())),
                top + 102, NexusScreen.MUTED);
            drawLine(graphics, status(data, survey), top + 123, NexusScreen.GOLD);
        } else {
            drawLine(graphics, label("inactive"), top + 78, NexusScreen.TEXT);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private Component status(FrontierDashboardPayload data, FrontierDashboardPayload.Survey survey) {
        if (survey.status() != SurveyUpgrade.Status.AVAILABLE) {
            return label(survey.status().name().toLowerCase(Locale.ROOT));
        }
        if (pendingTicks > 0) {
            return label("pending");
        }
        if (quotedCost > 0) {
            return label("confirm_detail", format(quotedCost));
        }
        if (!FrontierDashboardClient.hasCommand("upgrade")) {
            return label("permission");
        }
        return label(data.overview().spendable() < survey.definition().price() ? "insufficient" : "available");
    }

    private void drawLine(GuiGraphicsExtractor graphics, Component text, int y, int color) {
        for (var line : font.split(text, panelWidth - 18)) {
            graphics.text(font, line, left + 9, y, color, false);
            y += 10;
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
