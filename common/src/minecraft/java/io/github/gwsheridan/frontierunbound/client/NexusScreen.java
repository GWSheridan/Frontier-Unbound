package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.NexusBlock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class NexusScreen extends Screen {
    static final int BACKGROUND = 0xff12201c;
    static final int PANEL = 0xff23362e;
    static final int GOLD = 0xffe9bb6b;
    static final int TEXT = 0xfff5e8c5;
    static final int MUTED = 0xffc4d8ca;
    private final ItemStack icon = new ItemStack(NexusBlock.item());
    private int left;
    private int top;
    private int panelWidth;
    private Button territory;
    private Button upgrades;

    NexusScreen() {
        super(Component.translatable("block.frontierunbound.nexus_basic"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(282, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 174) / 2);
        int half = (panelWidth - 6) / 2;
        addRenderableWidget(Button.builder(label("dashboard"), button -> minecraft.gui.setScreen(new DashboardScreen(this)))
            .bounds(left, top + 100, half, 20).build());
        territory = addRenderableWidget(Button.builder(label("territory"), button -> openTerritory())
            .bounds(left + half + 6, top + 100, panelWidth - half - 6, 20).build());
        upgrades = addRenderableWidget(Button.builder(label("upgrades"), button ->
            minecraft.gui.setScreen(new SurveyUpgradeScreen(this)))
            .bounds(left, top + 125, panelWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(left, top + 150, panelWidth, 20).build());
        tick();
    }

    @Override
    public void tick() {
        var overview = FrontierDashboardClient.overview();
        territory.active = overview != null && (overview.bounds() != null || overview.chunkMap() != null);
        upgrades.active = overview != null;
    }

    private void openTerritory() {
        var overview = FrontierDashboardClient.overview();
        if (overview != null && overview.chunkMap() != null) {
            minecraft.gui.setScreen(new ChunkMapScreen(this));
        } else if (overview != null && overview.bounds() != null) {
            minecraft.gui.setScreen(new TerritoryScreen(this));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, BACKGROUND);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 6, GOLD);
        graphics.fill(left, top + 27, left + panelWidth, top + 89, PANEL);
        graphics.item(icon, width / 2 - 8, top + 35);
        var overview = FrontierDashboardClient.overview();
        var summary = overview == null ? label("inactive") : label("stage", overview.stage());
        graphics.centeredText(font, summary, width / 2, top + 59, TEXT);
        if (overview != null) {
            graphics.centeredText(font, label("balance", FrontierDashboardClient.format(overview.spendable())),
                width / 2, top + 73, MUTED);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static Component label(String key, Object... args) {
        return Component.translatable("frontierunbound.nexus." + key, args);
    }
}
