package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.RewardRulesScreen.label;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Activity;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.RewardRule;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class RewardRuleScreen extends Screen {
    private final RewardRulesScreen parent;
    private final WorldCreationContext world;
    private final int index;
    private final int maxPosition;
    private Activity activity;
    private String selector;
    private String dimension;
    private String amount;
    private String position;
    private Component error;
    private RewardRule validRule;
    private int destination;
    private int left;
    private int top;
    private int panelWidth;
    private int rightColumn;
    private Button save;

    RewardRuleScreen(RewardRulesScreen parent, WorldCreationContext world, int index, RewardRule rule, int count) {
        super(label(index < 0 ? "add" : "edit"));
        this.parent = parent;
        this.world = world;
        this.index = index;
        maxPosition = count + (index < 0 ? 1 : 0);
        activity = rule == null ? Activity.MINE : rule.activity();
        selector = rule == null ? "" : rule.selector();
        dimension = rule == null || rule.dimension() == null ? "" : rule.dimension();
        amount = rule == null ? "0" : Long.toString(rule.xp());
        position = Integer.toString(index < 0 ? 1 : index + 1);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 197) / 2);
        int smallField = 112;
        rightColumn = left + panelWidth - smallField;
        addRenderableWidget(CycleButton.builder(RewardRulesScreen::activityName, activity).withValues(Activity.values())
            .create(left, top + 28, panelWidth - smallField - 8, 20, label("activity"), (button, value) -> {
                activity = value;
                validateForm();
            }));
        field("position", rightColumn, top + 28, smallField, position, 12, value -> position = value);
        var target = field("selector", left, top + 65, panelWidth - 94, selector, 256, value -> selector = value);
        button(label("browse"), left + panelWidth - 86, top + 65, 86, () -> minecraft.gui.setScreen(new RegistryBrowserScreen(this, world)));
        field("dimension", left, top + 102, panelWidth - smallField - 8, dimension, 256, value -> dimension = value);
        field("amount", rightColumn, top + 102, smallField, amount, 32, value -> amount = value);
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, top + 161, third, this::onClose);
        if (index >= 0) {
            button(label("remove"), left + third + 5, top + 161, third, () -> parent.removeRule(index));
        }
        save = button(label("save"), left + panelWidth - third, top + 161, third, () -> parent.saveRule(index, destination, validRule));
        validateForm();
        setInitialFocus(target);
    }

    private EditBox field(String key, int x, int y, int fieldWidth, String value, int max, Consumer<String> update) {
        var box = addRenderableWidget(new EditBox(font, x, y, fieldWidth, 20, label(key)));
        box.setMaxLength(Math.max(max, value.length()));
        box.setValue(value);
        box.setResponder(text -> {
            update.accept(text);
            validateForm();
        });
        return box;
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    private void validateForm() {
        validRule = null;
        error = null;
        long xp;
        try {
            xp = Long.parseLong(amount.strip());
            if (xp < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            error = label("invalid_amount");
            save.active = false;
            return;
        }
        try {
            destination = Integer.parseInt(position.strip()) - 1;
            if (destination < 0 || destination >= maxPosition) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException exception) {
            error = label("invalid_position", maxPosition);
            save.active = false;
            return;
        }
        String targetDimension = dimension.strip();
        try {
            validRule = new RewardRule(activity, selector.strip(), targetDimension.isEmpty() ? null : targetDimension, xp);
        } catch (IllegalArgumentException exception) {
            if (!selector.isBlank() || !targetDimension.isEmpty()) {
                error = Component.literal(exception.getMessage());
            }
        }
        save.active = validRule != null;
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
        graphics.text(font, label("position"), rightColumn, top + 18, 0xfff5e8c5);
        graphics.text(font, label("selector"), left, top + 53, 0xfff5e8c5);
        graphics.text(font, label("dimension"), left, top + 90, 0xfff5e8c5);
        graphics.text(font, label("amount"), rightColumn, top + 90, 0xfff5e8c5);
        var guidance = error == null ? label("selectors") : error;
        var lines = font.split(guidance, panelWidth);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.text(font, lines.get(i), left, top + 129 + i * 11, error == null ? 0xffc4d8ca : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
