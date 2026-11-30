package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.NexusBlock;
import io.github.gwsheridan.frontierunbound.progression.NexusTier;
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
    private final NexusTier tier;
    private final ItemStack icon;
    private int left;
    private int top;
    private int panelWidth;
    private Button territory;
    private Button upgrades;
    private Button prestige;

    NexusScreen(NexusTier tier) {
        super(Component.translatable("block.frontierunbound.nexus_" + tier.id()));
        this.tier = tier;
        this.icon = new ItemStack(NexusBlock.item(tier));
    }

    @Override
    protected void init() {
        boolean compact = height < 174 || width < 270;
        panelWidth = Math.min(282, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(2, (height - (compact ? 116 : 174)) / 2);
        int buttonHeight = compact ? 16 : 20;
        int firstButton = compact ? Math.min(top + 53, height - 58) : top + 100;
        int gap = compact ? 20 : 25;
        int half = (panelWidth - 6) / 2;
        addRenderableWidget(Button.builder(label(compact ? "dashboard_short" : "dashboard"), button ->
            minecraft.gui.setScreen(new DashboardScreen(this))).bounds(left, firstButton, half, buttonHeight).build());
        territory = addRenderableWidget(Button.builder(label(compact ? "territory_short" : "territory"), button -> openTerritory())
            .bounds(left + half + 6, firstButton, panelWidth - half - 6, buttonHeight).build());
        upgrades = addRenderableWidget(Button.builder(label("upgrades"), button ->
            minecraft.gui.setScreen(new UpgradeTreeScreen(this, tier)))
            .bounds(left, firstButton + gap, half, buttonHeight).build());
        prestige = addRenderableWidget(Button.builder(label("prestige"), button ->
            minecraft.gui.setScreen(new PrestigeScreen(this)))
            .bounds(left + half + 6, firstButton + gap, panelWidth - half - 6, buttonHeight).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(left, firstButton + gap * 2, panelWidth, buttonHeight).build());
        tick();
    }

    @Override
    public void tick() {
        var overview = FrontierDashboardClient.overview();
        territory.active = overview != null && (overview.bounds() != null || overview.chunkMap() != null);
        upgrades.active = overview != null;
        prestige.active = overview != null;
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
        if (width != graphics.guiWidth() || height != graphics.guiHeight()) {
            resize(graphics.guiWidth(), graphics.guiHeight());
        }
        boolean compact = height < 174 || width < 270;
        graphics.centeredText(font, title, width / 2, top + 6, GOLD);
        graphics.fill(left, top + (compact ? 20 : 27), left + panelWidth, top + (compact ? 49 : 89), PANEL);
        if (!compact) {
            graphics.item(icon, width / 2 - 8, top + 35);
        }
        var overview = FrontierDashboardClient.overview();
        var summary = overview == null ? label("inactive") : label("stage", overview.stage());
        graphics.centeredText(font, font.plainSubstrByWidth(summary.getString(), panelWidth - 16),
            width / 2, top + (compact ? 25 : 59), TEXT);
        if (overview != null) {
            graphics.centeredText(font, label("balance", FrontierDashboardClient.format(overview.spendable())),
                width / 2, top + (compact ? 38 : 73), MUTED);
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
