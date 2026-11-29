package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class PersonalDashboardScreen extends Screen {
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int GOLD = 0xffe9bb6b;
    private static final int DIVIDER = 0xff637c69;
    private static final int CARD = 0xff20352c;
    private final Screen parent;
    private int left;
    private int right;
    private int top;
    private int backY;

    PersonalDashboardScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(326, width - 16);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = Math.max(4, (height - 186) / 2);
        backY = Math.min(top + 160, height - 24);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, backY, panelWidth, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public Component getNarrationMessage() {
        var payload = FrontierDashboardClient.latest();
        var personal = payload == null ? null : payload.individual();
        return personal == null ? title.copy().append(". ").append(label("inactive"))
            : title.copy().append(". ").append(personal.stage()).append(". ")
                .append(label("fxp", format(personal.earned()))).append(". ")
                .append(label("reach_blocks", format(personal.reach()), format(personal.reach())));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, right, top + 19, DIVIDER);
        var payload = FrontierDashboardClient.latest();
        var personal = payload == null ? null : payload.individual();
        if (personal == null) {
            line(graphics, label("inactive"), top + 34, MUTED);
        } else {
            int center = (left + right) / 2;
            int summaryBottom = top + 72;
            graphics.fill(left, top + 26, right, summaryBottom, CARD);
            graphics.fill(left, top + 26, left + 2, summaryBottom, GOLD);
            graphics.fill(center, top + 34, center + 1, summaryBottom - 8, DIVIDER);
            text(graphics, Component.literal(personal.stage()), left + 10, center - 5, top + 35, GOLD);
            text(graphics, label("fxp", format(personal.earned())), left + 10, center - 5, top + 53, TEXT);
            text(graphics, label("reach"), center + 10, right - 6, top + 35, MUTED);
            text(graphics, label("blocks", format(personal.reach()), format(personal.reach())),
                center + 10, right - 6, top + 53, TEXT);

            int sectionBottom = Math.min(top + 134, backY - 4);
            if (sectionBottom > top + 80) {
                graphics.fill(left, top + 80, right, sectionBottom, CARD);
            }
            if (personal.nextReach() > 0) {
                line(graphics, label("next", format(personal.nextReach()), format(personal.nextReach())), top + 87, GOLD);
                if (top + 112 < backY - 5) {
                    int barWidth = right - left - 20;
                    int completed = (int) (barWidth * ((double) personal.earned() / personal.nextXp()));
                    graphics.fill(left + 10, top + 105, right - 10, top + 111, 0xff12201c);
                    if (completed > 0) {
                        graphics.fill(left + 10, top + 105, left + 10 + completed, top + 111, 0xff57c298);
                    }
                }
                line(graphics, label("remaining", format(personal.nextXp() - personal.earned()), format(personal.nextXp())),
                    top + 118, MUTED);
            } else {
                line(graphics, label("max"), top + 87, GOLD);
            }
            var overview = payload.overview();
            line(graphics, label("origin", format(overview.originX()), format(overview.originZ())), top + 141, MUTED);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int y, int color) {
        text(graphics, value, left + 10, right - 6, y, color);
    }

    private void text(GuiGraphicsExtractor graphics, Component value, int x, int end, int y, int color) {
        if (y + 10 <= backY - 3) {
            graphics.enableScissor(x, y, end, y + 10);
            graphics.text(font, value, x, y, color);
            graphics.disableScissor();
        }
    }

    private static Component label(String id, Object... values) {
        return Component.translatable("frontierunbound.individual." + id, values);
    }
}
