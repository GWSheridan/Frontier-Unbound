package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.ChunkCell;
import io.github.gwsheridan.frontierunbound.progression.WorldChallenge;
import net.minecraft.network.chat.Component;

public final class FrontierNotice {
    public static final String MESSAGE = "frontierunbound.notice.message";

    private FrontierNotice() {
    }

    public static Component message(Component heading, Component detail) {
        return Component.translatableWithFallback(MESSAGE, "%s · %s", heading, detail);
    }

    public static Component advancementReward(Component title, long reward) {
        return message(Component.translatable("frontierunbound.notice.advancement_reward", reward), title);
    }

    public static Component challengeCompleted(WorldChallenge challenge, long reward) {
        return challengeCompleted(Component.translatable("frontierunbound.challenge." + challenge.id() + ".title"), reward);
    }

    public static Component challengeCompleted(Component title, long reward) {
        return message(reward > 0 ? Component.translatable("frontierunbound.challenge.notice_reward", reward)
                : Component.translatable("frontierunbound.challenge.notice_complete"),
            title);
    }

    public static Component dimensionExpanded(String dimension, int width) {
        return message(Component.translatable("frontierunbound.notice.expanded"),
            Component.translatable("frontierunbound.dimensions.notice.width", dimension, width));
    }

    public static Component territory(String stage, int width, int depth) {
        Component heading = stage == null ? Component.translatable("frontierunbound.notice.expanded")
            : Component.translatable("frontierunbound.notice.stage", stage);
        return Component.translatableWithFallback(MESSAGE, "%s · %s", heading,
            Component.translatable("frontierunbound.notice.territory", width, depth));
    }

    public static Component expansionReady(String stage) {
        Component heading = stage == null ? Component.translatable("frontierunbound.dashboard.expansion_ready")
            : Component.translatable("frontierunbound.notice.stage", stage);
        return Component.translatableWithFallback(MESSAGE, "%s · %s", heading,
            Component.translatable("frontierunbound.notice.plan_expansion"));
    }

    public static Component chunkClaimed(ChunkCell cell) {
        return Component.translatableWithFallback(MESSAGE, "%s · %s",
            Component.translatable("frontierunbound.notice.chunk_claimed"),
            Component.translatable("frontierunbound.chunk_map.coords", cell.x(), cell.z()));
    }

    public static Component chunkProgress(String stage, boolean ready) {
        Component heading = stage == null ? Component.translatable("frontierunbound.notice.chunk_ready")
            : Component.translatable("frontierunbound.notice.stage", stage);
        return Component.translatableWithFallback(MESSAGE, "%s · %s", heading,
            Component.translatable(ready ? "frontierunbound.notice.open_chunk_map" : "frontierunbound.dashboard.territory"));
    }
}
