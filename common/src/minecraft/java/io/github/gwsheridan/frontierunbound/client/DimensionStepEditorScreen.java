package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.DimensionEditorScreen.label;

import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Mode;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Step;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class DimensionStepEditorScreen extends Screen {
    private final DimensionRuleEditorScreen parent;
    private final int index;
    private final long storedGate;
    private final Mode mode;
    private final boolean editable;
    private String xp;
    private String territoryWidth;
    private String overworldXp;
    private Component error;
    private int left;
    private int top;
    private int panelWidth;

    DimensionStepEditorScreen(DimensionRuleEditorScreen parent, int index, Step step, Mode mode, boolean editable) {
        super(label(index < 0 ? "add_step" : index == 0 ? "starting_step" : "edit_step"));
        this.parent = parent;
        this.index = index;
        this.mode = mode;
        this.editable = editable;
        storedGate = step == null ? 0 : step.overworldXp();
        xp = step == null ? "" : Long.toString(step.xp());
        territoryWidth = step == null ? "" : Integer.toString(step.width());
        overworldXp = Long.toString(storedGate);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 177) / 2);
        int half = (panelWidth - 6) / 2;
        field("step_xp", left, top + 40, half, xp, editable && index != 0, value -> xp = value);
        field("step_width", left + panelWidth - half, top + 40, half, territoryWidth, editable, value -> territoryWidth = value);
        if (mode == Mode.LINKED) {
            field("step_overworld", left, top + 80, half, overworldXp, editable && index != 0, value -> overworldXp = value);
        }
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, top + 150, editable ? third : panelWidth, this::onClose);
        if (editable) {
            button(label("remove_step"), left + third + 5, top + 150, third,
                () -> parent.removeStep(index)).active = index > 0;
            button(label("save_step"), left + panelWidth - third, top + 150, third, this::save);
        }
    }

    private void field(String key, int x, int y, int size, String value, boolean editable, Consumer<String> responder) {
        var field = addRenderableWidget(new EditBox(font, x, y, size, 20, label(key)));
        field.setMaxLength(24);
        field.setValue(value);
        field.setEditable(editable);
        field.setResponder(updated -> {
            responder.accept(updated);
            error = null;
        });
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    private void save() {
        try {
            long threshold = Long.parseLong(xp.strip());
            long gate = mode == Mode.LINKED ? Long.parseLong(overworldXp.strip()) : storedGate;
            if (index != 0 && threshold <= 0) {
                showError(label("positive_step"));
                return;
            }
            parent.saveStep(index, new Step(threshold, Integer.parseInt(territoryWidth.strip()), gate));
        } catch (NumberFormatException e) {
            showError(label("step_numbers"));
        } catch (IllegalArgumentException e) {
            showError(label("step_range", FrontierSettings.VANILLA_WIDTH));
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
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, 0xffe9bb6b);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        graphics.text(font, label("step_xp"), left, top + 28, 0xfff5e8c5);
        graphics.text(font, label("step_width"), left + panelWidth - (panelWidth - 6) / 2, top + 28, 0xfff5e8c5);
        if (mode == Mode.LINKED) {
            graphics.text(font, label("step_overworld"), left, top + 68, 0xfff5e8c5);
        }
        var message = error == null ? label(index == 0 ? "starting_help" : "step_help") : error;
        var lines = font.split(message, panelWidth);
        for (int i = 0; i < Math.min(lines.size(), 3); i++) {
            graphics.text(font, lines.get(i), left, top + 111 + i * 10, error == null ? 0xffc4d8ca : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
