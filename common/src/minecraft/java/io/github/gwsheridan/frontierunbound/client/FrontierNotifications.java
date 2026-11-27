package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierNotice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public final class FrontierNotifications {
    private static final Identifier COMPASS =
        Identifier.fromNamespaceAndPath("frontierunbound", "textures/item/stage/origins.png");
    private static final int CARD_HEIGHT = 33;
    private static final long DISPLAY_NANOS = 5_000_000_000L;
    private static final Notice PREVIEW = new Notice(Component.translatable("frontierunbound.notice.expanded"),
        Component.translatable("frontierunbound.notice.territory", 16, 16));
    private static Notice current;
    private static Level level;
    private static long postedAt;

    private FrontierNotifications() {
    }

    public static boolean accept(Component message) {
        if (!(message.getContents() instanceof TranslatableContents translated)
            || !translated.getKey().equals(FrontierNotice.MESSAGE)) {
            return false;
        }
        Object[] parts = translated.getArgs();
        if (parts.length != 2 || !(parts[0] instanceof Component heading) || !(parts[1] instanceof Component detail)) {
            return false;
        }
        if (NotificationSettings.current().enabled()) {
            current = new Notice(heading, detail);
            level = Minecraft.getInstance().level;
            postedAt = System.nanoTime();
        }
        return true;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (current == null) {
            return;
        }
        if (level != minecraft.level || System.nanoTime() - postedAt >= DISPLAY_NANOS) {
            current = null;
            level = null;
            return;
        }
        NotificationSettings settings = NotificationSettings.current();
        if (settings.enabled()) {
            draw(graphics, current, settings, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 8);
        }
    }

    static void preview(GuiGraphicsExtractor graphics, NotificationSettings settings, int x, int y, int width, int height) {
        draw(graphics, PREVIEW, settings, x, y, width, height, 4);
    }

    private static void draw(GuiGraphicsExtractor graphics, Notice notice, NotificationSettings settings,
                             int left, int top, int width, int height, int margin) {
        var minecraft = Minecraft.getInstance();
        var font = minecraft.font;
        int cardWidth = Math.max(112, 37 + Math.max(font.width(notice.heading), font.width(notice.detail)));
        int guiScale = minecraft.getWindow().getGuiScale();
        int wantedPixels = Math.max(1, Math.round(guiScale * settings.scale() / 100.0f));
        int safeWidth = Math.max(1, width - 2 * margin);
        int safeHeight = Math.max(1, height - 2 * margin);
        int fittingPixels = Math.min(safeWidth * guiScale / cardWidth, safeHeight * guiScale / CARD_HEIGHT);
        if (fittingPixels == 0) {
            return;
        }
        // An integer number of framebuffer pixels per glyph keeps each size sharp.
        float scale = Math.min(wantedPixels, fittingPixels) / (float) guiScale;
        int x = left + margin + Math.round((safeWidth - cardWidth * scale) * settings.horizontal() / 100);
        int y = top + margin + Math.round((safeHeight - CARD_HEIGHT * scale) * settings.vertical() / 100);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        graphics.fill(1, 1, cardWidth + 1, CARD_HEIGHT + 1, 0x88000000);
        graphics.fill(0, 0, cardWidth, CARD_HEIGHT, 0xff46645a);
        graphics.fill(1, 1, cardWidth - 1, CARD_HEIGHT - 1, 0xf51b2622);
        graphics.fill(0, 0, 2, CARD_HEIGHT, 0xff57c298);
        graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS, 8, 8, 0, 0, 16, 16, 64, 64, 64, 64);
        graphics.text(font, notice.heading, 30, 7, 0xffe4f5eb);
        graphics.text(font, notice.detail, 30, 19, 0xffb0d9c6);
        pose.popMatrix();
    }

    private record Notice(Component heading, Component detail) {
    }
}
