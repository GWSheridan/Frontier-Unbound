package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Milestone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ProgressionEditorScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private final WorldSetupScreen parent;
    private final Component difficulty;
    private final List<MilestoneButton> rows = new ArrayList<>();
    private FrontierSettings draft;
    private List<Integer> matches = List.of();
    private String query = "";
    private int updatedIndex = -1;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    ProgressionEditorScreen(WorldSetupScreen parent, FrontierSettings draft, Component difficulty) {
        super(label("title"));
        this.parent = parent;
        this.draft = draft;
        this.difficulty = difficulty;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(400, width - 16);
        left = (width - panelWidth) / 2;
        int rowCount = Math.clamp((height - 122) / ROW_HEIGHT, 1, 8);
        top = Math.max(4, (height - 118 - rowCount * ROW_HEIGHT) / 2);
        var search = addRenderableWidget(new EditBox(font, left, top + 31, panelWidth, 20, label("search")));
        search.setMaxLength(256);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            findMatches();
        });
        rows.clear();
        for (int i = 0; i < rowCount; i++) {
            rows.add(addRenderableWidget(new MilestoneButton(top + 56 + i * ROW_HEIGHT)));
        }
        pagerY = top + 58 + rowCount * ROW_HEIGHT;
        previous = button(label("previous"), left, pagerY, 66, () -> turnPage(-1));
        next = button(label("next"), left + panelWidth - 66, pagerY, 66, () -> turnPage(1));
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_CANCEL, left, pagerY + 35, third, this::onClose);
        var add = button(label("add"), left + third + 5, pagerY + 35, third, () -> openMilestone(-1));
        add.active = draft.milestones().size() < FrontierSettings.MAX_MILESTONES;
        if (!add.active) {
            add.setTooltip(Tooltip.create(label("limit", FrontierSettings.MAX_MILESTONES)));
        }
        button(label("apply"), left + panelWidth - third, pagerY + 35, third, () -> parent.finishProgressionEditor(draft));
        if (updatedIndex >= 0) {
            page = updatedIndex / rows.size();
            updatedIndex = -1;
        }
        findMatches();
        setInitialFocus(search);
    }

    private void findMatches() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        var milestones = draft.milestones();
        matches = IntStream.range(0, milestones.size()).filter(index -> {
            var milestone = milestones.get(index);
            return Integer.toString(index + 1).equals(filter) || Long.toString(milestone.xp()).contains(filter)
                || (milestone.stage() != null && (milestone.stage().contains(filter)
                    || milestone.name().toLowerCase(Locale.ROOT).contains(filter)));
        }).boxed().toList();
        page = Math.min(page, pageCount() - 1);
        updateRows();
    }

    private void updateRows() {
        int start = page * rows.size();
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).show(start + i < matches.size() ? matches.get(start + i) : -1);
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void turnPage(int amount) {
        page += amount;
        updateRows();
    }

    private void openMilestone(int index) {
        Milestone milestone = index < 0 ? null : draft.milestones().get(index);
        minecraft.gui.setScreen(new MilestoneEditorScreen(this, index, milestone));
    }

    void saveMilestone(int index, Milestone milestone) {
        var updated = new ArrayList<>(draft.milestones());
        if (index < 0) {
            updated.add(milestone);
        } else {
            updated.set(index, milestone);
        }
        updated.sort(Comparator.comparingLong(Milestone::xp));
        draft = draft.withMilestones(updated);
        query = "";
        updatedIndex = updated.indexOf(milestone);
        minecraft.gui.setScreen(this);
    }

    void removeMilestone(int index) {
        var updated = new ArrayList<>(draft.milestones());
        updated.remove(index);
        draft = draft.withMilestones(updated);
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
        graphics.text(font, label("search"), left, top + 20, SECONDARY);
        if (matches.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 65, SECONDARY);
        }
        graphics.centeredText(font, label("page", matches.size(), page + 1, pageCount()), width / 2, pagerY + 6, TEXT);
        graphics.enableScissor(left, pagerY + 22, left + panelWidth, pagerY + 33);
        graphics.text(font, label("base_help", difficulty), left, pagerY + 23, SECONDARY);
        graphics.disableScissor();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component label(String suffix, Object... values) {
        return Component.translatable("frontierunbound.progression_editor." + suffix, values);
    }

    private final class MilestoneButton extends Button {
        private int index;
        private Component name;
        private Component details;

        MilestoneButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 2, CommonComponents.EMPTY,
                button -> openMilestone(((MilestoneButton) button).index), DEFAULT_NARRATION);
        }

        void show(int milestoneIndex) {
            index = milestoneIndex;
            visible = active = index >= 0;
            if (!visible) {
                return;
            }
            var milestone = draft.milestones().get(index);
            name = label("milestone", index + 1, milestone.name() == null ? label("expansion") : milestone.name());
            details = label("milestone_details", milestone.xp(), draft.requirement(milestone), milestone.width());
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
            graphics.text(font, name, x + 7, y + 1, TEXT);
            graphics.text(font, details, x + 7, y + 11, SECONDARY);
            graphics.disableScissor();
        }
    }
}
