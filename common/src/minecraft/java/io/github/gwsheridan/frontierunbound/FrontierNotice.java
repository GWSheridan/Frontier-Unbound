package io.github.gwsheridan.frontierunbound;

import net.minecraft.network.chat.Component;

public final class FrontierNotice {
    public static final String MESSAGE = "frontierunbound.notice.message";

    private FrontierNotice() {
    }

    public static Component territory(String stage, int width) {
        Component heading = stage == null ? Component.translatable("frontierunbound.notice.expanded")
            : Component.translatable("frontierunbound.notice.stage", stage);
        return Component.translatableWithFallback(MESSAGE, "%s · %s", heading,
            Component.translatable("frontierunbound.notice.territory", width, width));
    }
}
