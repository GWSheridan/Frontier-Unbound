package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.ChunkRules;
import io.github.gwsheridan.frontierunbound.progression.ChunkRules.Adjacency;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.ExpansionMode;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class BorderEditorScreen extends Screen {
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private final WorldSetupScreen parent;
    private final FrontierSettings original;
    private ExpansionMode mode;
    private Adjacency adjacency;
    private String startingWidth;
    private String maximumWidth;
    private String animationTicks;
    private String bootstrapCost;
    private String neighbourCost;
    private String maximumChunks;
    private Component error;
    private int left;
    private int top;
    private int panelWidth;
    private int right;

    BorderEditorScreen(WorldSetupScreen parent, FrontierSettings original) {
        super(label("title"));
        this.parent = parent;
        this.original = original;
        mode = original.expansionMode();
        startingWidth = Integer.toString(original.startingWidth());
        maximumWidth = Integer.toString(original.maximumWidth());
        animationTicks = Integer.toString(original.animationTicks());
        var chunks = original.chunkRules();
        bootstrapCost = Long.toString(chunks.bootstrapCost());
        neighbourCost = Long.toString(chunks.cost());
        maximumChunks = Integer.toString(chunks.maxChunks());
        adjacency = chunks.adjacency();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(380, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 214) / 2);
        int half = (panelWidth - 8) / 2;
        right = left + panelWidth - half;
        var expansion = addRenderableWidget(CycleButton.builder(WorldSetupScreen::expansionName, mode)
            .withValues(ExpansionMode.values()).create(left, top + 24, panelWidth, 20, label("mode"), (button, selected) -> {
                mode = selected;
                error = null;
                rebuildWidgets();
            }));

        if (mode == ExpansionMode.CHUNK) {
            field("bootstrap", left, top + 65, half, bootstrapCost, value -> bootstrapCost = value);
            field("neighbour", right, top + 65, half, neighbourCost, value -> neighbourCost = value);
            field("max_chunks", left, top + 102, half, maximumChunks, value -> maximumChunks = value);
            addRenderableWidget(CycleButton.builder(BorderEditorScreen::adjacencyName, adjacency).withValues(Adjacency.values())
                .displayOnlyValue().create(right, top + 102, half, 20, label("adjacency"), (button, selected) -> {
                    adjacency = selected;
                    error = null;
                }));
        } else {
            field("start_width", left, top + 65, half, startingWidth, value -> startingWidth = value);
            field(mode == ExpansionMode.CLASSIC ? "max_width" : "max_allocation", right, top + 65, half,
                maximumWidth, value -> maximumWidth = value);
            if (mode == ExpansionMode.CLASSIC) {
                field("animation", left, top + 102, half, animationTicks, value -> animationTicks = value);
            }
        }
        button(CommonComponents.GUI_BACK, left, top + 182, half, this::onClose);
        button(label("apply"), right, top + 182, half, this::apply);
        setInitialFocus(expansion);
    }

    private void field(String key, int x, int y, int fieldWidth, String value, Consumer<String> onChange) {
        var field = addRenderableWidget(new EditBox(font, x, y, fieldWidth, 20, label(key)));
        field.setMaxLength(32);
        field.setValue(value);
        field.setResponder(updated -> {
            onChange.accept(updated);
            error = null;
        });
    }

    private void button(Component text, int x, int y, int buttonWidth, Runnable onPress) {
        addRenderableWidget(Button.builder(text, button -> onPress.run()).bounds(x, y, buttonWidth, 20).build());
    }

    private void apply() {
        try {
            FrontierSettings updated;
            if (mode == ExpansionMode.CHUNK) {
                var rules = new ChunkRules(Long.parseLong(bootstrapCost.strip()), Long.parseLong(neighbourCost.strip()),
                    Integer.parseInt(maximumChunks.strip()), adjacency);
                updated = original.withTerritoryOptions(mode, original.startingWidth(), original.maximumWidth(),
                    original.animationTicks(), rules);
            } else {
                int animation = mode == ExpansionMode.CLASSIC ? Integer.parseInt(animationTicks.strip()) : original.animationTicks();
                updated = original.withTerritoryOptions(mode, Integer.parseInt(startingWidth.strip()), Integer.parseInt(maximumWidth.strip()),
                    animation, original.chunkRules());
            }
            parent.finishBorderEditor(updated);
        } catch (NumberFormatException e) {
            showError(label("numbers"));
        } catch (IllegalArgumentException e) {
            showError(switch (mode) {
                case CLASSIC -> label("classic_range", FrontierSettings.VANILLA_WIDTH, FrontierSettings.MAX_ANIMATION_TICKS);
                case DIRECTIONAL -> label("directional_range", FrontierSettings.VANILLA_WIDTH);
                case CHUNK -> label("chunk_range", ChunkRules.SAVE_LIMIT);
            });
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
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.centeredText(font, title, width / 2, top + 3, ACCENT);
        graphics.fill(left, top + 16, left + panelWidth, top + 17, 0xff637c69);
        if (mode == ExpansionMode.CHUNK) {
            caption(graphics, "bootstrap", left, top + 53);
            caption(graphics, "neighbour", right, top + 53);
            caption(graphics, "max_chunks", left, top + 90);
            caption(graphics, "adjacency", right, top + 90);
        } else {
            caption(graphics, "start_width", left, top + 53);
            caption(graphics, mode == ExpansionMode.CLASSIC ? "max_width" : "max_allocation", right, top + 53);
            if (mode == ExpansionMode.CLASSIC) {
                caption(graphics, "animation", left, top + 90);
            }
        }
        var guidance = error == null ? label("help." + mode.name().toLowerCase(Locale.ROOT)) : error;
        var lines = font.split(guidance, panelWidth);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            graphics.text(font, lines.get(i), left, top + 136 + i * 11, error == null ? SECONDARY : 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void caption(GuiGraphicsExtractor graphics, String key, int x, int y) {
        graphics.text(font, label(key), x, y, TEXT);
    }

    private static Component adjacencyName(Adjacency value) {
        return label("adjacency." + value.name().toLowerCase(Locale.ROOT));
    }

    static Component label(String suffix, Object... values) {
        return Component.translatable("frontierunbound.border_editor." + suffix, values);
    }
}
