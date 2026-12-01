package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.DimensionEditorScreen.label;

import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Mode;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Rule;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Step;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.RewardRule;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class DimensionRuleEditorScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private final DimensionEditorScreen parent;
    private final String id;
    private final boolean explicit;
    private final boolean editable;
    private final boolean datapack;
    private final List<Step> steps;
    private final List<RewardRule> rewards;
    private Mode mode;
    private String entry;
    private String multiplier;
    private Component error;
    private int page;
    private int revealStep = -1;
    private int rowCount;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;

    DimensionRuleEditorScreen(DimensionEditorScreen parent, String id, Rule rule, boolean explicit, boolean editable, boolean datapack) {
        super(label("rule"));
        this.parent = parent;
        this.id = id;
        this.explicit = explicit;
        this.editable = editable;
        this.datapack = datapack;
        int width = id.equals(DimensionRules.END) ? DimensionRules.END_ARENA_WIDTH : 64;
        mode = rule == null ? Mode.INDEPENDENT : rule.mode();
        entry = Long.toString(rule == null ? 0 : rule.entryXp());
        multiplier = rule == null ? "1.0" : rule.multiplier().toPlainString();
        steps = new ArrayList<>(rule == null ? List.of(new Step(0, width, 0)) : rule.steps());
        rewards = rule == null ? List.of() : rule.rewards();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(420, width - 16);
        left = (width - panelWidth) / 2;
        rowCount = Math.clamp((height - 195) / ROW_HEIGHT, 1, 7);
        top = Math.max(4, (height - 179 - rowCount * ROW_HEIGHT) / 2);
        int half = (panelWidth - 6) / 2;
        var modeButton = addRenderableWidget(CycleButton.builder(DimensionRuleEditorScreen::modeName, mode)
            .withValues(Mode.values()).create(left, top + 36, panelWidth, 20, label("mode"), (button, updated) -> {
                mode = updated;
                error = null;
                rebuildWidgets();
            }));
        modeButton.active = editable;
        modeButton.setTooltip(Tooltip.create(label("mode_help." + mode.name().toLowerCase(Locale.ROOT))));
        field("entry", left, half, entry, value -> entry = value);
        field("multiplier", left + panelWidth - half, half, multiplier, value -> multiplier = value);
        if (revealStep >= 0) {
            page = revealStep / rowCount;
            revealStep = -1;
        }
        page = Math.clamp(page, 0, pageCount() - 1);
        for (int i = 0; i < rowCount && page * rowCount + i < steps.size(); i++) {
            int index = page * rowCount + i;
            Step step = steps.get(index);
            Component caption = mode == Mode.LINKED
                ? label("linked_step_row", index + 1, step.xp(), step.width(), step.overworldXp())
                : label("step_row", index + 1, step.xp(), step.width());
            String text = caption.getString();
            if (font.width(text) > panelWidth - 10) {
                text = font.plainSubstrByWidth(text, panelWidth - 18) + "…";
            }
            var row = button(Component.literal(text), left, top + 111 + i * ROW_HEIGHT, panelWidth, () -> openStep(index));
            row.setTooltip(Tooltip.create(caption));
        }
        pagerY = top + 112 + rowCount * ROW_HEIGHT;
        button(label("previous"), left, pagerY, 65, () -> turnPage(-1)).active = page > 0;
        button(label("next"), left + panelWidth - 65, pagerY, 65, () -> turnPage(1)).active = page + 1 < pageCount();
        if (editable) {
            int addWidth = Math.min(136, panelWidth - 138);
            var add = button(label("add_step"), (width - addWidth) / 2, pagerY, addWidth, () -> openStep(-1));
            add.active = steps.size() < DimensionRules.MAX_STEPS;
            if (!add.active) {
                add.setTooltip(Tooltip.create(label("limit_steps", DimensionRules.MAX_STEPS)));
            }
        }
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, pagerY + 47, editable ? third : panelWidth, this::onClose);
        if (editable) {
            var remove = button(label("remove_rule"), left + third + 5, pagerY + 47, third, () -> parent.saveRule(id, null));
            remove.active = explicit;
            if (explicit) {
                remove.setTooltip(Tooltip.create(label("remove_help")));
            }
            button(label("save_rule"), left + panelWidth - third, pagerY + 47, third, this::save);
        }
    }

    private void field(String key, int x, int size, String value, Consumer<String> responder) {
        var field = addRenderableWidget(new EditBox(font, x, top + 74, size, 20, label(key)));
        field.setMaxLength(32);
        field.setValue(value);
        field.setEditable(editable);
        field.setResponder(updated -> {
            responder.accept(updated);
            error = null;
        });
    }

    private void openStep(int index) {
        minecraft.gui.setScreen(new DimensionStepEditorScreen(this, index, index < 0 ? null : steps.get(index), mode, editable));
    }

    void saveStep(int index, Step step) {
        if (index < 0) {
            steps.add(step);
        } else {
            steps.set(index, step);
        }
        steps.sort(Comparator.comparingLong(Step::xp));
        revealStep = steps.indexOf(step);
        error = null;
        minecraft.gui.setScreen(this);
    }

    void removeStep(int index) {
        steps.remove(index);
        error = null;
        minecraft.gui.setScreen(this);
    }

    private void save() {
        try {
            var savedSteps = mode == Mode.LINKED ? steps
                : steps.stream().map(step -> new Step(step.xp(), step.width(), 0)).toList();
            var rule = new Rule(mode, Long.parseLong(entry.strip()), new BigDecimal(multiplier.strip()), savedSteps, rewards);
            parent.saveRule(id, rule);
        } catch (NumberFormatException e) {
            showError(label("rule_numbers"));
        } catch (IllegalArgumentException e) {
            showError(Component.literal(e.getMessage()));
        }
    }

    private void showError(Component message) {
        error = message;
        minecraft.getNarrator().saySystemNow(message);
    }

    private int pageCount() {
        return (steps.size() + rowCount - 1) / rowCount;
    }

    private void turnPage(int offset) {
        page += offset;
        rebuildWidgets();
    }

    @Override
    public Component getNarrationMessage() {
        return error == null ? title : CommonComponents.joinForNarration(title, error);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, 0xffe9bb6b);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        var identity = label("row", id, label(datapack ? "datapack" : explicit ? "preset" : "new_rule"));
        graphics.enableScissor(left, top + 20, left + panelWidth, top + 34);
        graphics.text(font, identity, left, top + 23, 0xffc4d8ca);
        graphics.disableScissor();
        graphics.text(font, label("entry"), left, top + 62, 0xfff5e8c5);
        graphics.text(font, label("multiplier"), left + panelWidth - (panelWidth - 6) / 2, top + 62, 0xfff5e8c5);
        graphics.text(font, label("steps", page + 1, pageCount(), rewards.size()), left, top + 99, 0xffc4d8ca);
        var message = error;
        if (message == null) {
            if (!editable) {
                message = label(datapack ? "datapack_readonly" : "read_only");
            } else if (mode != Mode.LINKED && steps.stream().anyMatch(step -> step.overworldXp() != 0)) {
                message = label("clear_gates");
            } else {
                message = label("base_steps");
            }
        }
        var lines = font.split(message, panelWidth);
        for (int i = 0; i < Math.min(lines.size(), 2); i++) {
            graphics.text(font, lines.get(i), left, pagerY + 24 + i * 10, error == null ? 0xffc4d8ca : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component modeName(Mode mode) {
        return label("mode." + mode.name().toLowerCase(Locale.ROOT));
    }
}
