package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.client.RegistryBrowserCatalog.Category;
import io.github.gwsheridan.frontierunbound.client.RegistryBrowserCatalog.Entry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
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

final class RegistryBrowserScreen extends Screen {
    private static final String KEY = "frontierunbound.registry_browser.";
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private static final int ROW_HEIGHT = 28;
    private static final Comparator<Entry> BY_ID = Comparator.comparing(Entry::id).thenComparing(Entry::name);
    private static final Comparator<Entry> BY_NAME = Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER).thenComparing(BY_ID);

    private final Screen parent;
    private final RegistryBrowserCatalog catalog;
    private final Consumer<String> selection;
    private final EnumMap<Category, List<Entry>> entries = new EnumMap<>(Category.class);
    private final List<ResultButton> rows = new ArrayList<>();
    private Category category;
    private Sort sort = Sort.ID;
    private String query = "";
    private List<Entry> matches = List.of();
    private String copied;
    private int page;
    private int left;
    private int top;
    private int panelWidth;
    private int pagerY;
    private Button previous;
    private Button next;

    RegistryBrowserScreen(Screen parent, WorldCreationContext world) {
        this(parent, world, Category.BLOCKS, null);
    }

    RegistryBrowserScreen(Screen parent, WorldCreationContext world, Category category, Consumer<String> selection) {
        super(selection == null ? message("title") : message("pick_title", option("category", category)));
        this.parent = parent;
        this.category = category;
        this.selection = selection;
        catalog = new RegistryBrowserCatalog(world);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(420, width - 16);
        left = (width - panelWidth) / 2;
        int rowCount = Math.clamp((height - 138) / ROW_HEIGHT, 1, 8);
        top = Math.max(4, (height - (128 + rowCount * ROW_HEIGHT)) / 2);
        var search = addRenderableWidget(new EditBox(font, left, top + 21, panelWidth, 20, message("search")));
        search.setMaxLength(256);
        search.setHint(message("search"));
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            filter();
        });
        int sortWidth = 112;
        if (selection == null) {
            addRenderableWidget(CycleButton.builder((Category value) -> option("category", value), category)
                .withValues(Category.values()).create(left, top + 45, panelWidth - sortWidth - 5, 20, message("category"),
                    (button, value) -> {
                        category = value;
                        filter();
                    }));
        }
        addRenderableWidget(CycleButton.builder((Sort value) -> option("sort", value), sort)
            .withValues(Sort.values()).create(left + panelWidth - sortWidth, top + 45, sortWidth, 20, message("sort"),
                (button, value) -> {
                    sort = value;
                    filter();
                }));
        rows.clear();
        for (int index = 0; index < rowCount; index++) {
            rows.add(addRenderableWidget(new ResultButton(top + 70 + index * ROW_HEIGHT)));
        }
        pagerY = top + 72 + rowCount * ROW_HEIGHT;
        previous = button(message("previous"), left, pagerY, 68, () -> turnPage(-1));
        next = button(message("next"), left + panelWidth - 68, pagerY, 68, () -> turnPage(1));
        button(CommonComponents.GUI_BACK, left, pagerY + 34, panelWidth, this::onClose);
        findMatches();
        setInitialFocus(search);
    }

    private void filter() {
        page = 0;
        copied = null;
        findMatches();
    }

    private void findMatches() {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        matches = entries.computeIfAbsent(category, catalog::entries).stream()
            .filter(entry -> entry.id().contains(filter) || entry.name().toLowerCase(Locale.ROOT).contains(filter))
            .sorted(sort == Sort.NAME ? BY_NAME : BY_ID).toList();
        page = Math.min(page, pageCount() - 1);
        refreshRows();
    }

    private void refreshRows() {
        int start = page * rows.size();
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).show(start + i < matches.size() ? matches.get(start + i) : null);
        }
        previous.active = page > 0;
        next.active = page + 1 < pageCount();
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void turnPage(int step) {
        page += step;
        refreshRows();
    }

    private Button button(Component label, int x, int y, int size, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, size, 20).build());
    }

    private void select(Entry entry) {
        if (selection != null) {
            selection.accept(entry.id());
            onClose();
            return;
        }
        minecraft.keyboardHandler.setClipboard(entry.id());
        copied = entry.id();
        minecraft.getNarrator().saySystemNow(message("copied", copied));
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
        if (matches.isEmpty()) {
            graphics.centeredText(font, message("empty"), width / 2, top + 83, SECONDARY);
        }
        graphics.centeredText(font, message("results", matches.size(), page + 1, pageCount()), width / 2, pagerY + 6, TEXT);
        var status = selection != null ? message("pick_hint")
            : copied == null ? message("copy_hint") : message("copied", copied);
        graphics.text(font, fit(status.getString(), panelWidth), left, pagerY + 23, copied == null ? SECONDARY : ACCENT);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private String fit(String text, int available) {
        return font.width(text) <= available ? text : font.plainSubstrByWidth(text, available - font.width("…")) + "…";
    }

    private static Component option(String key, Enum<?> value) {
        return message(key + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private static Component message(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    private enum Sort { ID, NAME }

    private final class ResultButton extends Button {
        private Entry entry;

        ResultButton(int y) {
            super(left, y, panelWidth, ROW_HEIGHT - 3, CommonComponents.EMPTY,
                button -> select(((ResultButton) button).entry), DEFAULT_NARRATION);
        }

        void show(Entry value) {
            entry = value;
            visible = active = entry != null;
            if (visible) {
                setMessage(message("entry", entry.name(), entry.id()));
                setTooltip(Tooltip.create(Component.literal(entry.name() + "\n" + entry.id())));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean selected = isHoveredOrFocused();
            graphics.fill(x, y, x + getWidth(), y + getHeight(), selected ? 0xff324a3b : 0xff202f29);
            graphics.fill(x, y, x + 2, y + getHeight(), selected ? ACCENT : 0xff637c69);
            graphics.fakeItem(category.icon(entry), x + 7, y + 4);
            graphics.text(font, fit(entry.name(), getWidth() - 37), x + 31, y + 3, TEXT);
            graphics.text(font, fit(entry.id(), getWidth() - 37), x + 31, y + 14, SECONDARY);
        }
    }
}
