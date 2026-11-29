package io.github.gwsheridan.frontierunbound.client;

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
        int pages = pageCount(challenges().size());
        page = Math.clamp(page, 0, pages - 1);
        previous.visible = next.visible = pages > 1;
        previous.active = page > 0;
        next.active = page + 1 < pages;
    }

    private static int pageCount(int size) {
        return Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private static List<WorldChallenge.Status> challenges() {
        var payload = FrontierDashboardClient.latest();
        return payload == null ? List.of() : payload.challenges();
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
        var challenges = challenges();
        if (challenges.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 90, TEXT);
        } else {
            int pages = pageCount(challenges.size());
            if (pages > 1) {
                var number = label("page", page + 1, pages);
                graphics.text(font, number, left + panelWidth - font.width(number), top + 15, MUTED);
            }
            int start = page * PAGE_SIZE;
            for (int i = start; i < Math.min(start + PAGE_SIZE, challenges.size()); i++) {
                int y = top + 28 + (i - start) * ROW_HEIGHT;
                var status = challenges.get(i);
                drawChallenge(graphics, y, status);
                if (mouseX >= left && mouseX < left + panelWidth && mouseY >= y && mouseY < y + ROW_HEIGHT - 3) {
                    if (status.challenge() == WorldChallenge.WORKSHOPS) {
                        var workstations = WorldChallenge.WORKSTATION_IDS.stream()
                            .<Component>map(id -> Component.translatable("block." + id.replace(':', '.')))
                            .toList();
                        graphics.setComponentTooltipForNextFrame(font, workstations, mouseX, mouseY);
                    } else if (status.challenge() == WorldChallenge.WAYSTONES) {
                        graphics.setTooltipForNextFrame(label("waystone_network.hint"), mouseX, mouseY);
                    } else if (status.challenge() == WorldChallenge.LAMPS) {
                        graphics.setTooltipForNextFrame(label("lamp_network.hint"), mouseX, mouseY);
                    } else if (status.challenge() == WorldChallenge.BRIDGES) {
                        graphics.setTooltipForNextFrame(label("bridge_crew.hint"), mouseX, mouseY);
                    } else if (status.challenge() == WorldChallenge.COPPER_SEAL) {
                        graphics.setTooltipForNextFrame(label("copper_seal.hint"), mouseX, mouseY);
                    }
                }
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
