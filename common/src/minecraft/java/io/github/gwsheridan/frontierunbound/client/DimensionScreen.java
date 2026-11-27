package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.DimensionOverview;
import io.github.gwsheridan.frontierunbound.progression.DimensionRules;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import static io.github.gwsheridan.frontierunbound.client.FrontierDashboardClient.format;

final class DimensionScreen extends Screen {
    private static final int TEXT = 0xfff5e8c5;
    private static final int MUTED = 0xffc4d8ca;
    private static final int GOLD = 0xffe9bb6b;
    private final DashboardScreen parent;
    private int left;
    private int top;
    private int panelWidth;
    private int selection;
    private Button previous;
    private Button next;
    private Button returnButton;

    DimensionScreen(DashboardScreen parent) {
        super(label("title"));
        this.parent = parent;
        var current = FrontierDashboardClient.latest();
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (current != null && level != null) {
            String id = level.dimension().identifier().toString();
            for (int index = 0; index < current.dimensions().size(); index++) {
                if (current.dimensions().get(index).id().equals(id)) {
                    selection = index;
                    break;
                }
            }
        }
    }

    @Override
    protected void init() {
        panelWidth = Math.min(366, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(6, (height - 216) / 2);
        previous = addRenderableWidget(Button.builder(label("previous"), b -> move(-1))
            .bounds(left, top + 27, 72, 20).build());
        next = addRenderableWidget(Button.builder(label("next"), b -> move(1))
            .bounds(left + panelWidth - 72, top + 27, 72, 20).build());
        int half = (panelWidth - 8) / 2;
        returnButton = addRenderableWidget(Button.builder(label("return"), b -> {
            if (minecraft.getConnection() != null) {
                minecraft.getConnection().sendCommand("frontier return");
                parent.afterWorldAction();
            }
        }).bounds(left, top + 187, half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose())
            .bounds(left + panelWidth - half, top + 187, half, 20).build());
    }

    private static List<DimensionOverview> dimensions() {
        var payload = FrontierDashboardClient.latest();
        return payload == null ? List.of() : payload.dimensions();
    }

    private void move(int step) {
        int count = dimensions().size();
        if (count > 0) {
            selection = Math.floorMod(selection + step, count);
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
        var available = dimensions();
        previous.active = next.active = available.size() > 1;
        returnButton.active = minecraft.level != null && minecraft.level.dimension() != Level.OVERWORLD
            && FrontierDashboardClient.hasCommand("return");
        graphics.centeredText(font, title, width / 2, top + 4, GOLD);
        graphics.fill(left, top + 18, left + panelWidth, top + 19, 0xff637c69);
        if (!available.isEmpty()) {
            selection = Math.min(selection, available.size() - 1);
            drawDimension(graphics, available.get(selection));
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private void drawDimension(GuiGraphicsExtractor graphics, DimensionOverview data) {
        Component name = switch (data.id()) {
            case DimensionRules.NETHER -> label("nether");
            case DimensionRules.END -> label("end");
            default -> Component.literal(data.id());
        };
        graphics.enableScissor(left + 76, top + 27, left + panelWidth - 76, top + 47);
        graphics.centeredText(font, name, width / 2, top + 33, TEXT);
        graphics.disableScissor();
        graphics.fill(left, top + 57, left + panelWidth, top + 174, 0xff23362e);
        int x = left + 10;
        int y = top + 67;
        if (data.mode() == null) {
            graphics.text(font, label("unmanaged"), x, y, TEXT);
            return;
        }
        graphics.text(font, label("mode", label(data.mode().name().toLowerCase(Locale.ROOT))), x, y, GOLD);
        graphics.text(font, data.accessible() ? label(data.visited() ? "visited" : "ready")
            : label("entry", format(data.entryXp())), x, y + 16, TEXT);
        String width = format(data.width());
        graphics.text(font, label(data.visited() ? "territory" : "starting_territory", width, width), x, y + 32, MUTED);
        graphics.text(font, label("balance", format(data.earned()), format(data.spendable())), x, y + 48, MUTED);
        graphics.text(font, data.nextWidth() == 0 ? label("maximum")
            : label("next_width", format(data.nextWidth()), format(data.nextXp())), x, y + 68, TEXT);
        if (data.nextOverworldXp() > 0) {
            graphics.text(font, label("linked_requirement", format(data.nextOverworldXp())), x, y + 85, MUTED);
        }
    }

    private static Component label(String key, Object... arguments) {
        return Component.translatable("frontierunbound.dimensions." + key, arguments);
    }
}
