package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.Activity;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.RewardRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class RewardRulesScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private final WorldSetupScreen parent;
    private final WorldCreationContext world;
    private final List<RewardRule> rules;
    private final List<RuleButton> rows = new ArrayList<>();
    private List<Integer> matches = List.of();
    private String query = "";
    private int selectedIndex = -1;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    RewardRulesScreen(WorldSetupScreen parent, List<RewardRule> rules, WorldCreationContext world) {
        super(label("title"));
        this.parent = parent;
        this.rules = new ArrayList<>(rules);
        this.world = world;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(400, width - 16);
        left = (width - panelWidth) / 2;
        int rowCount = Math.clamp((height - 122) / ROW_HEIGHT, 1, 8);
        top = Math.max(4, (height - 118 - rowCount * ROW_HEIGHT) / 2);
        var search = addRenderableWidget(new EditBox(font, left, top + 31, panelWidth, 20, label("search_title")));
        search.setMaxLength(256);
        search.setHint(label("search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            findMatches();
        });
        rows.clear();
        for (int i = 0; i < rowCount; i++) {
            rows.add(addRenderableWidget(new RuleButton(top + 56 + i * ROW_HEIGHT)));
        }
        pagerY = top + 58 + rowCount * ROW_HEIGHT;
        previous = button(label("previous"), left, pagerY, 66, () -> turnPage(-1));
        next = button(label("next"), left + panelWidth - 66, pagerY, 66, () -> turnPage(1));
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_CANCEL, left, pagerY + 35, third, this::onClose);
        var add = button(label("add"), left + third + 5, pagerY + 35, third, () -> openRule(-1));
        add.active = rules.size() < FrontierSettings.MAX_REWARD_RULES;
        if (!add.active) {
            add.setTooltip(Tooltip.create(label("limit", FrontierSettings.MAX_REWARD_RULES)));
        }
        button(label("apply"), left + panelWidth - third, pagerY + 35, third, () -> parent.finishRewardRuleEditor(rules));
        if (selectedIndex >= 0) {
            page = selectedIndex / rows.size();
            selectedIndex = -1;
        }
        findMatches();
        setInitialFocus(search);
    }

    private void findMatches() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        matches = IntStream.range(0, rules.size()).filter(index -> {
            var rule = rules.get(index);
            return filter.isEmpty() || rule.selector().contains(filter)
                || (rule.dimension() != null && rule.dimension().contains(filter))
                || activityName(rule.activity()).getString().toLowerCase(Locale.ROOT).contains(filter);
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

    private void openRule(int index) {
        RewardRule rule = index < 0 ? null : rules.get(index);
        minecraft.gui.setScreen(new RewardRuleScreen(this, world, index, rule, rules.size()));
    }

    void saveRule(int index, int destination, RewardRule rule) {
        if (index >= 0) {
            rules.remove(index);
        }
        rules.add(destination, rule);
        query = "";
        selectedIndex = destination;
        minecraft.gui.setScreen(this);
    }

    void removeRule(int index) {
        rules.remove(index);
        minecraft.gui.setScreen(this);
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
        graphics.text(font, label("search_title"), left, top + 20, 0xffc4d8ca);
        if (matches.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 65, 0xffc4d8ca);
        }
        graphics.centeredText(font, label("page", matches.size(), page + 1, pageCount()), width / 2, pagerY + 6, 0xfff5e8c5);
        graphics.text(font, label("order"), left, pagerY + 23, 0xffc4d8ca);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component activityName(Activity activity) {
        return label("activity." + activity.name().toLowerCase(Locale.ROOT));
    }

    static Component label(String suffix, Object... values) {
        return Component.translatable("frontierunbound.reward_editor." + suffix, values);
    }

    private final class RuleButton extends Button {
        private int index;
        private Component name;
        private Component details;

        RuleButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 2, CommonComponents.EMPTY,
                button -> openRule(((RuleButton) button).index), DEFAULT_NARRATION);
        }

        void show(int ruleIndex) {
            index = ruleIndex;
            visible = active = index >= 0;
            if (!visible) {
                return;
            }
            var rule = rules.get(index);
            name = label("rule", index + 1, activityName(rule.activity()), rule.selector());
            details = label("rule_details", rule.xp(), rule.dimension() == null ? label("any_dimension") : rule.dimension());
            setMessage(name.copy().append(" · ").append(details));
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            graphics.fill(x, y, x + getWidth(), y + getHeight(), isHoveredOrFocused() ? 0xff324a3b : 0xff202f29);
            graphics.fill(x, y, x + 2, y + getHeight(), isHoveredOrFocused() ? 0xffe9bb6b : 0xff637c69);
            graphics.enableScissor(x + 6, y, x + getWidth() - 6, y + getHeight());
            graphics.text(font, name, x + 7, y + 1, 0xfff5e8c5);
            graphics.text(font, details, x + 7, y + 11, 0xffc4d8ca);
            graphics.disableScissor();
        }
    }
}
