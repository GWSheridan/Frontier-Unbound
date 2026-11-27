package io.github.gwsheridan.frontierunbound.client;

import java.io.IOException;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class NotificationOptionsScreen extends Screen {
    private static final Identifier MAP =
        Identifier.fromNamespaceAndPath("frontierunbound", "textures/gui/frontier_map.png");
    private static final Component SAVE_ERROR = Component.translatable("frontierunbound.notice.options.error");
    private final Screen parent;
    private NotificationSettings draft = NotificationSettings.current();
    private boolean saveFailed;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;

    public NotificationOptionsScreen(Screen parent) {
        super(Component.translatable("frontierunbound.notice.options.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        previewWidth = Math.min(350, width - 24);
        previewHeight = Math.clamp(height - 137, 32, 220);
        previewX = (width - previewWidth) / 2;
        previewY = Math.max(27, (height - previewHeight - 110) / 2);
        int controls = previewY + previewHeight + 7;
        int half = (previewWidth - 6) / 2;
        int right = previewX + half + 6;
        addRenderableWidget(Button.builder(visibilityLabel(), button -> {
            draft = new NotificationSettings(!draft.enabled(), draft.scale(), draft.horizontal(), draft.vertical());
            button.setMessage(visibilityLabel());
        }).bounds(previewX, controls, half, 20).build());
        addRenderableWidget(new PercentSlider(right, controls, half, "frontierunbound.notice.options.scale",
            NotificationSettings.MIN_SCALE, NotificationSettings.MAX_SCALE, draft.scale(),
            scale -> draft = new NotificationSettings(draft.enabled(), scale, draft.horizontal(), draft.vertical())));
        addRenderableWidget(new PercentSlider(previewX, controls + 24, half, "frontierunbound.notice.options.horizontal",
            0, 100, draft.horizontal(),
            horizontal -> draft = new NotificationSettings(draft.enabled(), draft.scale(), horizontal, draft.vertical())));
        addRenderableWidget(new PercentSlider(right, controls + 24, half, "frontierunbound.notice.options.vertical",
            0, 100, draft.vertical(),
            vertical -> draft = new NotificationSettings(draft.enabled(), draft.scale(), draft.horizontal(), vertical)));
        addRenderableWidget(Button.builder(Component.translatable("frontierunbound.notice.options.reset"), button -> {
            draft = NotificationSettings.DEFAULT;
            rebuildWidgets();
        }).bounds(previewX, controls + 74, half, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(right, controls + 74, half, 20).build());
    }

    private Component visibilityLabel() {
        return Component.translatable("frontierunbound.notice.options.visibility",
            draft.enabled() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
        graphics.centeredText(font, title, width / 2, previewY - 16, 0xffe4f5eb);
        graphics.fill(previewX, previewY, previewX + previewWidth, previewY + previewHeight, 0xff46645a);
        int innerWidth = previewWidth - 2;
        int innerHeight = previewHeight - 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, MAP, previewX + 1, previewY + 1, 0, 0, innerWidth, innerHeight, 512, 512);
        if (draft.enabled()) {
            FrontierNotifications.preview(graphics, draft, previewX + 1, previewY + 1, innerWidth, innerHeight);
        } else {
            graphics.centeredText(font, Component.translatable("frontierunbound.notice.options.hidden"),
                width / 2, previewY + previewHeight / 2 - 4, 0xffb0d9c6);
        }
        if (saveFailed) {
            graphics.centeredText(font, SAVE_ERROR, width / 2, previewY + previewHeight + 64, 0xffffa99e);
        }
        super.extractRenderState(graphics, mouseX, mouseY, tickDelta);
    }

    @Override
    public void onClose() {
        try {
            draft.save();
            minecraft.gui.setScreen(parent);
        } catch (IOException e) {
            saveFailed = true;
        }
    }

    private static final class PercentSlider extends AbstractSliderButton {
        private final String label;
        private final int minimum;
        private final int maximum;
        private final IntConsumer change;

        PercentSlider(int x, int y, int width, String label, int minimum, int maximum, int initial, IntConsumer change) {
            super(x, y, width, 20, Component.empty(), (initial - minimum) / (double) (maximum - minimum));
            this.label = label;
            this.minimum = minimum;
            this.maximum = maximum;
            this.change = change;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable(label, percent()));
        }

        @Override
        protected void applyValue() {
            change.accept(percent());
        }

        private int percent() {
            return (int) Math.round(minimum + value * (maximum - minimum));
        }
    }
}
