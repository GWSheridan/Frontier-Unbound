package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierDatapackSettings;
import io.github.gwsheridan.frontierunbound.FrontierServer;
import io.github.gwsheridan.frontierunbound.progression.Difficulty;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.ExpansionMode;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.LockMode;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.RewardRule;
import io.github.gwsheridan.frontierunbound.progression.ProgressFiles;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.slf4j.LoggerFactory;

public final class WorldSetupScreen extends Screen {
    private static final String KEY = "frontierunbound.setup.";
    private static final int INK = 0xff12201c;
    private static final int PARCHMENT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private static final int ERROR = 0xffffa99e;
    private static final Path PRESET_DIRECTORY = Path.of("config", "frontierunbound-presets");
    private final CreateWorldScreen parent;
    private final Consumer<FrontierSettings> create;
    private final FrontierSettings packSettings;
    private final FrontierDatapackSettings datapacks;
    private final Component setupError;
    private FrontierSettings draft;
    private Page page = Page.CHOOSER;
    private Page reviewBack = Page.TERRITORY;
    private String difficulty;
    private LockMode lock;
    private ExpansionMode expansionMode;
    private boolean dimensionProgression;
    private boolean starterKit;
    private String multiplierInput;
    private String widthInput;
    private String presetPath = "";
    private Component presetMessage;
    private boolean presetError;
    private EditBox multiplierBox;
    private EditBox widthBox;
    private Button advance;
    private int left;
    private int panelWidth;
    private int top;

    public WorldSetupScreen(CreateWorldScreen parent, FrontierSettings previous, Consumer<FrontierSettings> create) {
        super(message("title"));
        this.parent = parent;
        this.create = create;
        datapacks = FrontierDatapackSettings.from(parent.getUiState().getSettings().dataPackResources());
        FrontierSettings settings = null;
        Component error = null;
        try {
            settings = FrontierServer.readSettings();
            setDraft(applyDatapacks(previous == null ? settings : settings.applyWorldSetup(previous)));
        } catch (IOException e) {
            error = settings == null ? message("config_error") : message("datapack_error", e.getMessage());
            settings = null;
            LoggerFactory.getLogger(FrontierServer.MOD_ID).warn("Could not load Frontier world setup", e);
        }
        packSettings = settings;
        setupError = error;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(360, width - 16);
        left = (width - panelWidth) / 2;
        top = page == Page.DEVELOPER ? Math.max(4, (height - 240) / 2) : Math.max(12, (height - 210) / 2);
        if (packSettings == null) {
            button(CommonComponents.GUI_BACK, left, top + 176, panelWidth, this::onClose);
            return;
        }
        switch (page) {
            case CHOOSER -> choices();
            case DIFFICULTY -> difficultyOptions();
            case TERRITORY -> territoryOptions();
            case DEVELOPER -> developerOptions();
            case REVIEW -> reviewOptions();
        }
    }

    private void choices() {
        int cardWidth = (panelWidth - 10) / 2;
        addRenderableWidget(new RoleButton(left, cardWidth, "casual", Page.DIFFICULTY));
        addRenderableWidget(new RoleButton(left + panelWidth - cardWidth, cardWidth, "developer", Page.DEVELOPER));
        button(CommonComponents.GUI_BACK, left, top + 176, panelWidth, this::onClose);
    }

    private void difficultyOptions() {
        var difficultyButton = CycleButton.builder(this::difficultyName, difficulty)
            .withValues(draft.difficultyChoices()).create(left, top + 49, panelWidth, 20, message("difficulty"),
                (widget, value) -> {
                    difficulty = value;
                    updateDifficulty();
                });
        difficultyButton.active = difficultyEditable();
        addRenderableWidget(difficultyButton);
        multiplierBox = field("multiplier", left, top + 86, Math.min(140, panelWidth), multiplierInput, 16,
            value -> {
                multiplierInput = value;
                updateDifficulty();
            });
        var dimensions = Button.builder(dimensionsLabel(dimensionProgression), button -> {
            dimensionProgression = !dimensionProgression;
            button.setMessage(dimensionsLabel(dimensionProgression));
        }).bounds(left, top + 110, panelWidth, 20).tooltip(Tooltip.create(message("dimensions_help"))).build();
        dimensions.active = difficultyEditable();
        addRenderableWidget(dimensions);
        navigation(Page.CHOOSER, message("next"), () -> show(Page.TERRITORY));
        updateDifficulty();
    }

