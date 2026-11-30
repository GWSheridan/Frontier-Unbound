package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import java.util.List;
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
    private static final int PAGE_SIZE = 5;
    private final Screen parent;
    private int left;
    private int top;
    private int panelWidth;
    private int page;
    private Button previous;
    private Button next;

    WorldChallengesScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(366, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 236) / 2);
        int buttonWidth = (panelWidth - 16) / 3;
        int buttonsY = Math.min(top + 212, height - 24);
        previous = addRenderableWidget(Button.builder(label("previous"), button -> turnPage(-1))
            .bounds(left, buttonsY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds((width - buttonWidth) / 2, buttonsY, buttonWidth, 20).build());
        next = addRenderableWidget(Button.builder(label("next"), button -> turnPage(1))
            .bounds(left + panelWidth - buttonWidth, buttonsY, buttonWidth, 20).build());
        updatePager();
    }

    @Override
    public void tick() {
        updatePager();
    }

    private void turnPage(int amount) {
        page += amount;
        updatePager();
    }

    private void updatePager() {
        var payload = FrontierDashboardClient.latest();
        int pages = pageCount(payload == null ? 0 : payload.challenges().size() + payload.customChallenges().size());
        page = Math.clamp(page, 0, pages - 1);
        previous.visible = next.visible = pages > 1;
        previous.active = page > 0;
        next.active = page + 1 < pages;
    }

    private static int pageCount(int size) {
        return Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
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
        var challenges = payload == null ? List.<WorldChallenge.Status>of() : payload.challenges();
        var custom = payload == null ? List.<CustomWorldChallenge.Status>of() : payload.customChallenges();
        int size = challenges.size() + custom.size();
        if (size == 0) {
            graphics.centeredText(font, label("empty"), width / 2, top + 90, TEXT);
        } else {
            int pages = pageCount(size);
            if (pages > 1) {
                var number = label("page", page + 1, pages);
                graphics.text(font, number, left + panelWidth - font.width(number), top + 15, MUTED);
            }
            int start = page * PAGE_SIZE;
            for (int i = start; i < Math.min(start + PAGE_SIZE, size); i++) {
                int y = top + 28 + (i - start) * ROW_HEIGHT;
                boolean hovered = mouseX >= left && mouseX < left + panelWidth && mouseY >= y && mouseY < y + ROW_HEIGHT - 3;
                if (i < challenges.size()) {
                    var status = challenges.get(i);
                    String key = status.challenge().id();
                    drawChallenge(graphics, y, label(key + ".title"), label(key + ".description"), status.count(), status.rule());
                    if (hovered) {
                        drawHint(graphics, status.challenge(), mouseX, mouseY);
                    }
                } else {
                    var status = custom.get(i - challenges.size());
                    var definition = status.definition();
                    var description = Component.literal(definition.description());
                    drawChallenge(graphics, y, Component.literal(definition.name()), description, status.count(), definition.rule());
                    if (hovered) {
                        graphics.setTooltipForNextFrame(description, mouseX, mouseY);
                    }
                }
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawHint(GuiGraphicsExtractor graphics, WorldChallenge challenge, int x, int y) {
        switch (challenge) {
            case WORKSHOPS -> {
                var workstations = WorldChallenge.WORKSTATION_IDS.stream()
                    .<Component>map(id -> Component.translatable("block." + id.replace(':', '.')))
                    .toList();
                graphics.setComponentTooltipForNextFrame(font, workstations, x, y);
            }
            case WAYSTONES, LAMPS, BRIDGES, COPPER_SEAL ->
                graphics.setTooltipForNextFrame(label(challenge.id() + ".hint"), x, y);
            default -> {
            }
        }
    }

    private void drawChallenge(GuiGraphicsExtractor graphics, int y, Component title, Component description,
                               int progress, WorldChallenge.Rule rule) {
        int x = left + 8;
        int right = left + panelWidth - 8;
        boolean complete = progress == rule.target();
        int color = complete ? COMPLETE : GOLD;
        graphics.fill(left, y, left + panelWidth, y + ROW_HEIGHT - 3, 0xff23362e);
        var count = label("progress", format(progress), format(rule.target()));
        drawFitted(graphics, title, x, y + 4, right - x - font.width(count) - 6, color);
        graphics.text(font, count, right - font.width(count), y + 4, color);
        var reward = complete
            ? (rule.xp() > 0 ? label("earned", format(rule.xp())) : label("complete"))
            : (rule.xp() > 0 ? label("reward", format(rule.xp())) : CommonComponents.EMPTY);
        drawFitted(graphics, description, x, y + 15, right - x - font.width(reward) - 6, TEXT);
        graphics.text(font, reward, right - font.width(reward), y + 15, complete ? COMPLETE : MUTED);
        FrontierProgressHud.bar(graphics, x, y + 26, right - x, (double) progress / rule.target());
    }

    private void drawFitted(GuiGraphicsExtractor graphics, Component label, int x, int y, int space, int color) {
        if (space <= 0) {
            return;
        }
        if (font.width(label) <= space) {
            graphics.text(font, label, x, y, color);
            return;
        }
        int available = space - font.width("…");
        if (available >= 0) {
            String clipped = font.plainSubstrByWidth(label.getString(), available) + "…";
            graphics.text(font, Component.literal(clipped), x, y, color);
        }
    }

    private static Component label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.challenge." + key, arguments);
    }
}
