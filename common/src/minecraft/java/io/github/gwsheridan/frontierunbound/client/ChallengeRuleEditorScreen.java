package io.github.gwsheridan.frontierunbound.client;

import static io.github.gwsheridan.frontierunbound.client.ChallengeEditorScreen.label;

import io.github.gwsheridan.frontierunbound.FrontierDatapackSettings;
import io.github.gwsheridan.frontierunbound.client.ChallengeEditorScreen.Row;
import io.github.gwsheridan.frontierunbound.client.RegistryBrowserCatalog.Category;
import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge.Trigger;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge.Rule;
import java.io.IOException;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ChallengeRuleEditorScreen extends Screen {
    private final ChallengeEditorScreen parent;
    private final WorldCreationContext world;
    private final Row row;
    private final boolean custom;
    private final boolean editable;
    private final boolean datapack;
    private String id;
    private String name;
    private String description;
    private String entry;
    private Trigger trigger;
    private String target;
    private String reward;
    private Component error;
    private int left;
    private int right;
    private int top;
    private int panelWidth;
    private int numberY;
    private int actionY;

    ChallengeRuleEditorScreen(ChallengeEditorScreen parent, WorldCreationContext world, Row row, boolean editable, boolean datapack) {
        super(row == null ? label("add") : row.bundled() == null ? label("custom_rule") : row.name());
        this.parent = parent;
        this.world = world;
        this.row = row;
        this.editable = editable;
        this.datapack = datapack;
        custom = row == null || row.bundled() == null;
        var definition = row == null ? null : row.custom();
        id = row == null ? "" : row.id();
        name = definition == null ? "" : definition.name();
        description = definition == null ? "" : definition.description();
        entry = definition == null ? "" : definition.entry();
        trigger = definition == null ? Trigger.MINE_BLOCK : definition.trigger();
        target = row == null ? "1" : Integer.toString(row.rule().target());
        reward = row == null ? "0" : Integer.toString(row.rule().xp());
    }

    @Override
    protected void init() {
        panelWidth = Math.min(416, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(3, (height - (custom ? 238 : 161)) / 2);
        int half = (panelWidth - 6) / 2;
        right = left + panelWidth - half;
        if (custom) {
            field("id", left, top + 37, half, id, CustomWorldChallenge.MAX_ID, editable && row == null, value -> id = value);
            field("name", right, top + 37, half, name, CustomWorldChallenge.MAX_NAME, editable, value -> name = value);
            field("description", left, top + 73, panelWidth, description, CustomWorldChallenge.MAX_DESCRIPTION,
                editable, value -> description = value);
            var triggerButton = addRenderableWidget(CycleButton.builder(ChallengeRuleEditorScreen::triggerName, trigger)
                .withValues(Trigger.values()).create(left, top + 97, half, 20, label("trigger"), (button, value) -> {
                    trigger = value;
                    error = null;
                }));
            triggerButton.active = editable;
            button(label("pick"), right, top + 97, half, this::pickEntry).active = editable;
            field("entry", left, top + 133, panelWidth, entry, CustomWorldChallenge.MAX_ENTRY, editable, value -> entry = value);
        }
        numberY = top + (custom ? 169 : 83);
        field("target", left, numberY, half, target, 12, editable, value -> target = value);
        field("reward", right, numberY, half, reward, 12, editable, value -> reward = value);
        actionY = top + (custom ? 215 : 138);
        int third = (panelWidth - 12) / 3;
        button(CommonComponents.GUI_BACK, left, actionY, editable ? third : panelWidth, this::onClose);
        if (editable) {
            if (row != null && custom) {
                button(label("remove"), (width - third) / 2, actionY, third, () -> parent.saveCustom(row.custom(), null));
            }
            button(label("save"), left + panelWidth - third, actionY, third, this::save);
        }
    }

    private void field(String key, int x, int y, int size, String value, int max, boolean writable, Consumer<String> onChange) {
        var box = addRenderableWidget(new EditBox(font, x, y, size, 20, label(key)));
        box.setMaxLength(max);
        box.setValue(value);
        box.setEditable(writable);
        if (!writable) {
            box.setTooltip(Tooltip.create(Component.literal(value)));
        }
        box.setResponder(updated -> {
            onChange.accept(updated);
            error = null;
        });
    }

    private void pickEntry() {
        Category category = trigger == Trigger.MINE_BLOCK ? Category.BLOCKS : Category.ENTITIES;
        minecraft.gui.setScreen(new RegistryBrowserScreen(this, world, category, value -> {
            if (value.length() > CustomWorldChallenge.MAX_ENTRY) {
                showError(label("long_entry", CustomWorldChallenge.MAX_ENTRY));
            } else {
                entry = value;
                error = null;
            }
        }));
    }

    private void save() {
        int count;
        int xp;
        try {
            count = Integer.parseInt(target.strip());
            xp = Integer.parseInt(reward.strip());
        } catch (NumberFormatException e) {
            showError(label("whole_numbers"));
            return;
        }
        int minimum = custom ? 1 : 0;
        int maximum = row != null && row.bundled() == WorldChallenge.WORKSHOPS
            ? WorldChallenge.WORKSTATION_IDS.size() : Rule.MAX_VALUE;
        if (count < minimum || count > maximum || xp < 0 || xp > Rule.MAX_VALUE) {
            showError(label("bounds", minimum, maximum, Rule.MAX_VALUE));
            return;
        }
        var rule = new Rule(count, xp);
        if (!custom) {
            parent.saveBundled(row.id(), rule);
            return;
        }
        if (name.isBlank() || description.isBlank()) {
            showError(label("missing_text"));
            return;
        }
        if (row == null && parent.hasCustomId(id.strip())) {
            showError(label("duplicate", id.strip()));
            return;
        }
        try {
            var definition = new CustomWorldChallenge(id.strip(), name.strip(), description.strip(), trigger, entry.strip(), rule);
            FrontierDatapackSettings.validateChallengeEntry(definition);
            parent.saveCustom(row == null ? null : row.custom(), definition);
        } catch (IOException e) {
            showError(label("unknown_entry", entry.strip()));
        } catch (IllegalArgumentException e) {
            showError(label("invalid_custom"));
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
        if (custom) {
            caption(graphics, "id", left, top + 25);
            caption(graphics, "name", right, top + 25);
            caption(graphics, "description", left, top + 61);
            caption(graphics, "entry", left, top + 121);
        } else {
            graphics.text(font, label("bundled_header", row.id()), left, top + 25, 0xffc4d8ca);
            description(graphics, row.description(), top + 44, 0xfff5e8c5);
        }
        caption(graphics, "target", left, numberY - 12);
        caption(graphics, "reward", right, numberY - 12);
        Component message = error == null ? label(datapack ? "datapack_help" : !editable ? "locked"
            : custom ? "custom_help" : "bundled_help") : error;
        description(graphics, message, numberY + 24, error == null ? 0xffc4d8ca : 0xffffa99e);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void description(GuiGraphicsExtractor graphics, Component message, int y, int color) {
        var lines = font.split(message, panelWidth);
        for (int index = 0; index < Math.min(lines.size(), 2); index++) {
            graphics.text(font, lines.get(index), left, y + index * 10, color);
        }
    }

    private void caption(GuiGraphicsExtractor graphics, String key, int x, int y) {
        graphics.text(font, label(key), x, y, 0xfff5e8c5);
    }

    private Button button(Component text, int x, int y, int size, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, size, 20).build());
    }

    private static Component triggerName(Trigger trigger) {
        return label("trigger." + trigger.name().toLowerCase(Locale.ROOT));
    }
}
