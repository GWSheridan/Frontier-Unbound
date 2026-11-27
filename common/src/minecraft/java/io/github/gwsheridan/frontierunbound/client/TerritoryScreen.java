package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds;
import io.github.gwsheridan.frontierunbound.progression.TerritoryBounds.Edge;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

final class TerritoryScreen extends Screen {
    private static final int GOLD = 0xffe9bb6b;
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int CURRENT = 0xff658f76;
    private final DashboardScreen parent;
    private final Map<Edge, Button> edges = new EnumMap<>(Edge.class);
    private Button confirm;
    private Edge selected;
    private int previewAllocation;
    private int left;
    private int top;
    private int panelWidth;

    TerritoryScreen(DashboardScreen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 16, 366);
        left = (width - panelWidth) / 2;
        top = Math.max(6, (height - 226) / 2);
        int edgeWidth = (panelWidth - 12) / 4;
        for (Edge edge : Edge.values()) {
            int x = left + (edgeWidth + 4) * edge.ordinal();
            edges.put(edge, addRenderableWidget(Button.builder(label(edge.id()), button -> select(edge))
                .bounds(x, top + 173, edgeWidth, 20).build()));
        }
        int half = (panelWidth - 8) / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, top + 200, half, 20).build());
        confirm = addRenderableWidget(Button.builder(label("confirm"), button -> confirmExpansion())
            .bounds(left + panelWidth - half, top + 200, half, 20).build());
        updateButtons(FrontierDashboardClient.overview());
    }

    private boolean canExpand() {
        var connection = minecraft.getConnection();
        if (connection == null) {
            return false;
        }
        var frontier = connection.getCommands().getRoot().getChild("frontier");
        return frontier != null && frontier.getChild("expand") != null;
    }

    private static TerritoryBounds preview(ProgressOverview overview, Edge edge) {
        return overview.bounds().expand(edge, overview.nextWidth() - overview.allocatedWidth());
    }

    private void select(Edge edge) {
        var overview = FrontierDashboardClient.overview();
        if (overview != null && overview.bounds() != null && overview.expansionReady() && canExpand()
            && !overview.bounds().equals(preview(overview, edge))) {
            selected = edge;
            previewAllocation = overview.allocatedWidth();
            updateButtons(overview);
        }
    }

    private void confirmExpansion() {
        var overview = FrontierDashboardClient.overview();
        updateButtons(overview);
        if (confirm.active) {
            minecraft.getConnection().sendCommand("frontier expand " + selected.id() + " " + previewAllocation);
            parent.onExpansionConfirmed();
        }
    }

    private void updateButtons(ProgressOverview overview) {
        boolean available = overview != null && overview.bounds() != null && overview.expansionReady() && canExpand();
        if (!available || overview.allocatedWidth() != previewAllocation) {
            selected = null;
        }
        for (var entry : edges.entrySet()) {
            entry.getValue().active = available && !overview.bounds().equals(preview(overview, entry.getKey()));
            entry.getValue().setMessage(label(entry.getKey().id()).withColor(entry.getKey() == selected ? GOLD : 0xffffffff));
        }
        confirm.active = selected != null && edges.get(selected).active;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, 0xff12201c);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        var overview = FrontierDashboardClient.overview();
        updateButtons(overview);
        int center = width / 2;
        graphics.centeredText(font, title, center, top + 4, GOLD);
        if (overview == null || overview.bounds() == null) {
            graphics.centeredText(font, label("unavailable"), center, top + 85, MUTED);
        } else {
            var current = overview.bounds();
            var planned = selected == null ? current : preview(overview, selected);
            graphics.centeredText(font, selected == null ? label("current_size", format(current.width()), format(current.depth()))
                : label("size_change", format(current.width()), format(current.depth()),
                    format(planned.width()), format(planned.depth())), center, top + 20, TEXT);
            drawMap(graphics, current, planned, overview.originX(), overview.originZ());
            Component status;
            if (overview.nextWidth() == 0) {
                status = label("complete");
            } else if (!overview.expansionReady()) {
                status = label("locked", format(overview.expansionXp()));
            } else if (!canExpand()) {
                status = label("read_only");
            } else if (selected == null) {
                status = label("choose");
            } else {
                status = label("new_land", label(selected.id()));
            }
            var lines = font.split(status, panelWidth);
            for (int i = 0; i < Math.min(lines.size(), 2); i++) {
                graphics.centeredText(font, lines.get(i), center, top + 149 + i * 10, MUTED);
            }
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawMap(GuiGraphicsExtractor graphics, TerritoryBounds current, TerritoryBounds planned, int originX, int originZ) {
        int center = width / 2;
        int mapY = top + 35;
        int mapWidth = Math.min(panelWidth, 246);
        graphics.fill(center - mapWidth / 2, mapY, center + mapWidth / 2, mapY + 107, 0xff23362e);
        graphics.centeredText(font, label("north_marker"), center, mapY + 6, MUTED);
        double scale = Math.min((double) (mapWidth - 26) / planned.width(), 70.0 / planned.depth());
        int baseX = center - (int) Math.round(planned.width() * scale / 2.0);
        int baseY = mapY + 58 - (int) Math.round(planned.depth() * scale / 2.0);
        int right = baseX + Math.max(1, (int) Math.round(planned.width() * scale));
        int bottom = baseY + Math.max(1, (int) Math.round(planned.depth() * scale));
        graphics.fill(baseX, baseY, right, bottom, GOLD);
        int x = Math.min(right - 1, baseX + (int) Math.round((current.minX() - planned.minX()) * scale));
        int y = Math.min(bottom - 1, baseY + (int) Math.round((current.minZ() - planned.minZ()) * scale));
        int endX = baseX + (int) Math.round((current.maxX() - planned.minX()) * scale);
        int endY = baseY + (int) Math.round((current.maxZ() - planned.minZ()) * scale);
        graphics.fill(x, y, Math.max(x + 1, endX), Math.max(y + 1, endY), CURRENT);
        int markerX = baseX + (int) ((originX + 0.5 - planned.minX()) * scale);
        int markerY = baseY + (int) ((originZ + 0.5 - planned.minZ()) * scale);
        markerX = Math.clamp(markerX, baseX, right - 1);
        markerY = Math.clamp(markerY, baseY, bottom - 1);
        graphics.fill(Math.max(baseX, markerX - 1), Math.max(baseY, markerY - 1),
            Math.min(right, markerX + 2), Math.min(bottom, markerY + 2), TEXT);
    }

    private static MutableComponent label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.territory." + key, arguments);
    }
}
