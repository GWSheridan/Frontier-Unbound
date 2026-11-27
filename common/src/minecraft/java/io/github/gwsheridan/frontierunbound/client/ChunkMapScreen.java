package io.github.gwsheridan.frontierunbound.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.ChunkMap;
import io.github.gwsheridan.frontierunbound.progression.ProgressOverview;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

final class ChunkMapScreen extends Screen {
    private static final int RADIUS = 4;
    private static final int CELL = 16;
    private static final int GRID = (RADIUS * 2 + 1) * CELL;
    private static final int GOLD = 0xffe9bb6b;
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int OWNED = 0xff658f76;
    private static final int AVAILABLE = 0xff947443;
    private static final int LOCKED = 0xff293b32;

    private final DashboardScreen parent;
    private ChunkCell center;
    private ChunkCell selected;
    private Button confirm;
    private int left;
    private int top;
    private int panelWidth;
    private int detailsX;

    ChunkMapScreen(DashboardScreen parent) {
        super(label("title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 16, 366);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 232) / 2);
        detailsX = left + GRID + 16;
        recenterIfNeeded(FrontierDashboardClient.overview());
        addRenderableWidget(new Grid());
        addNav("west", "←", 0, -3, 0);
        addNav("north", "↑", 1, 0, -3);
        addNav("south", "↓", 2, 0, 3);
        addNav("east", "→", 3, 3, 0);
        addRenderableWidget(Button.builder(label("home"), button -> {
            center = null;
            recenterIfNeeded(FrontierDashboardClient.overview());
        }).bounds(left + 96, top + 183, 48, 20).build());
        confirm = addRenderableWidget(Button.builder(label("confirm"), button -> claim())
            .bounds(detailsX, top + 183, left + panelWidth - detailsX, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(left, top + 208, panelWidth, 20).build());
    }

    private void addNav(String direction, String glyph, int index, int dx, int dz) {
        addRenderableWidget(Button.builder(Component.literal(glyph), button -> pan(dx, dz))
            .bounds(left + index * 24, top + 183, 22, 20)
            .tooltip(Tooltip.create(label("pan_" + direction))).build());
    }

    private static ChunkCell origin(ProgressOverview overview) {
        return ChunkCell.at(overview.originX(), overview.originZ());
    }

    private void recenterIfNeeded(ProgressOverview overview) {
        if (overview != null && overview.chunkMap() != null && center == null) {
            center = selected = origin(overview);
        }
    }

    private void pan(int dx, int dz) {
        if (center == null) {
            return;
        }
        var moved = new ChunkCell(center.x() + dx, center.z() + dz);
        if (moved.withinWorld()) {
            center = moved;
            selected = moved;
        }
    }

    private boolean canClaim(ProgressOverview overview) {
        return overview != null && overview.chunkMap() != null && selected != null
            && FrontierDashboardClient.hasCommand("claim") && overview.spendable() >= overview.chunkMap().cost()
            && overview.chunkMap().status(selected, origin(overview)) == ChunkMap.Status.AVAILABLE;
    }

    private void claim() {
        var overview = FrontierDashboardClient.overview();
        if (canClaim(overview)) {
            minecraft.getConnection().sendCommand("frontier claim " + selected.x() + " " + selected.z() + " "
                + overview.chunkMap().cost());
        }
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
        recenterIfNeeded(overview);
        confirm.active = canClaim(overview);
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 17, left + panelWidth, top + 18, 0xff637c69);
        graphics.centeredText(font, label("north_marker"), left + GRID / 2, top + 22, MUTED);
        if (overview != null && overview.chunkMap() != null && selected != null) {
            drawDetails(graphics, overview);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawDetails(GuiGraphicsExtractor graphics, ProgressOverview overview) {
        var map = overview.chunkMap();
        var origin = origin(overview);
        var status = map.status(selected, origin);
        int detailsWidth = left + panelWidth - detailsX;
        graphics.fill(detailsX, top + 37, detailsX + detailsWidth, top + 174, 0xff1c2d25);
        int x = detailsX + 8;
        int textWidth = detailsWidth - 16;
        graphics.text(font, label("coords", selected.x(), selected.z()), x, top + 46, GOLD);
        if (selected.equals(origin)) {
            graphics.text(font, label("origin"), x, top + 59, MUTED);
        }
        drawLines(graphics, statusText(status, overview), x, top + 77, textWidth, TEXT);
        if (status == ChunkMap.Status.AVAILABLE) {
            graphics.text(font, label("cost", format(map.cost())), x, top + 103, TEXT);
            graphics.text(font, label("balance", format(overview.spendable())), x, top + 116, MUTED);
        }
        graphics.text(font, label("claimed_count", format(map.size()), format(map.rules().maxChunks())), x, top + 137, MUTED);
        graphics.fill(x, top + 153, x + 6, top + 159, OWNED);
        graphics.text(font, label("legend_unlocked"), x + 10, top + 152, MUTED);
        int second = x + 16 + font.width(label("legend_unlocked"));
        graphics.fill(second, top + 153, second + 6, top + 159, AVAILABLE);
        graphics.text(font, label("legend_available"), second + 10, top + 152, MUTED);
    }

    private static Component statusText(ChunkMap.Status status, ProgressOverview overview) {
        if (status == ChunkMap.Status.AVAILABLE) {
            if (!FrontierDashboardClient.hasCommand("claim")) {
                return label("read_only");
            }
            if (overview.spendable() < overview.chunkMap().cost()) {
                return label("insufficient");
            }
            return label(overview.chunkMap().territory().bootstrap() ? "bootstrap_ready" : "ready");
        }
        return label(status.name().toLowerCase(Locale.ROOT));
    }

    private void drawLines(GuiGraphicsExtractor graphics, Component value, int x, int y, int span, int color) {
        var lines = font.split(value, span);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.text(font, lines.get(i), x, y + i * 11, color);
        }
    }

    private final class Grid extends AbstractWidget {
        Grid() {
            super(left, top + 34, GRID, GRID, label("title"));
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (center != null) {
                selected = new ChunkCell(center.x() - RADIUS + (int) (event.x() - getX()) / CELL,
                    center.z() - RADIUS + (int) (event.y() - getY()) / CELL);
            }
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (selected == null) {
                return false;
            }
            int dx = 0;
            int dz = 0;
            switch (event.key()) {
                case InputConstants.KEY_LEFT -> dx = -1;
                case InputConstants.KEY_RIGHT -> dx = 1;
                case InputConstants.KEY_UP -> dz = -1;
                case InputConstants.KEY_DOWN -> dz = 1;
                default -> { return false; }
            }
            var moved = new ChunkCell(selected.x() + dx, selected.z() + dz);
            if (moved.withinWorld()) {
                selected = moved;
                if (Math.abs(selected.x() - center.x()) > RADIUS || Math.abs(selected.z() - center.z()) > RADIUS) {
                    center = moved;
                }
            }
            return true;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
            var overview = FrontierDashboardClient.overview();
            if (overview == null || overview.chunkMap() == null || center == null) {
                return;
            }
            var map = overview.chunkMap();
            var origin = origin(overview);
            graphics.fill(getX() - 2, getY() - 2, getRight() + 2, getBottom() + 2,
                isFocused() ? GOLD : 0xff637c69);
            graphics.fill(getX() - 1, getY() - 1, getRight() + 1, getBottom() + 1, 0xff12201c);
            for (int row = 0; row <= RADIUS * 2; row++) {
                for (int column = 0; column <= RADIUS * 2; column++) {
                    var cell = new ChunkCell(center.x() + column - RADIUS, center.z() + row - RADIUS);
                    var status = map.status(cell, origin);
                    int x = getX() + column * CELL;
                    int y = getY() + row * CELL;
                    boolean highlighted = cell.equals(selected);
                    int color = switch (status) {
                        case UNLOCKED -> OWNED;
                        case AVAILABLE -> AVAILABLE;
                        case OUTSIDE_WORLD -> 0xff1e2522;
                        default -> LOCKED;
                    };
                    graphics.fill(x, y, x + CELL - 1, y + CELL - 1, highlighted ? GOLD : color);
                    if (highlighted || (mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL)) {
                        if (!highlighted) {
                            graphics.fill(x, y, x + CELL - 1, y + CELL - 1, MUTED);
                        }
                        graphics.fill(x + 1, y + 1, x + CELL - 2, y + CELL - 2, color);
                    }
                    if (cell.equals(origin)) {
                        graphics.fill(x + 6, y + 6, x + 9, y + 9, TEXT);
                    }
                }
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            var overview = FrontierDashboardClient.overview();
            if (overview == null || overview.chunkMap() == null || selected == null) {
                return label("title");
            }
            return label("coords", selected.x(), selected.z()).copy().append(". ")
                .append(statusText(overview.chunkMap().status(selected, origin(overview)), overview));
        }
    }

    private static MutableComponent label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.chunk_map." + key, arguments);
    }
}
