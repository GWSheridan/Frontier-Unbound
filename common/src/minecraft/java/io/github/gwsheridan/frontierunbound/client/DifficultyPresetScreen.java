package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.DifficultyEditorScreen.label;

import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets;
import io.github.gwsheridan.frontierunbound.progression.DifficultyPresets.Definition;
import java.math.BigDecimal;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class DifficultyPresetScreen extends Screen {
    private final DifficultyEditorScreen parent;
    private final String originalId;
    private final Definition original;
    private final boolean datapack;
    private final boolean selected;
    private EditBox id;
    private EditBox name;
    private EditBox multiplier;
    private Component error;
    private int left;
    private int top;
    private int panelWidth;

    DifficultyPresetScreen(DifficultyEditorScreen parent, String id, Definition original, boolean datapack, boolean selected) {
        super(label(datapack ? "datapack_title" : id == null ? "add" : "edit"));
        this.parent = parent;
        originalId = id;
        this.original = original;
        this.datapack = datapack;
        this.selected = selected;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 202) / 2);
        id = field("id", top + 36, value(id, originalId == null ? "" : originalId), 128, originalId == null);
        name = field("name", top + 72, value(name, original == null ? "" : original.name()), DifficultyPresets.MAX_NAME, !datapack);
        multiplier = field("multiplier", top + 108,
            value(multiplier, original == null ? "1" : original.multiplier().toPlainString()), 32, !datapack);
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, top + 171, datapack ? panelWidth : third, this::onClose);
        if (!datapack) {
            if (originalId != null) {
                var remove = button(label("remove"), left + third + 5, top + 171, third, () -> parent.removePreset(originalId));
                remove.active = !selected;
                if (selected) {
                    remove.setTooltip(Tooltip.create(label("selected")));
                }
            }
            button(label("save"), left + panelWidth - third, top + 171, third, this::savePreset);
            setInitialFocus(originalId == null ? id : name);
        }
    }

    private static String value(EditBox field, String initial) {
        return field == null ? initial : field.getValue();
    }

    private EditBox field(String key, int y, String initial, int limit, boolean editable) {
        var field = addRenderableWidget(new EditBox(font, left, y, panelWidth, 20, label(key)));
        field.setMaxLength(limit);
        field.setValue(initial);
        field.setEditable(editable);
        field.setResponder(value -> error = null);
        return field;
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    private void savePreset() {
        try {
            var preset = new Definition(name.getValue(), new BigDecimal(multiplier.getValue().strip()));
            parent.savePreset(id.getValue().strip(), preset, originalId == null);
        } catch (NumberFormatException e) {
            showError(label("range"));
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
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, 0xffe9bb6b);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        graphics.text(font, label("id"), left, top + 24, 0xfff5e8c5);
        graphics.text(font, label("name"), left, top + 60, 0xfff5e8c5);
        graphics.text(font, label("multiplier"), left, top + 96, 0xfff5e8c5);
        var guidance = error == null ? label(datapack ? "datapack_help" : "range") : error;
        var lines = font.split(guidance, panelWidth);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            graphics.text(font, lines.get(i), left, top + 134 + i * 11, error == null ? 0xffc4d8ca : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
