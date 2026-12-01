package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.progression.FrontierSettings;
import io.github.gwsheridan.frontierunbound.progression.FrontierSettings.ProgressionPreview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ProgressionPreviewScreen extends Screen {
    private static final String KEY = "frontierunbound.preview.";
    private static final int INK = 0xff12201c;
    private static final int TEXT = 0xfff5e8c5;
    private static final int SECONDARY = 0xffc4d8ca;
    private static final int ACCENT = 0xffe9bb6b;
    private final Screen parent;
    private final FrontierSettings settings;
    private final Component contextLabel;
    private String input = "0";
    private long earnedXp;
    private ProgressionPreview preview;
    private EditBox xpField;
    private Button previous;
    private Button next;
    private int left;
    private int top;
    private int panelWidth;

    ProgressionPreviewScreen(Screen parent, FrontierSettings settings, Component difficulty, Component expansion) {
        super(message("title"));
        this.parent = parent;
        this.settings = settings;
        contextLabel = message("context", difficulty, expansion);
    }

    @Override
    protected void init() {
        panelWidth = Math.min(360, width - 16);
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - 220) / 2);
        xpField = addRenderableWidget(new EditBox(font, left, top + 59, panelWidth, 20, message("earned")));
        xpField.setMaxLength(32);
        xpField.setValue(input);

        int half = (panelWidth - 6) / 2;
        previous = addRenderableWidget(Button.builder(message("previous"), button ->
            xpField.setValue(Long.toString(preview.previousThreshold().orElseThrow())))
            .bounds(left, top + 85, half, 20).build());
        next = addRenderableWidget(Button.builder(message("next"), button ->
            xpField.setValue(Long.toString(preview.nextThreshold().orElseThrow())))
            .bounds(left + panelWidth - half, top + 85, half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds(left, top + 191, panelWidth, 20).build());
        xpField.setResponder(this::updatePreview);
        updatePreview(input);
    }

    private void updatePreview(String value) {
        input = value;
        try {
            earnedXp = Long.parseLong(value);
            preview = earnedXp < 0 ? null : settings.previewProgression(earnedXp);
        } catch (NumberFormatException e) {
            preview = null;
        }
        previous.active = preview != null && preview.previousThreshold().isPresent();
        next.active = preview != null && preview.nextThreshold().isPresent();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public Component getNarrationMessage() {
        return preview == null ? CommonComponents.joinForNarration(title, invalidAmount())
            : CommonComponents.joinForNarration(title, contextLabel, message("stage", preview.stage()), milestone(), territory());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.fill(0, 0, width, height, INK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, top + 3, ACCENT);
        graphics.fill(left, top + 17, left + panelWidth, top + 18, 0xff637c69);
        drawLines(graphics, contextLabel, top + 25, TEXT, 2);
        graphics.text(font, message("earned"), left, top + 45, SECONDARY);
        if (preview == null) {
            drawLines(graphics, invalidAmount(), top + 117, 0xffffa99e, 2);
        } else {
            drawLines(graphics, message("stage", preview.stage()), top + 117, ACCENT, 2);
            drawLines(graphics, milestone(), top + 140, TEXT, 1);
            drawLines(graphics, territory(), top + 155, TEXT, 2);
        }
        graphics.text(font, message("read_only"), left, top + 177, SECONDARY);
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    private static Component invalidAmount() {
        return message("invalid", Long.MAX_VALUE);
    }

    private Component milestone() {
        int reached = preview.milestonesReached();
        int total = settings.milestones().size();
        return preview.nextThreshold().isPresent()
            ? message("milestone_next", reached, total, preview.nextThreshold().getAsLong())
            : message("milestone_final", reached, total);
    }

    private Component territory() {
        int size = preview.milestoneWidth();
        return switch (settings.expansionMode()) {
            case CLASSIC -> message("classic", size, size);
            case DIRECTIONAL -> message("directional", size - settings.startingWidth());
            case CHUNK -> {
                long cost = settings.chunkRules().bootstrapCost();
                yield earnedXp >= cost ? message("chunk_ready", cost) : message("chunk_waiting", cost, cost - earnedXp);
            }
        };
    }

    private void drawLines(GuiGraphicsExtractor graphics, Component text, int y, int color, int maxLines) {
        var lines = font.split(text, panelWidth);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            graphics.text(font, lines.get(i), left, y + i * 10, color);
        }
    }

    private static Component message(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }
}
