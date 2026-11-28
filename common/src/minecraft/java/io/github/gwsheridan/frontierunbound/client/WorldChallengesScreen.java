package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

final class WorldChallengesScreen extends Screen {
    private static final int TEXT = 0xfff5e8c5;
    private static final int GOLD = 0xffe9bb6b;
    private static final int MUTED = 0xffc4d8ca;
    private static final int COMPLETE = 0xffaed898;
    private static final int ROW_HEIGHT = 36;
    private final Screen parent;
    private int left;
    private int top;
    private int panelWidth;

    WorldChallengesScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(366, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 236) / 2);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, Math.min(top + 212, height - 24), panelWidth, 20).build());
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
        graphics.centeredText(font, title, width / 2, top + 2, GOLD);
        graphics.centeredText(font, label("shared"), width / 2, top + 15, MUTED);
        var payload = FrontierDashboardClient.latest();
        if (payload == null || payload.overview() == null || payload.challenges().isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 90, TEXT);
        } else {
            int y = top + 28;
            for (var status : payload.challenges()) {
                drawChallenge(graphics, y, status);
                y += ROW_HEIGHT;
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawChallenge(GuiGraphicsExtractor graphics, int y, WorldChallenge.Status status) {
        var key = status.challenge().id();
        int x = left + 8;
        int right = left + panelWidth - 8;
        int color = status.complete() ? COMPLETE : GOLD;
        graphics.fill(left, y, left + panelWidth, y + ROW_HEIGHT - 3, 0xff23362e);
        graphics.text(font, label(key + ".title"), x, y + 4, color);
        var count = label("progress", format(status.count()), format(status.rule().target()));
        graphics.text(font, count, right - font.width(count), y + 4, color);
        graphics.text(font, label(key + ".description"), x, y + 15, TEXT);
        var reward = status.complete()
            ? (status.rule().xp() > 0 ? label("earned", format(status.rule().xp())) : label("complete"))
            : (status.rule().xp() > 0 ? label("reward", format(status.rule().xp())) : CommonComponents.EMPTY);
        graphics.text(font, reward, right - font.width(reward), y + 15, status.complete() ? COMPLETE : MUTED);
        FrontierProgressHud.bar(graphics, x, y + 26, right - x, (double) status.count() / status.rule().target());
    }

    private static Component label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.challenge." + key, arguments);
    }
}
