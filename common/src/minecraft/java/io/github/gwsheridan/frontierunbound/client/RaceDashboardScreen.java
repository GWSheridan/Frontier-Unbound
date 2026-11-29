package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

import io.github.gwsheridan.frontierunbound.progression.CompetitiveProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class RaceDashboardScreen extends Screen {
    private static final int GOLD = 0xffe9bb6b;
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int CARD = 0xff20352c;
    private final Screen parent;
    private int left;
    private int right;
    private int top;
    private int backY;

    RaceDashboardScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(326, width - 16);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = Math.max(4, (height - 212) / 2);
        backY = Math.min(top + 188, height - 24);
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
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        var payload = FrontierDashboardClient.latest();
        var race = payload == null ? null : payload.competition();
        graphics.centeredText(font, race == null ? title : label(race.format().id()), width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, right, top + 19, 0xff637c69);
        if (race == null) {
            line(graphics, label("inactive"), top + 35, MUTED);
        } else {
            drawProgress(graphics, race);
            drawStandings(graphics, race);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawProgress(GuiGraphicsExtractor graphics, CompetitiveProgress.View race) {
        graphics.fill(left, top + 25, right, top + 84, CARD);
        graphics.fill(left, top + 25, left + 2, top + 84, GOLD);
        if (race.format() == CompetitiveProgress.Format.TEAMS && race.entrant().isEmpty()) {
            line(graphics, label("join"), top + 35, GOLD);
            line(graphics, label("join_hint"), top + 52, MUTED);
            return;
        }
        var name = race.entrant().isEmpty() ? label("you") : Component.literal(race.entrant());
        var rank = race.rank() == 0 ? label("unranked") : label("rank", format(race.rank()));
        line(graphics, label("entrant", name, rank), top + 34, GOLD);
        line(graphics, label("territory", format(race.area()), format(race.earned())), top + 50, TEXT);
        line(graphics, race.nextXp() == 0 ? label("max") : label("next", format(race.nextXp() - race.earned())), top + 66, MUTED);
    }

    private void drawStandings(GuiGraphicsExtractor graphics, CompetitiveProgress.View race) {
        line(graphics, label("standings"), top + 94, GOLD);
        if (race.leaders().isEmpty()) {
            line(graphics, label("empty"), top + 110, MUTED);
            return;
        }
        int scoreX = right - Math.min(146, (right - left) / 2);
        text(graphics, label("area"), scoreX, right - 5, top + 94, MUTED);
        int shown = Math.min(5, race.leaders().size());
        for (int index = 0; index < shown; index++) {
            int rowY = top + 109 + index * 14;
            if (rowY + 13 > backY - 3) {
                break;
            }
            var row = race.leaders().get(index);
            graphics.fill(left, rowY, right, rowY + 13, index % 2 == 0 ? CARD : 0xff192c25);
            text(graphics, label("standing", format(row.rank()), row.name()), left + 10, scoreX - 4, rowY + 2, TEXT);
            text(graphics, Component.literal(format(row.area())), scoreX, right - 5, rowY + 2, TEXT);
        }
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int y, int color) {
        text(graphics, value, left + 10, right - 5, y, color);
    }

    private void text(GuiGraphicsExtractor graphics, Component value, int x, int end, int y, int color) {
        if (y + 10 <= backY - 3) {
            graphics.enableScissor(x, y, end, y + 10);
            graphics.text(font, value, x, y, color);
            graphics.disableScissor();
        }
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("frontierunbound.competitive." + key, args);
    }
}
