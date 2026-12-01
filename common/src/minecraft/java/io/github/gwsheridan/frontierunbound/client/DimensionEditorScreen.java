package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules.Rule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class DimensionEditorScreen extends Screen {
    private static final String FALLBACK = "*";
    private static final int ROW_HEIGHT = 25;
    private final WorldSetupScreen parent;
    private final Set<String> datapackIds;
    private final boolean editable;
    private final TreeMap<String, String> dimensions = new TreeMap<>();
    private final List<DimensionButton> rows = new ArrayList<>();
    private DimensionRules draft;
    private List<String> matches = List.of();
    private String query = "";
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    DimensionEditorScreen(WorldSetupScreen parent, DimensionRules draft, Set<String> datapackIds,
                          WorldCreationContext world, boolean editable) {
        super(label("title"));
        this.parent = parent;
        this.draft = draft;
        this.datapackIds = datapackIds;
        this.editable = editable;
        var catalog = new RegistryBrowserCatalog(world);
        for (var entry : catalog.entries(RegistryBrowserCatalog.Category.DIMENSIONS)) {
            if (!entry.id().equals(DimensionRules.OVERWORLD)) {
                dimensions.put(entry.id(), entry.name());
            }
        }
        dimensions.put(FALLBACK, label("fallback").getString());
    }

    @Override
    protected void init() {
        panelWidth = Math.min(400, width - 16);
        left = (width - panelWidth) / 2;
        int count = Math.clamp((height - 153) / ROW_HEIGHT, 1, 8);
        top = Math.max(4, (height - 146 - count * ROW_HEIGHT) / 2);
        var toggle = addRenderableWidget(CycleButton.onOffBuilder(draft.enabled())
            .create(left, top + 22, panelWidth, 20, label("enabled"),
                (button, enabled) -> draft = draft.withEnabled(enabled)));
        toggle.active = editable;
        var search = addRenderableWidget(new EditBox(font, left, top + 59, panelWidth, 20, label("search")));
        search.setMaxLength(256);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            refresh();
        });
        rows.clear();
        for (int i = 0; i < count; i++) {
            rows.add(addRenderableWidget(new DimensionButton(top + 84 + i * ROW_HEIGHT)));
        }
        pagerY = top + 86 + count * ROW_HEIGHT;
        previous = button(label("previous"), left, pagerY, 66, () -> {
            page--;
            refresh();
        });
        next = button(label("next"), left + panelWidth - 66, pagerY, 66, () -> {
            page++;
            refresh();
        });
        int half = (panelWidth - 6) / 2;
        button(editable ? CommonComponents.GUI_CANCEL : CommonComponents.GUI_BACK, left, pagerY + 36,
            editable ? half : panelWidth, this::onClose);
        if (editable) {
            button(label("apply"), left + panelWidth - half, pagerY + 36, half, () -> parent.finishDimensionEditor(draft));
        }
        refresh();
        setInitialFocus(search);
    }

    private void refresh() {
        var available = new TreeMap<>(dimensions);
        draft.rules().keySet().forEach(id -> available.putIfAbsent(id, id));
        String filter = query.strip().toLowerCase(Locale.ROOT);
        matches = available.entrySet().stream()
            .filter(entry -> entry.getKey().contains(filter) || entry.getValue().toLowerCase(Locale.ROOT).contains(filter))
            .map(Map.Entry::getKey).toList();
        page = Math.clamp(page, 0, pageCount() - 1);
        int start = page * rows.size();
        var configured = draft.enabled() ? draft : draft.withEnabled(true);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).show(start + i < matches.size() ? matches.get(start + i) : null, configured);
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void openRule(String id) {
        var configured = draft.enabled() ? draft : draft.withEnabled(true);
        var rule = draft.rules().get(id);
        var effective = rule == null ? configured.rule(id) : rule;
        boolean canEdit = editable && !datapackIds.contains(id)
            && (rule != null || draft.rules().size() < DimensionRules.MAX_DIMENSIONS);
        minecraft.gui.setScreen(new DimensionRuleEditorScreen(this, id, effective, rule != null, canEdit,
            datapackIds.contains(id)));
    }

    void saveRule(String id, Rule rule) {
        if (!editable || datapackIds.contains(id)) {
            return;
        }
        var rules = new HashMap<>(draft.rules());
        if (rule == null) {
            rules.remove(id);
        } else {
            rules.put(id, rule);
        }
        draft = new DimensionRules(draft.enabled(), rules);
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
        graphics.text(font, label("search"), left, top + 47, 0xffc4d8ca);
        if (matches.isEmpty()) {
            graphics.centeredText(font, label("empty"), width / 2, top + 92, 0xffc4d8ca);
        }
        graphics.centeredText(font, label("page", page + 1, pageCount()), width / 2, pagerY + 6, 0xfff5e8c5);
        graphics.text(font, label(editable ? "list_help" : "locked"), left, pagerY + 24, 0xffc4d8ca);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private Button button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        return addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    static Component label(String key, Object... args) {
        return Component.translatable("frontierunbound.dimension_editor." + key, args);
    }

    private final class DimensionButton extends Button {
        private String id;
        private Component name;
        private Component details;

        DimensionButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 2, CommonComponents.EMPTY,
                button -> openRule(((DimensionButton) button).id), DEFAULT_NARRATION);
        }

        void show(String id, DimensionRules configured) {
            this.id = id;
            visible = active = id != null;
            if (!visible) {
                return;
            }
            boolean explicit = configured.rules().containsKey(id);
            boolean inherited = !explicit && configured.rule(id) != null;
            name = Component.literal(dimensions.getOrDefault(id, id));
            Component status = datapackIds.contains(id) ? label("datapack") : explicit ? label("preset")
                : inherited ? label("inherits") : label("unmanaged");
            details = label("row", id, status);
            setMessage(name.copy().append(" · ").append(details));
            boolean atLimit = configured.rules().size() >= DimensionRules.MAX_DIMENSIONS;
            active = explicit || inherited || (editable && !atLimit);
            setTooltip(Tooltip.create(!explicit && atLimit && editable ? label("limit", DimensionRules.MAX_DIMENSIONS) : getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int y = getY();
            boolean highlighted = active && isHoveredOrFocused();
            graphics.fill(left, y, left + panelWidth, y + getHeight(), highlighted ? 0xff324a3b : 0xff202f29);
            graphics.fill(left, y, left + 2, y + getHeight(), highlighted ? 0xffe9bb6b : 0xff637c69);
            graphics.enableScissor(left + 6, y, left + panelWidth - 6, y + getHeight());
            graphics.text(font, name, left + 7, y + 2, active ? 0xfff5e8c5 : 0xffa2b0a6);
            graphics.text(font, details, left + 7, y + 13, 0xffc4d8ca);
            graphics.disableScissor();
        }
    }
}
