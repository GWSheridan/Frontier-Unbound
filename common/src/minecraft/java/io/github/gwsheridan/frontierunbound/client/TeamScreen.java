package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class TeamScreen extends Screen {
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int GOLD = 0xffe9bb6b;
    private final Screen parent;
    private int left;
    private int right;
    private int top;

    TeamScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panel = Math.min(326, width - 16);
        left = (width - panel) / 2;
        right = left + panel;
        top = Math.max(4, (height - 204) / 2);
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, Math.min(top + 181, height - 24), panel, 20).build());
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
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, right, top + 19, 0xff637c69);
        var payload = FrontierDashboardClient.latest();
        var team = payload == null ? null : payload.team();
        if (team == null) {
            line(graphics, label("inactive"), top + 35, MUTED);
        } else {
            graphics.fill(left, top + 25, right, top + 105, 0xff20352c);
            graphics.fill(left, top + 25, left + 2, top + 105, 0xffb78a4f);
            if (team.id().isEmpty()) {
                line(graphics, label("public"), top + 35, GOLD);
                line(graphics, label("reach", format(team.reach()), format(team.reach())), top + 50, TEXT);
                line(graphics, team.invites().isEmpty() ? label("create")
                    : label("invitations", String.join(", ", team.invites())), top + 67, MUTED);
                if (!team.invites().isEmpty()) {
                    line(graphics, label("accept", team.invites().getFirst()), top + 82, MUTED);
                }
            } else {
                line(graphics, label("roster", team.id(), label(team.owner() ? "owner" : "member"), team.members()), top + 35, GOLD);
                line(graphics, label("stage_reach", team.stage(), format(team.reach()), format(team.reach())), top + 50, TEXT);
                line(graphics, label("earnings", format(team.earned()), format(team.contribution())), top + 66, MUTED);
                line(graphics, team.nextXp() == 0 ? label("max") : label("next", format(team.nextXp())), top + 82, MUTED);
            }
            line(graphics, label("standings"), top + 115, GOLD);
            if (team.leaderboard().isEmpty()) {
                line(graphics, label("empty"), top + 132, MUTED);
            }
            int rows = Math.min(3, team.leaderboard().size());
            for (int index = 0; index < rows; index++) {
                var row = team.leaderboard().get(index);
                int rowY = top + 128 + index * 14;
                graphics.fill(left, rowY, right, rowY + 13, index % 2 == 0 ? 0xff20352c : 0xff192c25);
                line(graphics, label("standing", index + 1, row.id(), format(row.earned()),
                    format(row.reach()), format(row.reach())), rowY + 2, TEXT);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int y, int color) {
        if (y + 10 <= Math.min(top + 179, height - 26)) {
            graphics.enableScissor(left + 9, y, right - 5, y + 10);
            graphics.text(font, value, left + 9, y, color);
            graphics.disableScissor();
        }
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("frontierunbound.team." + key, args);
    }
}