    private void updateDifficulty() {
        boolean custom = difficulty.equals(Difficulty.CUSTOM.id());
        multiplierBox.visible = custom;
        multiplierBox.active = custom && difficultyEditable();
        advance.active = multiplier() != null;
    }

    private void territoryOptions() {
        widthBox = field("width", left, top + 38, Math.min(120, panelWidth), widthInput, 10, value -> {
            widthInput = value;
            advance.active = startingWidth() != null;
        });
        var expansionButton = CycleButton.builder(WorldSetupScreen::expansionName, expansionMode)
            .withValues(ExpansionMode.values())
            .create(left, top + 61, panelWidth, 20, message("expansion_option"), (widget, value) -> {
                expansionMode = value;
                updateWidth();
            });
        expansionButton.active = difficultyEditable();
        addRenderableWidget(expansionButton);
        addRenderableWidget(Button.builder(kit(starterKit), button -> {
            starterKit = !starterKit;
            button.setMessage(kit(starterKit));
        }).bounds(left, top + 85, panelWidth, 20).tooltip(Tooltip.create(message("starter_kit_help"))).build());
        var lockButton = CycleButton.builder(WorldSetupScreen::lockName, lock).withValues(LockMode.values())
            .create(left, top + 109, panelWidth, 20, message("lock"), (widget, value) -> lock = value);
        lockButton.active = difficultyEditable();
        addRenderableWidget(lockButton);
        navigation(Page.DIFFICULTY, message("review"), () -> {
            var multiplier = multiplier();
            var startingWidth = startingWidth();
            if (multiplier != null && startingWidth != null) {
                int presetWidth = expansionMode == ExpansionMode.CHUNK ? draft.startingWidth() : startingWidth;
                var chosen = draft.withDifficultyChoice(difficulty);
                setDraft(chosen.withWorldOptions(chosen.difficulty(), multiplier, lock, presetWidth, starterKit)
                    .withExpansionMode(expansionMode).withDimensions(draft.dimensions().withEnabled(dimensionProgression)));
                openReview(Page.TERRITORY);
            }
        });
        updateWidth();
    }

    private void updateWidth() {
        widthBox.visible = expansionMode != ExpansionMode.CHUNK;
        advance.active = startingWidth() != null;
    }

