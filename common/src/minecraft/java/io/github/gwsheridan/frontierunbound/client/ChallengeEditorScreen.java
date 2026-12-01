package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.CustomWorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ChallengeEditorScreen extends Screen {
    private static final int ROW_HEIGHT = 25;
    private final WorldSetupScreen parent;
    private final Set<String> datapackIds;
    private final WorldCreationContext world;
    private final boolean editable;
    private final List<ChallengeButton> rows = new ArrayList<>();
    private FrontierSettings draft;
    private List<Row> matches = List.of();
    private String query = "";
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    ChallengeEditorScreen(WorldSetupScreen parent, FrontierSettings draft, Set<String> datapackIds,
                          WorldCreationContext world, boolean editable) {
        super(label("title"));
        this.parent = parent;
        this.draft = draft;
        this.datapackIds = datapackIds;
        this.world = world;
        this.editable = editable;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(416, width - 16);
        left = (width - panelWidth) / 2;
        int count = Math.clamp((height - 128) / ROW_HEIGHT, 1, 8);
        top = Math.max(5, (height - 118 - count * ROW_HEIGHT) / 2);
        var search = addRenderableWidget(new EditBox(font, left, top + 34, panelWidth, 20, label("search")));
        search.setMaxLength(128);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            refresh();
        });
        rows.clear();
        for (int index = 0; index < count; index++) {
            rows.add(addRenderableWidget(new ChallengeButton(top + 59 + index * ROW_HEIGHT)));
        }
        pagerY = top + 61 + count * ROW_HEIGHT;
        previous = button(label("previous"), left, pagerY, 65, () -> turnPage(-1));
        next = button(label("next"), left + panelWidth - 65, pagerY, 65, () -> turnPage(1));
        int third = (panelWidth - 12) / 3;
        button(editable ? CommonComponents.GUI_CANCEL : CommonComponents.GUI_BACK, left, pagerY + 36,
            editable ? third : panelWidth, this::onClose);
        if (editable) {
            var add = button(label("add"), (width - third) / 2, pagerY + 36, third, () -> open(null));
            add.active = draft.customChallenges().size() < CustomWorldChallenge.MAX_CHALLENGES;
            if (!add.active) {
                add.setTooltip(Tooltip.create(label("limit", CustomWorldChallenge.MAX_CHALLENGES)));
            }
            button(label("apply"), left + panelWidth - third, pagerY + 36, third, () -> parent.finishChallengeEditor(draft));
        }
        refresh();
        setInitialFocus(search);
    }

    private void refresh() {
        var entries = new ArrayList<Row>();
        for (var custom : draft.customChallenges()) {
            entries.add(new Row(custom.id(), Component.literal(custom.name()), Component.literal(custom.description()),
                custom.rule(), null, custom, datapackIds.contains(custom.id()) ? "datapack" : "custom"));
        }
        for (var bundled : WorldChallenge.CATALOG) {
            String id = bundled.id();
            entries.add(new Row(id, Component.translatable("frontierunbound.challenge." + id + ".title"),
                Component.translatable("frontierunbound.challenge." + id + ".description"), bundled.rule(draft), bundled, null, "bundled"));
        }
        String filter = query.strip().toLowerCase(Locale.ROOT);
        matches = entries.stream().filter(row -> row.id().contains(filter)
            || row.name().getString().toLowerCase(Locale.ROOT).contains(filter)).toList();
        page = Math.clamp(page, 0, pageCount() - 1);
        showPage();
    }

    private void showPage() {
        int start = page * rows.size();
        for (int index = 0; index < rows.size(); index++) {
            rows.get(index).show(start + index < matches.size() ? matches.get(start + index) : null);
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void turnPage(int offset) {
        page += offset;
        showPage();
    }

    private void open(Row row) {
        boolean datapack = row != null && datapackIds.contains(row.id());
        minecraft.gui.setScreen(new ChallengeRuleEditorScreen(this, world, row, editable && !datapack, datapack));
    }

    void saveBundled(String id, Rule rule) {
        var bundled = new HashMap<>(draft.worldChallenges());
        bundled.put(id, rule);
        draft = draft.withChallengeRules(bundled, draft.customChallenges());
        minecraft.gui.setScreen(this);
    }

    boolean hasCustomId(String id) {
        return draft.customChallenges().stream().anyMatch(challenge -> challenge.id().equals(id));
    }

    void saveCustom(CustomWorldChallenge previous, CustomWorldChallenge updated) {
        var custom = new ArrayList<>(draft.customChallenges());
        if (previous == null) {
            custom.add(updated);
        } else if (updated == null) {
            custom.remove(previous);
        } else {
            custom.set(custom.indexOf(previous), updated);
        }
        draft = draft.withChallengeRules(draft.worldChallenges(), custom);
        if (previous == null) {
            query = updated.id();
            page = 0;
        }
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
        graphics.text(font, label("search"), left, top + 22, 0xffc4d8ca);
        if (matches.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 66, 0xffc4d8ca);
        }
        graphics.centeredText(font, label("page", matches.size(), page + 1, pageCount()), width / 2, pagerY + 6, 0xfff5e8c5);
        graphics.text(font, label(editable ? "list_help" : "locked"), left, pagerY + 23, 0xffc4d8ca);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component label(String key, Object... args) {
        return Component.translatable("frontierunbound.challenge_editor." + key, args);
    }

    record Row(String id, Component name, Component description, Rule rule, WorldChallenge bundled,
               CustomWorldChallenge custom, String source) {}

    private final class ChallengeButton extends Button {
        private Row row;
        private Component details;

        ChallengeButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 2, CommonComponents.EMPTY,
                button -> open(((ChallengeButton) button).row), DEFAULT_NARRATION);
        }

        void show(Row row) {
            this.row = row;
            visible = active = row != null;
            if (visible) {
                var source = label(row.source());
                details = row.rule().target() == 0 ? label("disabled", source)
                    : label("details", source, row.rule().target(), row.rule().xp());
                setMessage(row.name().copy().append(" · ").append(details));
                setTooltip(Tooltip.create(Component.literal(row.id() + "\n").append(row.description())));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int y = getY();
            boolean highlighted = isHoveredOrFocused();
            graphics.fill(left, y, left + panelWidth, y + getHeight(), highlighted ? 0xff324a3b : 0xff202f29);
            graphics.fill(left, y, left + 2, y + getHeight(), highlighted ? 0xffe9bb6b : 0xff637c69);
            graphics.enableScissor(left + 6, y, left + panelWidth - 6, y + getHeight());
            graphics.text(font, row.name(), left + 7, y + 2, 0xfff5e8c5);
            graphics.text(font, details, left + 7, y + 13, 0xffc4d8ca);
            graphics.disableScissor();
        }
    }
}
