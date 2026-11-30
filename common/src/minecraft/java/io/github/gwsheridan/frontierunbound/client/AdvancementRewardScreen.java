package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.AdvancementReward;
import io.github.gwsheridan.frontierunbound.progression.AdvancementReward.Scope;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class AdvancementRewardScreen extends Screen {
    private static final String KEY = "frontierunbound.advancement_editor.";
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int GOLD = 0xffe9bb6b;
    private static final int ERROR = 0xffffa99e;
    private static final int ROW_HEIGHT = 22;
    private final WorldSetupScreen parent;
    private final Set<String> datapackRules;
    private final Map<String, Component> titles = new TreeMap<>();
    private final List<Button> rows = new ArrayList<>();
    private FrontierSettings draft;
    private String query = "";
    private List<String> matches = List.of();
    private int page;
    private String selected;
    private String amount = "";
    private Scope scope = Scope.PLAYER;
    private Component status;
    private boolean invalid;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;
    private Button save;

    AdvancementRewardScreen(WorldSetupScreen parent, FrontierSettings draft, Collection<AdvancementHolder> advancements,
                            Set<String> datapackRules) {
        super(label("title"));
        this.parent = parent;
        this.draft = draft;
        this.datapackRules = datapackRules;
        for (var holder : advancements) {
            String id = holder.id().toString();
            if (AdvancementReward.accepts(id)) {
                holder.value().display().ifPresent(display -> titles.put(id, display.title()));
            }
        }
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        if (selected == null) {
            initCatalog();
        } else {
            initRule();
        }
    }

    private void initCatalog() {
        int rowCount = Math.clamp((height - 124) / ROW_HEIGHT, 1, 7);
        top = Math.max(4, (height - 116 - rowCount * ROW_HEIGHT) / 2);
        var search = addRenderableWidget(new EditBox(font, left, top + 19, panelWidth, 20, label("search")));
        search.setMaxLength(256);
        search.setHint(label("search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            page = 0;
            refreshCatalog();
        });
        rows.clear();
        for (int index = 0; index < rowCount; index++) {
            int row = index;
            rows.add(button(CommonComponents.EMPTY, left, top + 44 + index * ROW_HEIGHT, panelWidth,
                () -> openRule(matches.get(page * rows.size() + row))));
        }
        pagerY = top + 45 + rowCount * ROW_HEIGHT;
        int pageButtonWidth = Math.min(76, panelWidth / 4);
        previous = button(label("previous"), left, pagerY, pageButtonWidth, () -> turnPage(-1));
        next = button(label("next"), left + panelWidth - pageButtonWidth, pagerY, pageButtonWidth, () -> turnPage(1));
        int third = (panelWidth - 10) / 3;
        button(label("validate"), left, pagerY + 48, third, this::validate);
        button(label("export"), left + third + 5, pagerY + 48, third, () -> parent.finishAdvancementEditor(draft, true));
        button(CommonComponents.GUI_DONE, left + panelWidth - third, pagerY + 48, third, this::onClose);
        refreshCatalog();
        setInitialFocus(search);
    }

    private void refreshCatalog() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        var ids = new TreeSet<>(titles.keySet());
        ids.addAll(draft.advancementRewards().keySet());
        matches = ids.stream()
            .filter(id -> id.contains(filter) || name(id).getString().toLowerCase(Locale.ROOT).contains(filter))
            .toList();
        page = Math.min(page, pageCount() - 1);
        int start = page * rows.size();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            row.visible = start + i < matches.size();
            row.active = row.visible;
            if (row.visible) {
                String id = matches.get(start + i);
                var reward = draft.advancementRewards().get(id);
                String format = datapackRules.contains(id) ? "configured_datapack" : "configured";
                row.setMessage(reward == null ? name(id) : label(format, name(id), reward.xp()));
                row.setTooltip(Tooltip.create(Component.literal(id)));
            }
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void turnPage(int amount) {
        page += amount;
        refreshCatalog();
    }

    private Component name(String id) {
        var title = titles.get(id);
        return title == null ? Component.literal(id) : title;
    }

    private void openRule(String id) {
        selected = id;
        var reward = draft.advancementRewards().get(id);
        amount = reward == null ? "" : Long.toString(reward.xp());
        scope = reward == null ? Scope.PLAYER : reward.scope();
        status = null;
        invalid = false;
        rebuildWidgets();
    }

    private void initRule() {
        top = Math.max(4, (height - 176) / 2);
        int amountWidth = Math.min(106, panelWidth / 3);
        boolean fromDatapack = datapackRules.contains(selected);
        var xp = addRenderableWidget(new EditBox(font, left, top + 79, amountWidth, 20, label("amount")));
        xp.setMaxLength(7);
        xp.setValue(amount);
        xp.setEditable(!fromDatapack);
        var scopeButton = addRenderableWidget(CycleButton.builder(AdvancementRewardScreen::scopeName, scope).withValues(Scope.values())
            .create(left + amountWidth + 8, top + 79, panelWidth - amountWidth - 8, 20, label("scope"),
                (button, value) -> scope = value));
        scopeButton.active = !fromDatapack;
        if (fromDatapack) {
            button(CommonComponents.GUI_BACK, left, top + 145, panelWidth, this::onClose);
            return;
        }
        xp.setResponder(value -> {
            amount = value;
            invalid = false;
            status = null;
            save.active = parsedAmount() >= 0;
        });
        int third = (panelWidth - 10) / 3;
        button(CommonComponents.GUI_BACK, left, top + 145, third, this::onClose);
        var remove = button(label("remove"), left + third + 5, top + 145, third, this::removeRule);
        remove.active = draft.advancementRewards().containsKey(selected);
        save = button(label("save"), left + panelWidth - third, top + 145, third, this::saveRule);
        save.active = parsedAmount() >= 0;
        setInitialFocus(xp);
    }

    private long parsedAmount() {
        if (amount.isEmpty()) {
            return -1;
        }
        try {
            long xp = Long.parseLong(amount);
            return xp >= 0 && xp <= AdvancementReward.MAX_XP ? xp : -1;
        } catch (NumberFormatException error) {
            return -1;
        }
    }

    private void saveRule() {
        long xp = parsedAmount();
        if (xp < 0) {
            return;
        }
        var updated = new TreeMap<>(draft.advancementRewards());
        updated.put(selected, new AdvancementReward(xp, scope));
        try {
            draft = draft.withAdvancementRewards(updated);
            showCatalog(label("saved"));
        } catch (IllegalArgumentException error) {
            invalid = true;
            status = label("limit", AdvancementReward.MAX_RULES);
        }
    }

    private void removeRule() {
        var updated = new TreeMap<>(draft.advancementRewards());
        updated.remove(selected);
        draft = draft.withAdvancementRewards(updated);
        showCatalog(label("removed"));
    }

    private void validate() {
        draft = draft.withAdvancementRewards(draft.advancementRewards());
        long missing = draft.advancementRewards().keySet().stream().filter(id -> !titles.containsKey(id)).count();
        status = missing == 0 ? label("valid", draft.advancementRewards().size())
            : label("valid_missing", draft.advancementRewards().size(), missing);
    }

    private void showCatalog(Component message) {
        selected = null;
        status = message;
        invalid = false;
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        if (selected != null) {
            showCatalog(null);
        } else {
            parent.finishAdvancementEditor(draft, false);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean fromDatapack = selected != null && datapackRules.contains(selected);
        graphics.centeredText(font, selected == null ? title : label(fromDatapack ? "datapack" : "edit"), width / 2, top, GOLD);
        if (selected == null) {
            if (matches.isEmpty()) {
                graphics.text(font, label("no_results"), left, top + 48, MUTED);
            }
            graphics.centeredText(font, label("page", page + 1, pageCount()), width / 2, pagerY + 6, TEXT);
            drawLines(graphics, status == null ? label("rules", draft.advancementRewards().size()) : status,
                pagerY + 25, MUTED, 2);
        } else {
            drawLines(graphics, name(selected), top + 20, TEXT, 2);
            drawLines(graphics, label(titles.containsKey(selected) ? "id" : "missing_id", selected), top + 42, MUTED, 2);
            graphics.text(font, label("amount"), left, top + 67, TEXT);
            boolean badAmount = !amount.isEmpty() && parsedAmount() < 0;
            var guidance = fromDatapack ? label("datapack_source") : badAmount ? label("range", AdvancementReward.MAX_XP) : label("zero");
            drawLines(graphics, status == null ? guidance : status, top + 108, invalid || badAmount ? ERROR : MUTED, 2);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void drawLines(GuiGraphicsExtractor graphics, Component component, int y, int color, int limit) {
        var lines = font.split(component, panelWidth);
        for (int i = 0; i < Math.min(limit, lines.size()); i++) {
            graphics.text(font, lines.get(i), left, y + 11 * i, color);
        }
    }

    private Button button(Component name, int x, int y, int size, Runnable onPress) {
        return addRenderableWidget(Button.builder(name, button -> onPress.run()).bounds(x, y, size, 20).build());
    }

    private static Component scopeName(Scope value) {
        return label(value == Scope.PLAYER ? "player" : "world");
    }

    private static Component label(String name, Object... args) {
        return Component.translatable(KEY + name, args);
    }
}