    private void developerOptions() {
        int importWidth = 76;
        field("preset_path", left, top + 47, panelWidth - importWidth - 5, presetPath, 1024, value -> presetPath = value);
        button(message("import"), left + panelWidth - importWidth, top + 47, importWidth, () -> {
            try {
                importPreset(Path.of(presetPath.strip()));
            } catch (IllegalArgumentException e) {
                presetMessage = message("import_error");
                presetError = true;
            }
        });
        int half = (panelWidth - 5) / 2;
        button(message("export"), left, top + 70, half, this::exportPreset);
        var advancement = button(message("advancement_rewards"), left + panelWidth - half, top + 70, half, () ->
            minecraft.gui.setScreen(new AdvancementRewardScreen(this, draft,
                parent.getUiState().getSettings().dataPackResources().getAdvancements().getAllAdvancements(),
                datapacks.advancementRewardIds())));
        advancement.active = difficultyEditable();
        button(Component.translatable("frontierunbound.preview.title"), left, top + 92, half, () ->
            minecraft.gui.setScreen(new ProgressionPreviewScreen(this, draft, difficultyName(draft.difficultyChoice()),
                expansionName(draft.expansionMode()))));
        button(Component.translatable("frontierunbound.registry_browser.title"), left + panelWidth - half, top + 92, half, () ->
            minecraft.gui.setScreen(new RegistryBrowserScreen(this, parent.getUiState().getSettings())));
        var rewards = button(Component.translatable("frontierunbound.reward_editor.title"), left, top + 114, half, () ->
            minecraft.gui.setScreen(new RewardRulesScreen(this, draft.rewards(), parent.getUiState().getSettings())));
        rewards.active = difficultyEditable();
        var progression = button(ProgressionEditorScreen.label("title"), left + panelWidth - half, top + 114, half, () ->
            minecraft.gui.setScreen(new ProgressionEditorScreen(this, draft, difficultyName(draft.difficultyChoice()))));
        String campaignSource = datapacks.campaign().source();
        progression.active = difficultyEditable() && campaignSource == null;
        if (campaignSource != null) {
            progression.setTooltip(Tooltip.create(ProgressionEditorScreen.label("datapack", campaignSource)));
        }
        var difficulties = button(DifficultyEditorScreen.label("title"), left, top + 136, half, () ->
            minecraft.gui.setScreen(new DifficultyEditorScreen(this, draft, datapacks.difficultyPresetIds())));
        difficulties.active = difficultyEditable();
        var border = button(BorderEditorScreen.label("title"), left + panelWidth - half, top + 136, half, () ->
            minecraft.gui.setScreen(new BorderEditorScreen(this, draft)));
        border.active = difficultyEditable();
        button(DimensionEditorScreen.label("title"), left, top + 158, half, () ->
            minecraft.gui.setScreen(new DimensionEditorScreen(this, draft.dimensions(), datapacks.dimensionRuleIds(),
                parent.getUiState().getSettings(), difficultyEditable())));
        button(ChallengeEditorScreen.label("title"), left + panelWidth - half, top + 158, half, () ->
            minecraft.gui.setScreen(new ChallengeEditorScreen(this, draft, datapacks.challengeIds(),
                parent.getUiState().getSettings(), difficultyEditable())));
        navigation(Page.CHOOSER, message("review"), () -> openReview(Page.DEVELOPER));
    }

    private void reviewOptions() {
        navigation(reviewBack, message(confirmPermanent() ? "lock_and_create" : "create"), () -> create.accept(draft));
    }

    private void openReview(Page from) {
        reviewBack = from;
        show(Page.REVIEW);
    }

    private void navigation(Page back, Component label, Runnable action) {
        int half = (panelWidth - 8) / 2;
        int y = top + (page == Page.DEVELOPER ? 216 : 176);
        button(CommonComponents.GUI_BACK, left, y, half, () -> show(back));
        advance = button(label, left + panelWidth - half, y, half, action);
    }

