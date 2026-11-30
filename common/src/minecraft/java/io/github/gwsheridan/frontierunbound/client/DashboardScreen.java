package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierDashboardPayload;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

public final class DashboardScreen extends Screen {
    private static final String KEY = "frontierunbound.dashboard.";
    private static final Identifier SURVEY =
        Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "textures/gui/dashboard_survey.png");
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int GOLD = 0xffe9bb6b;
    private final Screen parent;
    private int left;
    private int top;
    private int panelWidth;

    public DashboardScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(366, width - 16);
        left = (width - panelWidth) / 2;
        var payload = FrontierDashboardClient.latest();
        boolean dimensions = payload != null && !payload.dimensions().isEmpty();
        boolean challenges = payload != null && payload.overview() != null;
        boolean teams = payload != null && payload.team() != null;
        boolean individual = payload != null && payload.individual() != null;
        boolean race = payload != null && payload.competition() != null;
        boolean hybrid = payload != null && payload.hybrid() != null;
        int extras = (dimensions ? 1 : 0) + (challenges ? 1 : 0) + (teams || individual || race || hybrid ? 1 : 0);
        boolean extraRow = extras > 0;
        top = Math.max(extraRow ? 4 : 8, (height - (extraRow ? 240 : 216)) / 2);
        int half = (panelWidth - 8) / 2;
        var overview = FrontierDashboardClient.overview();
        boolean directional = overview != null && overview.bounds() != null;
        boolean chunkMode = overview != null && overview.chunkMap() != null;
        boolean interactive = directional || chunkMode;
        int buttonWidth = interactive ? (panelWidth - 16) / 3 : half;
        if (directional) {
            addRenderableWidget(Button.builder(label("plan_expansion"), button ->
                minecraft.gui.setScreen(new TerritoryScreen(this))).bounds(left, top + 191, buttonWidth, 20).build());
        } else if (chunkMode) {
            addRenderableWidget(Button.builder(label("chunk_map"), button ->
                minecraft.gui.setScreen(new ChunkMapScreen(this))).bounds(left, top + 191, buttonWidth, 20).build());
        }
        addRenderableWidget(Button.builder(label(interactive ? "hud_settings_short" : "hud_settings"), button ->
            minecraft.gui.setScreen(OverlayOptionsScreen.hud(this)))
            .bounds(interactive ? left + buttonWidth + 8 : left, top + 191, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(left + panelWidth - buttonWidth, top + 191, buttonWidth, 20).build());
        int extraWidth = extraRow ? (panelWidth - 8 * (extras - 1)) / extras : 0;
        int extraLeft = left;
        if (dimensions) {
            addRenderableWidget(Button.builder(label("dimensions"), button ->
                minecraft.gui.setScreen(new DimensionScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
            extraLeft += extraWidth + 8;
        }
        if (challenges) {
            addRenderableWidget(Button.builder(label("challenges"), button ->
                minecraft.gui.setScreen(new WorldChallengesScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
            extraLeft += extraWidth + 8;
        }
        if (teams) {
            addRenderableWidget(Button.builder(label("teams"), button -> minecraft.gui.setScreen(new TeamScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
        } else if (individual) {
            addRenderableWidget(Button.builder(label("personal"), button -> minecraft.gui.setScreen(new PersonalDashboardScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
        } else if (race) {
            addRenderableWidget(Button.builder(label("race"), button -> minecraft.gui.setScreen(new RaceDashboardScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
        } else if (hybrid) {
            addRenderableWidget(Button.builder(label("hybrid"), button -> minecraft.gui.setScreen(new HybridDashboardScreen(this)))
                .bounds(extraLeft, top + 214, extraWidth, 20).build());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    void afterWorldAction() {
        minecraft.gui.setScreen(parent == null ? null : this);
    }

    @Override
    public Component getNarrationMessage() {
        var payload = FrontierDashboardClient.latest();
        if (payload == null || payload.overview() == null) {
            return title.copy().append(". ").append(status(payload));
        }
        return title.copy().append(". ").append(payload.overview().stage()).append(". ")
            .append(label("earned", format(payload.overview().earned())));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, left + panelWidth, top + 19, 0xff637c69);
        var payload = FrontierDashboardClient.latest();
        if (payload != null && payload.overview() != null) {
            drawTerritory(graphics, payload.overview());
            drawProgress(graphics, payload);
        } else {
            var lines = font.split(status(payload), panelWidth - 12);
            for (int i = 0; i < lines.size(); i++) {
                graphics.centeredText(font, lines.get(i), width / 2, top + 92 + i * 12, MUTED);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private Component status(FrontierDashboardPayload payload) {
        if (minecraft == null || minecraft.level == null) {
            return label("join");
        }
        return label(payload == null ? "awaiting" : "inactive");
    }

    private void drawTerritory(GuiGraphicsExtractor graphics, ProgressOverview overview) {
        int center = left + 65;
        int artY = top + 43;
        graphics.centeredText(font, label("territory"), center, top + 29, TEXT);
        graphics.fill(left, artY - 1, left + 130, artY + 129, 0xff637c69);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SURVEY, left + 1, artY, 0, 0, 128, 128, 128, 128);
        graphics.centeredText(font, label("origin", format(overview.originX()), format(overview.originZ())),
            center, top + 175, MUTED);
    }

    private void drawProgress(GuiGraphicsExtractor graphics, FrontierDashboardPayload payload) {
        var overview = payload.overview();
        int x = left + 142;
        int span = panelWidth - 142;
        graphics.fill(x, top + 43, x + span, top + 121, 0xff23362e);
        line(graphics, label("stage", overview.stage()), x + 7, top + 29, span - 7, GOLD);
        var difficulty = overview.difficultyPresetName() == null
            ? Component.translatable("frontierunbound.setup.difficulty." + overview.difficulty().id())
            : Component.literal(overview.difficultyPresetName());
        line(graphics, label("difficulty", difficulty), x + 7, top + 49, span - 14, TEXT);
        line(graphics, label("earned", format(overview.earned())), x + 7, top + 63, span - 14, TEXT);
        line(graphics, label("spendable", format(overview.spendable())), x + 7, top + 76, span - 14, TEXT);
        line(graphics, label("contribution", format(payload.contribution())), x + 7, top + 89, span - 14, MUTED);
        var chunks = overview.chunkMap();
        if (chunks != null) {
            var territory = chunks.territory().bootstrap() ? label("starting_column")
                : label("chunks_unlocked", format(chunks.size()), format(chunks.rules().maxChunks()));
            line(graphics, territory, x + 7, top + 102, span - 14, MUTED);
            line(graphics, chunks.full() ? label("chunk_limit") : label("next_chunk", format(chunks.cost())),
                x, top + 131, span, TEXT);
            if (!chunks.full()) {
                line(graphics, label("progress", format(overview.spendable()), format(chunks.cost())),
                    x, top + 144, span, MUTED);
                FrontierProgressHud.bar(graphics, x, top + 157, span, overview.expansionProgress());
            }
        } else {
            line(graphics, label("width", format(overview.width()), format(overview.depth())), x + 7, top + 102, span - 14, MUTED);
        }
        if (chunks == null && overview.nextWidth() == 0) {
            line(graphics, label("max_width"), x, top + 131, span, TEXT);
        } else if (chunks == null) {
            String nextWidth = format(overview.nextWidth());
            var expansion = overview.bounds() == null ? label("next_expansion", nextWidth, nextWidth)
                : label("next_edge", format(overview.nextWidth() - overview.allocatedWidth()));
            line(graphics, expansion, x, top + 131, span, TEXT);
            line(graphics, label("progress", format(overview.earned()), format(overview.expansionXp())),
                x, top + 144, span, MUTED);
            FrontierProgressHud.bar(graphics, x, top + 157, span, overview.expansionProgress());
        }
        line(graphics, overview.nextStage().isEmpty() ? label("final_stage")
                : label("next_stage", overview.nextStage(), format(overview.stageXp())),
            x, top + 175, span, MUTED);
    }

    private void line(GuiGraphicsExtractor graphics, Component value, int x, int y, int span, int color) {
        graphics.enableScissor(x, y, x + span, y + 10);
        graphics.text(font, value, x, y, color);
        graphics.disableScissor();
    }

    static Component label(String key, Object... arguments) {
        return Component.translatable(KEY + key, arguments);
    }
}
