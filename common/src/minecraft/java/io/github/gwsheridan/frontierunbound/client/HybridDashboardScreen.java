package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

import io.github.gwsheridan.frontierunbound.progression.HybridProgress;
import io.github.gwsheridan.frontierunbound.progression.HybridProgress.Reward;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class HybridDashboardScreen extends Screen {
    private static final int GOLD = 0xffe9bb6b;
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int CARD = 0xff20352c;

    private final Screen parent;
    private final Map<Reward, Button> claims = new EnumMap<>(Reward.class);
    private int left;
    private int right;
    private int top;
    private int rewardStart;
    private int rowHeight;
    private int backY;

    HybridDashboardScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(356, width - 16);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = Math.max(4, (height - 226) / 2);
        backY = Math.min(top + 200, height - 24);
        rewardStart = top + 87;
        rowHeight = Math.clamp((backY - rewardStart - 3) / Reward.ALL.size(), 22, 36);
        claims.clear();
        for (var reward : Reward.ALL) {
            int y = rewardStart + reward.ordinal() * rowHeight;
            var button = addRenderableWidget(Button.builder(label("claim"), value -> claim(reward))
                .bounds(right - 86, y + (rowHeight - 20) / 2 - 1, 80, 20).build());
            button.visible = y + 20 < backY;
            claims.put(reward, button);
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, backY, panelWidth, 20).build());
        refreshButtons();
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
    public void tick() {
        refreshButtons();
    }

    private void refreshButtons() {
        var view = view();
        for (var row : claims.entrySet()) {
            var reward = row.getKey();
            var button = row.getValue();
            boolean claimed = view != null && view.claimed(reward);
            boolean ready = view != null && view.claimable(reward);
            button.active = ready && minecraft.getConnection() != null;
            button.setMessage(claimed ? label("claimed") : ready ? label("claim") : label("threshold", format(reward.requirement())));
        }
    }

    private void claim(Reward reward) {
        var view = view();
        var connection = minecraft.getConnection();
        if (view != null && view.claimable(reward) && connection != null) {
            connection.sendCommand("frontier hybrid claim " + reward.id());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, right, top + 19, 0xff637c69);
        var payload = FrontierDashboardClient.latest();
        if (payload == null || payload.hybrid() == null) {
            line(graphics, label("inactive"), left + 10, right - 5, top + 35, MUTED);
        } else {
            var overview = payload.overview();
            int center = (left + right) / 2;
            graphics.fill(left, top + 25, right, top + 68, CARD);
            graphics.fill(left, top + 25, left + 2, top + 68, GOLD);
            graphics.fill(center, top + 30, center + 1, top + 63, 0xff637c69);
            line(graphics, label("world", overview.stage()), left + 10, center - 5, top + 32, GOLD);
            line(graphics, label("world_fxp", format(overview.earned())), left + 10, center - 5, top + 48, TEXT);
            String share = String.format(Locale.ROOT, "%.1f%%", overview.earned() == 0 ? 0 : payload.contribution() * 100D / overview.earned());
            line(graphics, label("your_contributions"), center + 10, right - 5, top + 32, GOLD);
            line(graphics, label("contributed", format(payload.contribution()), share), center + 10, right - 5, top + 48, TEXT);
            line(graphics, label("rewards", format(payload.hybrid().earned())), left + 10, right - 5, top + 74, GOLD);
            for (var reward : Reward.ALL) {
                int y = rewardStart + reward.ordinal() * rowHeight;
                int bottom = Math.min(y + rowHeight - 2, backY - 3);
                if (bottom <= y + 15) {
                    break;
                }
                graphics.fill(left, y, right, bottom, CARD);
                line(graphics, label(reward.id() + ".name"), left + 10, right - 90, y + 5, TEXT);
                if (bottom >= y + 27) {
                    line(graphics, label(reward.id() + ".detail"), left + 10, right - 90, y + 17, MUTED);
                }
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int start, int end, int y, int color) {
        if (y + 10 < backY && end > start) {
            graphics.enableScissor(start, y, end, y + 10);
            graphics.text(font, value, start, y, color);
            graphics.disableScissor();
        }
    }

    private static HybridProgress.View view() {
        var payload = FrontierDashboardClient.latest();
        return payload == null ? null : payload.hybrid();
    }

    private static Component label(String id, Object... values) {
        return Component.translatable("frontierunbound.hybrid." + id, values);
    }
}