    private Button button(Component label, int x, int y, int size, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, size, 20).build());
    }

    private EditBox field(String label, int x, int y, int size, String value, int limit, Consumer<String> change) {
        var box = new EditBox(font, x, y, size, 20, message(label));
        box.setMaxLength(limit);
        box.setValue(value);
        box.setResponder(change);
        return addRenderableWidget(box);
    }

    private void show(Page next) {
        page = next;
        rebuildWidgets();
    }

    private void setDraft(FrontierSettings settings) {
        draft = settings;
        difficulty = settings.difficultyChoice();
        lock = settings.difficultyLock();
        expansionMode = settings.expansionMode();
        dimensionProgression = settings.dimensions().enabled();
        starterKit = settings.starterKit();
        multiplierInput = settings.customMultiplier().toPlainString();
        widthInput = Integer.toString(settings.startingWidth());
    }

    private boolean difficultyEditable() {
        return packSettings.difficultyLock() == LockMode.UNLOCKED;
    }

    private boolean confirmPermanent() {
        return difficultyEditable() && draft.difficultyLock() == LockMode.PERMANENT;
    }

    private BigDecimal multiplier() {
        if (!difficulty.equals(Difficulty.CUSTOM.id())) {
            return draft.customMultiplier();
        }
        try {
            BigDecimal value = new BigDecimal(multiplierInput);
            return FrontierSettings.isValidCustomMultiplier(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer startingWidth() {
        if (expansionMode == ExpansionMode.CHUNK) {
            return 1;
        }
        try {
            int value = Integer.parseInt(widthInput);
            return value >= 1 && value <= draft.maximumWidth() ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void importPreset(Path file) {
        try {
            setDraft(applyDatapacks(packSettings.applyWorldSetup(ProgressFiles.readSettings(file))));
            presetMessage = message("imported");
            presetError = false;
        } catch (IOException | SecurityException e) {
            presetMessage = message("import_error");
            presetError = true;
        }
    }

    private FrontierSettings applyDatapacks(FrontierSettings settings) throws IOException {
        var world = parent.getUiState().getSettings();
        return datapacks.apply(settings, id -> world.datapackDimensions().containsKey(id)
            || world.selectedDimensions().dimensions().containsKey(ResourceKey.create(Registries.LEVEL_STEM, id)),
            world.dataPackResources().getAdvancements());
    }

    void finishAdvancementEditor(FrontierSettings settings, boolean export) {
        setDraft(settings);
        presetMessage = message("advancement_rewards_updated", settings.advancementRewards().size());
        presetError = false;
        if (export) {
            exportPreset();
        }
        minecraft.gui.setScreen(this);
    }

    void finishRewardRuleEditor(List<RewardRule> rules) {
        setDraft(draft.withRewards(rules));
        presetMessage = message("reward_rules_updated", rules.size());
        presetError = false;
        minecraft.gui.setScreen(this);
    }

    void finishProgressionEditor(FrontierSettings updated) {
        setDraft(updated);
        presetMessage = ProgressionEditorScreen.label("applied", updated.milestones().size());
        presetError = false;
        minecraft.gui.setScreen(this);
    }

    void finishDifficultyEditor(FrontierSettings updated) {
        setDraft(updated);
        presetMessage = DifficultyEditorScreen.label("applied", difficultyName(difficulty));
        presetError = false;
        minecraft.gui.setScreen(this);
    }

    void finishBorderEditor(FrontierSettings updated) {
        setDraft(updated);
        presetMessage = BorderEditorScreen.label("applied", expansionName(updated.expansionMode()));
        presetError = false;
        minecraft.gui.setScreen(this);
    }

    void finishDimensionEditor(DimensionRules dimensions) {
        if (difficultyEditable()) {
            setDraft(draft.withDimensions(dimensions));
            presetMessage = DimensionEditorScreen.label("applied");
            presetError = false;
        }
        minecraft.gui.setScreen(this);
    }

    void finishChallengeEditor(FrontierSettings updated) {
        if (difficultyEditable()) {
            setDraft(updated);
            presetMessage = ChallengeEditorScreen.label("applied");
            presetError = false;
        }
        minecraft.gui.setScreen(this);
    }

    private void exportPreset() {
        Path file = PRESET_DIRECTORY.resolve("frontier-" + UUID.randomUUID() + ".json");
        try {
            ProgressFiles.writeSettings(file, draft);
            presetMessage = message("exported", file.getFileName().toString());
            presetError = false;
        } catch (IOException | SecurityException e) {
            presetMessage = message("export_error");
            presetError = true;
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (page != Page.DEVELOPER) {
            return;
        }
        if (files.size() == 1) {
            importPreset(files.getFirst());
        } else {
            presetMessage = message("one_file");
            presetError = true;
        }
    }

    @Override
    public Component getNarrationMessage() {
        return setupError == null ? message(page.key) : setupError;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 3, ACCENT);
        graphics.fill(left, top + 17, left + panelWidth, top + 18, 0xff637c69);
        if (packSettings == null) {
            drawLines(graphics, setupError, left, top + 39, panelWidth, ERROR, 9, false);
        } else {
            graphics.centeredText(font, message(page.key), width / 2, top + 25, PARCHMENT);
            switch (page) {
                case DIFFICULTY -> drawDifficulty(graphics);
                case TERRITORY -> drawTerritory(graphics);
                case DEVELOPER -> drawDeveloper(graphics);
                case REVIEW -> drawReview(graphics);
                case CHOOSER -> { }
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawDifficulty(GuiGraphicsExtractor graphics) {
        var preset = draft.difficultyPresets().definitions().get(difficulty);
        if (preset != null) {
            graphics.text(font, message("preset_multiplier", preset.multiplier().toPlainString()), left, top + 86, PARCHMENT);
        } else if (difficulty.equals(Difficulty.CUSTOM.id())) {
            graphics.text(font, message("multiplier"), left, top + 74, PARCHMENT);
        }
        var multiplier = multiplier();
        if (multiplier == null) {
            drawLines(graphics, message("invalid_multiplier"), left, top + 134, panelWidth, ERROR, 2, false);
        } else {
            int hours = preset == null ? Difficulty.valueOf(difficulty.toUpperCase(Locale.ROOT)).estimatedHours(multiplier)
                : Difficulty.CUSTOM.estimatedHours(preset.multiplier());
            drawLines(graphics, message("estimate", hours), left, top + 134, panelWidth, SECONDARY, 2, false);
            if (!difficultyEditable()) {
                drawLines(graphics, message("pack_locked"), left, top + 157, panelWidth, ACCENT, 1, false);
            }
        }
    }

    private void drawTerritory(GuiGraphicsExtractor graphics) {
        if (expansionMode == ExpansionMode.CHUNK) {
            graphics.text(font, message("chunk_start"), left, top + 42, PARCHMENT);
        } else {
            drawLines(graphics, message("width_range", draft.maximumWidth()), left + 126, top + 42,
                panelWidth - 126, startingWidth() == null ? ERROR : PARCHMENT, 2, false);
        }
        drawLines(graphics, message("expansion_help." + expansionMode.name().toLowerCase(Locale.ROOT)),
            left, top + 134, panelWidth, SECONDARY, 2, false);
        drawLines(graphics, message(difficultyEditable() ? "lock_help." + lock.name().toLowerCase(Locale.ROOT) : "pack_locked"),
            left, top + 155, panelWidth, lock == LockMode.PERMANENT ? ACCENT : SECONDARY, 2, false);
    }

    private void drawDeveloper(GuiGraphicsExtractor graphics) {
        drawLines(graphics, message("preset_path"), left, top + 34, panelWidth, SECONDARY, 2, false);
        drawLines(graphics, presetMessage == null ? message("preset_location") : presetMessage, left, top + 182,
            panelWidth, presetError ? ERROR : SECONDARY, 2, false);
        if (!difficultyEditable()) {
            drawLines(graphics, message("developer_pack_locked"), left, top + 204, panelWidth, ACCENT, 1, false);
        }
    }

    private void drawReview(GuiGraphicsExtractor graphics) {
        boolean chunkMode = draft.expansionMode() == ExpansionMode.CHUNK;
        int width = chunkMode ? 1 : draft.startingWidth();
        Component[] rows = {
            draft.difficultyChoice().equals(Difficulty.CUSTOM.id())
                ? message("review_custom", draft.customMultiplier().toPlainString())
                : message("review_difficulty", difficultyName(draft.difficultyChoice())),
            message("review_width", width, width),
            message("review_expansion", expansionName(draft.expansionMode())),
            dimensionsLabel(draft.dimensions().enabled()),
            draft.starterKit() && width >= 16 ? message("starter_kit_wide") : kit(draft.starterKit()),
            message("review_lock", lockName(draft.difficultyLock())),
            message(datapacks.campaign().source() == null ? "review_goal" : "review_campaign_goal",
                draft.requirement(draft.milestones().getLast()))
        };
        for (int row = 0; row < rows.length; row++) {
            int y = top + 43 + row * 16;
            graphics.fill(left, y, left + panelWidth, y + 15, (row % 2 == 0) ? 0xff23362e : 0xff1b2c25);
            graphics.text(font, rows[row], left + 7, y + 4, PARCHMENT);
        }
        if (confirmPermanent()) {
            drawLines(graphics, message("confirm_permanent"), left, top + 157, panelWidth, ACCENT, 2, false);
        } else if (!difficultyEditable()) {
            drawLines(graphics, message("pack_locked"), left, top + 157, panelWidth, ACCENT, 2, false);
        }
    }

    private void drawLines(GuiGraphicsExtractor graphics, Component text, int x, int y, int space,
                           int color, int lineLimit, boolean centered) {
        var lines = font.split(text, space);
        for (int i = 0; i < Math.min(lines.size(), lineLimit); i++) {
            var line = lines.get(i);
            int lineX = centered ? x + (space - font.width(line)) / 2 : x;
            graphics.text(font, line, lineX, y + 11 * i, color);
        }
    }

    private static Component message(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private static Component dimensionsLabel(boolean enabled) {
        return message("dimensions", enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    private Component difficultyName(String id) {
        return difficultyName(draft, id);
    }

    static Component difficultyName(FrontierSettings settings, String id) {
        var preset = settings.difficultyPresets().definitions().get(id);
        return preset == null ? message("difficulty." + id) : Component.literal(preset.name());
    }

    private static Component lockName(LockMode value) {
        return message("lock." + value.name().toLowerCase(Locale.ROOT));
    }

    static Component expansionName(ExpansionMode value) {
        return message("expansion." + value.name().toLowerCase(Locale.ROOT));
    }

    private static Component kit(boolean enabled) {
        return message("starter_kit", enabled ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    private enum Page {
        CHOOSER("chooser"), DIFFICULTY("difficulty_step"), TERRITORY("territory_step"),
        DEVELOPER("developer"), REVIEW("review_title");

        private final String key;

        Page(String key) {
            this.key = key;
        }
    }

    private final class RoleButton extends Button {
        private final Identifier art;
        private final Component description;
        private boolean highlighted;
        private long highlightStarted;

        RoleButton(int x, int size, String role, Page next) {
            super(x, top + 42, size, 120, message(role), button -> show(next), DEFAULT_NARRATION);
            art = Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "textures/gui/setup_" + role + ".png");
            description = message(role + "_description");
            setTooltip(Tooltip.create(description));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
            int x = getX();
            int y = getY();
            int center = x + getWidth() / 2;
            boolean highlight = isHoveredOrFocused();
            long now = Util.getMillis();
            if (highlight != highlighted) {
                highlighted = highlight;
                highlightStarted = now;
            }
            float transition = Math.clamp((now - highlightStarted) / 120f, 0f, 1f);
            float amount = highlighted ? transition : 1 - transition;
            graphics.fill(x, y, x + getWidth(), y + getHeight(), ARGB.srgbLerp(amount, 0xff637c69, ACCENT));
            graphics.fill(x + 1, y + 1, x + getWidth() - 1, y + getHeight() - 1,
                ARGB.srgbLerp(amount, 0xff192a24, 0xff283e32));
            graphics.blit(RenderPipelines.GUI_TEXTURED, art, center - 32, y + 5, 0, 0, 64, 64, 64, 64);
            graphics.centeredText(font, getMessage(), center, y + 75, PARCHMENT);
            drawLines(graphics, description, x + 8, y + 91, getWidth() - 16, SECONDARY, 2, true);
        }
    }
}
