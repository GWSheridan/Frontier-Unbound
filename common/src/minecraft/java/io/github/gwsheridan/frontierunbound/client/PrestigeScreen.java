package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress;
import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Rank;
import io.github.gwsheridan.frontierunbound.progression.PrestigeProgress.Status;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class PrestigeScreen extends Screen {
    private final Screen parent;
    private int left;
    private int right;
    private int top;
    private int actions;
    private Button claim;

    PrestigeScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panel = Math.min(336, width - 16);
        left = (width - panel) / 2;
        right = left + panel;
        top = Math.max(4, (height - 162) / 2);
        actions = Math.min(top + 136, height - 24);
        int half = (panel - 6) / 2;
        claim = addRenderableWidget(Button.builder(label("claim", rankName(Rank.WORLD_EXPLORER)), button -> {
            var view = view();
            var connection = minecraft.getConnection();
            if (view != null && view.status() == Status.READY && connection != null) {
                connection.sendCommand("frontier prestige claim " + view.rank().id());
            }
        }).bounds(left, actions, half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left + half + 6, actions, panel - half - 6, 20).build());
        tick();
    }

    @Override
    public void tick() {
        var view = view();
        claim.active = view != null && view.status() == Status.READY && minecraft.getConnection() != null;
        Rank rank = view == null ? Rank.WORLD_EXPLORER : view.rank();
        claim.setMessage(view != null && view.status() == Status.CLAIMED ? label("claimed") : label("claim", rankName(rank)));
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
        graphics.fill(0, 0, width, height, NexusScreen.BACKGROUND);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 4, NexusScreen.GOLD);
        graphics.fill(left, top + 18, right, top + 19, 0xff637c69);
        var view = view();
        int bottom = Math.min(top + 118, actions - 5);
        if (bottom > top + 26) {
            graphics.fill(left, top + 26, right, bottom, NexusScreen.PANEL);
            graphics.fill(left, top + 26, left + 2, bottom, NexusScreen.GOLD);
        }
        if (view == null) {
            line(graphics, label("inactive"), top + 52, NexusScreen.TEXT);
        } else {
            line(graphics, rankName(view.rank()), top + 35, NexusScreen.GOLD);
            line(graphics, status(view), top + 52, NexusScreen.TEXT);
            boolean counts = view.status() == Status.COLLECTING || view.status() == Status.READY || view.status() == Status.CLAIMED;
            if (counts) {
                line(graphics, label("xp", format(view.earned()), format(view.required())), top + 70, NexusScreen.MUTED);
                if (top + 109 < actions - 3) {
                    int span = right - left - 20;
                    double ratio = view.status() == Status.CLAIMED || view.required() == 0 ? 1
                        : Math.min(1, (double) view.earned() / view.required());
                    int filled = (int) (span * ratio);
                    graphics.fill(left + 10, top + 102, right - 10, top + 109, NexusScreen.BACKGROUND);
                    if (filled > 0) {
                        graphics.fill(left + 10, top + 102, left + 10 + filled, top + 109, 0xff57c298);
                    }
                }
            } else if (view.status() == Status.NEEDS_UNBOUND) {
                line(graphics, label("after_unbound", format(view.required())), top + 70, NexusScreen.MUTED);
            }
            if (view.earnedRank() != null && view.status() != Status.CLAIMED) {
                line(graphics, label("current_rank", rankName(view.earnedRank())), top + 86, NexusScreen.MUTED);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int y, int color) {
        if (y + 10 < actions - 3) {
            graphics.enableScissor(left + 10, y, right - 5, y + 10);
            graphics.text(font, value, left + 10, y, color);
            graphics.disableScissor();
        }
    }

    private static Component status(PrestigeProgress.View view) {
        return label(switch (view.status()) {
            case DISABLED -> "disabled";
            case NEEDS_UNBOUND -> "needs_unbound";
            case COLLECTING -> "collecting";
            case READY -> "ready";
            case CLAIMED -> "rank_earned";
        });
    }

    private static PrestigeProgress.View view() {
        var payload = FrontierDashboardClient.latest();
        return payload == null ? null : payload.prestige();
    }

    private static Component label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.prestige." + key, arguments);
    }

    private static Component rankName(Rank rank) {
        return label(rank.id());
    }
}
