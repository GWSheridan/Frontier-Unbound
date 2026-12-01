package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.ProgressionEditorScreen.label;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Milestone;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class MilestoneEditorScreen extends Screen {
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private final ProgressionEditorScreen parent;
    private final int index;
    private final Milestone initial;
    private EditBox xp;
    private EditBox territory;
    private EditBox stage;
    private EditBox name;
    private Component error;
    private int left;
    private int top;
    private int panelWidth;
    private int right;

    MilestoneEditorScreen(ProgressionEditorScreen parent, int index, Milestone initial) {
        super(label(index < 0 ? "add" : "edit"));
        this.parent = parent;
        this.index = index;
        this.initial = initial;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 207) / 2);
        int half = (panelWidth - 8) / 2;
        right = left + panelWidth - half;
        xp = field("xp", left, top + 37, half, value(xp, initial == null ? "" : Long.toString(initial.xp())), 32);
        territory = field("width", right, top + 37, half,
            value(territory, initial == null ? "" : Integer.toString(initial.width())), 16);
        xp.setEditable(index != 0);
        territory.setEditable(index != 0);
        stage = field("stage_id", left, top + 74, panelWidth, value(stage, initial == null ? null : initial.stage()), 256);
        name = field("stage_name", left, top + 111, panelWidth, value(name, initial == null ? null : initial.name()), 80);

        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, top + 176, third, this::onClose);
        if (index >= 0) {
            var remove = button(label("remove"), left + third + 5, top + 176, third, this::removeMilestone);
            remove.active = index != 0;
            if (index == 0) {
                remove.setTooltip(Tooltip.create(label("first")));
            }
        }
        button(label("save"), left + panelWidth - third, top + 176, third, this::saveMilestone);
        setInitialFocus(index == 0 ? stage : xp);
    }

    private static String value(EditBox previous, String initialValue) {
        return previous == null ? (initialValue == null ? "" : initialValue) : previous.getValue();
    }

    private EditBox field(String key, int x, int y, int fieldWidth, String initialValue, int maxLength) {
        var field = addRenderableWidget(new EditBox(font, x, y, fieldWidth, 20, label(key)));
        field.setMaxLength(Math.max(maxLength, initialValue.length()));
        field.setValue(initialValue);
        field.setResponder(value -> error = null);
        return field;
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    private void saveMilestone() {
        try {
            String id = stage.getValue().strip();
            String title = name.getValue();
            var milestone = new Milestone(Long.parseLong(xp.getValue().strip()),
                Integer.parseInt(territory.getValue().strip()), id.isEmpty() ? null : id, title.isBlank() ? null : title);
            parent.saveMilestone(index, milestone);
        } catch (NumberFormatException e) {
            showError(label("numbers"));
        } catch (IllegalArgumentException e) {
            showError(Component.literal(e.getMessage()));
        }
    }

    private void removeMilestone() {
        try {
            parent.removeMilestone(index);
        } catch (IllegalArgumentException e) {
            showError(Component.literal(e.getMessage()));
        }
    }

    private void showError(Component message) {
        error = message;
        minecraft.getNarrator().saySystemNow(message);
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
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, ACCENT);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        graphics.text(font, label("xp"), left, top + 25, TEXT);
        graphics.text(font, label("width"), right, top + 25, TEXT);
        graphics.text(font, label("stage_id"), left, top + 62, TEXT);
        graphics.text(font, label("stage_name"), left, top + 99, TEXT);
        var guidance = error == null ? label(index == 0 ? "first" : "stage_help") : error;
        var lines = font.split(guidance, panelWidth);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            graphics.text(font, lines.get(i), left, top + 138 + i * 11, error == null ? SECONDARY : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
