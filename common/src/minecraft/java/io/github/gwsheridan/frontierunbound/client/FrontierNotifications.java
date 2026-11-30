package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierNotice;
import io.github.gwsheridan.frontierunbound.mixin.client.BossHealthOverlayAccessor;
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
        if (parts.length != 2) {
            return false;
        }
        Component heading = noticeText(parts[0]);
        Component detail = noticeText(parts[1]);
        if (heading == null || detail == null) {
            return false;
        }
        if (OverlaySettings.current(OverlaySettings.Kind.NOTIFICATIONS).enabled()) {
            current = new Notice(heading, detail);
            level = Minecraft.getInstance().level;
            postedAt = System.nanoTime();
        }
        return true;
    }

    private static Component noticeText(Object part) {
        // Minecraft decodes simple literal components in translation arguments as strings.
        return switch (part) {
            case Component component -> component;
            case String text -> Component.literal(text);
            case null, default -> null;
        };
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
        var settings = OverlaySettings.current(OverlaySettings.Kind.NOTIFICATIONS);
        if (settings.enabled()) {
            var bosses = ((BossHealthOverlayAccessor) minecraft.gui.hud.getBossOverlay()).frontierBossEvents();
            if (current.detail.getContents() instanceof TranslatableContents detail
                && bosses.values().stream().anyMatch(boss -> boss.getName().getContents() instanceof TranslatableContents title
                    && encounterStarted(detail.getKey(), title.getKey()))) {
                current = null;
                return;
            }
            // Vanilla boss bars begin at y=12, advance by 19 and stop at a third of the screen.
            int height = graphics.guiHeight();
            int ceiling = bosses.isEmpty() ? 0 : Math.min(9 + bosses.size() * 19, height / 3 + 18);
            draw(graphics, current, settings, 0, ceiling, graphics.guiWidth(), height - ceiling, 8);
        }
    }

    private static boolean encounterStarted(String notice, String bar) {
        return notice.startsWith("frontierunbound.siege.invite") && bar.startsWith("frontierunbound.siege.bar_")
            || notice.equals("frontierunbound.guardian.invite") && bar.startsWith("frontierunbound.guardian.bar_");
    }

    static void preview(GuiGraphicsExtractor graphics, OverlaySettings settings, int x, int y, int width, int height) {
        draw(graphics, PREVIEW, settings, x, y, width, height, 4);
    }

    private static void draw(GuiGraphicsExtractor graphics, Notice notice, OverlaySettings settings,
                             int left, int top, int width, int height, int margin) {
        var minecraft = Minecraft.getInstance();
        var font = minecraft.font;
        int cardWidth = Math.max(112, 37 + Math.max(font.width(notice.heading), font.width(notice.detail)));
        OverlayPlacement.render(graphics, settings, left, top, width, height, margin, cardWidth, CARD_HEIGHT, () -> {
            graphics.fill(1, 1, cardWidth + 1, CARD_HEIGHT + 1, 0x88000000);
            graphics.fill(0, 0, cardWidth, CARD_HEIGHT, 0xff46645a);
            graphics.fill(1, 1, cardWidth - 1, CARD_HEIGHT - 1, 0xf51b2622);
            graphics.fill(0, 0, 2, CARD_HEIGHT, 0xff57c298);
            graphics.blit(RenderPipelines.GUI_TEXTURED, COMPASS, 8, 8, 0, 0, 16, 16, 64, 64, 64, 64);
            graphics.text(font, notice.heading, 30, 7, 0xffe4f5eb);
            graphics.text(font, notice.detail, 30, 19, 0xffb0d9c6);
        });
    }

    private record Notice(Component heading, Component detail) {
    }
}
