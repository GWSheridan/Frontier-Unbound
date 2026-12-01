package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets;
import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets.Definition;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class DifficultyEditorScreen extends Screen {
    private static final int ROW_HEIGHT = 26;
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private final WorldSetupScreen parent;
    private final Set<String> datapackIds;
    private final List<PresetButton> rows = new ArrayList<>();
    private FrontierSettings draft;
    private List<String> ids = List.of();
    private String lastSaved;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    DifficultyEditorScreen(WorldSetupScreen parent, FrontierSettings draft, Set<String> datapackIds) {
        super(label("title"));
        this.parent = parent;
        this.draft = draft;
        this.datapackIds = datapackIds;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(400, width - 16);
        left = (width - panelWidth) / 2;
        int rowCount = Math.clamp((height - 142) / ROW_HEIGHT, 1, 7);
        top = Math.max(4, (height - 126 - rowCount * ROW_HEIGHT) / 2);
        addRenderableWidget(CycleButton.builder((String id) -> WorldSetupScreen.difficultyName(draft, id), draft.difficultyChoice())
            .withValues(draft.difficultyChoices()).create(left, top + 22, panelWidth, 20, label("selection"),
                (button, id) -> draft = draft.withDifficultyChoice(id)));

        ids = draft.difficultyPresets().definitions().keySet().stream().sorted().toList();
        rows.clear();
        for (int i = 0; i < rowCount; i++) {
            rows.add(addRenderableWidget(new PresetButton(top + 58 + i * ROW_HEIGHT)));
        }
        pagerY = top + 60 + rowCount * ROW_HEIGHT;
        previous = button(label("previous"), left, pagerY, 66, () -> turnPage(-1));
        next = button(label("next"), left + panelWidth - 66, pagerY, 66, () -> turnPage(1));
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_CANCEL, left, pagerY + 35, third, this::onClose);
        var add = button(label("add"), left + third + 5, pagerY + 35, third, () -> openPreset(null));
        add.active = ids.size() < DifficultyPresets.MAX_PRESETS;
        if (!add.active) {
            add.setTooltip(Tooltip.create(label("limit", DifficultyPresets.MAX_PRESETS)));
        }
        button(label("apply"), left + panelWidth - third, pagerY + 35, third, () -> parent.finishDifficultyEditor(draft));
        if (lastSaved != null) {
            page = ids.indexOf(lastSaved) / rows.size();
            lastSaved = null;
        }
        page = Math.clamp(page, 0, pageCount() - 1);
        refreshRows();
    }

    private void refreshRows() {
        int start = page * rows.size();
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).show(start + i < ids.size() ? ids.get(start + i) : null);
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (ids.size() + rows.size() - 1) / rows.size());
    }

    private void turnPage(int amount) {
        page += amount;
        refreshRows();
    }

    private void openPreset(String id) {
        Definition preset = id == null ? null : draft.difficultyPresets().definitions().get(id);
        minecraft.gui.setScreen(new DifficultyPresetScreen(this, id, preset, id != null && datapackIds.contains(id),
            id != null && id.equals(draft.difficultyPresets().selected())));
    }

    void savePreset(String id, Definition definition, boolean adding) {
        var catalogue = draft.difficultyPresets();
        var definitions = new HashMap<>(catalogue.definitions());
        if (adding && definitions.containsKey(id)) {
            throw new IllegalArgumentException("A difficulty preset with this ID already exists.");
        }
        definitions.put(id, definition);
        draft = draft.withDifficultyPresets(new DifficultyPresets(catalogue.selected(), definitions));
        lastSaved = id;
        minecraft.gui.setScreen(this);
    }

    void removePreset(String id) {
        var catalogue = draft.difficultyPresets();
        var definitions = new HashMap<>(catalogue.definitions());
        definitions.remove(id);
        draft = draft.withDifficultyPresets(new DifficultyPresets(catalogue.selected(), definitions));
        minecraft.gui.setScreen(this);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, ACCENT);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        graphics.text(font, label("catalogue"), left, top + 47, SECONDARY);
        if (ids.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 67, SECONDARY);
        }
        graphics.centeredText(font, label("page", ids.size(), page + 1, pageCount()), width / 2, pagerY + 6, TEXT);
        graphics.text(font, label("threshold", draft.requirement(draft.milestones().get(1))), left, pagerY + 23, SECONDARY);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component label(String suffix, Object... values) {
        return Component.translatable("frontierunbound.difficulty_editor." + suffix, values);
    }

    private final class PresetButton extends Button {
        private String id;
        private Component name;
        private Component details;

        PresetButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 2, CommonComponents.EMPTY,
                button -> openPreset(((PresetButton) button).id), DEFAULT_NARRATION);
        }

        void show(String presetId) {
            id = presetId;
            visible = active = id != null;
            if (!visible) {
                return;
            }
            var preset = draft.difficultyPresets().definitions().get(id);
            name = label("definition", preset.name(), preset.multiplier().toPlainString());
            details = datapackIds.contains(id) ? label("source", id) : Component.literal(id);
            setMessage(name.copy().append(" · ").append(details));
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean highlighted = isHoveredOrFocused();
            graphics.fill(x, y, x + getWidth(), y + getHeight(), highlighted ? 0xff324a3b : 0xff202f29);
            graphics.fill(x, y, x + 2, y + getHeight(), highlighted ? ACCENT : 0xff637c69);
            graphics.enableScissor(x + 6, y, x + getWidth() - 6, y + getHeight());
            graphics.text(font, name, x + 7, y + 2, TEXT);
            graphics.text(font, details, x + 7, y + 13, SECONDARY);
            graphics.disableScissor();
        }
    }
}
