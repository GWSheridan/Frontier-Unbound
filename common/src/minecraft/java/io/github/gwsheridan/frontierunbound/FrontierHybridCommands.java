package io.github.gwsheridan.frontierunbound;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.gwsheridan.frontierunbound.progression.HybridProgress.Reward;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class FrontierHybridCommands {
    private FrontierHybridCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> root() {
        var claim = literal("claim");
        for (var reward : Reward.ALL) {
            claim.then(literal(reward.id()).executes(context -> claim(context.getSource(), reward)));
        }
        return literal("hybrid")
            .executes(context -> status(context.getSource()))
            .then(literal("status").executes(context -> status(context.getSource())))
            .then(claim)
            .then(literal("enable").requires(FrontierCommands::canExpand)
                .executes(context -> FrontierCommands.say(context.getSource(),
                    "Hybrid Progression uses shared territory and personal rewards. Run /frontier hybrid enable confirm to switch modes."))
                .then(literal("confirm").executes(context -> change(context.getSource(), true))))
            .then(literal("disable").requires(FrontierCommands::canExpand)
                .executes(context -> change(context.getSource(), false)));
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var world = FrontierCommands.active(source).progress();
        if (!world.hybrid().enabled()) {
            return FrontierCommands.say(source, "Hybrid Progression is disabled in this world.");
        }
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return FrontierCommands.say(source, "Hybrid Progression is enabled in this world.");
        }
        var view = world.hybrid().view(player.getUUID());
        FrontierCommands.say(source, "%d world FXP · %d contributed by you · %d Hybrid FXP.".formatted(
            world.earnedXp(), world.contribution(player.getUUID()), view.earned()));
        for (var reward : Reward.ALL) {
            String state = view.claimed(reward) ? "claimed" : view.claimable(reward) ? "ready to claim"
                : reward.requirement() + " Hybrid FXP required";
            FrontierCommands.say(source, reward.id() + " · " + state);
        }
        return 1;
    }

    private static int claim(CommandSourceStack source, Reward reward) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var frontier = FrontierCommands.active(source);
        try {
            frontier.claimHybridReward(player, reward);
            return 1;
        } catch (IOException | IllegalStateException exception) {
            player.sendOverlayMessage(FrontierNotice.message(
                Component.translatableWithFallback("frontierunbound.hybrid.claim_failed", "Hybrid reward unavailable"),
                Component.literal(exception instanceof IOException ? "Could not save your reward. Try again." : exception.getMessage())));
            return 0;
        }
    }

    private static int change(CommandSourceStack source, boolean enabled) throws CommandSyntaxException {
        var frontier = FrontierCommands.active(source);
        if (frontier.progress().hybrid().enabled() == enabled) {
            return FrontierCommands.say(source, enabled ? "Hybrid Progression is already enabled."
                : "Hybrid Progression is already disabled.");
        }
        try {
            frontier.saveHybridMode(enabled);
            return FrontierCommands.say(source, enabled ? "Frontier Hybrid Progression enabled." : "Frontier Hybrid Progression disabled.");
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            throw FrontierCommands.ERROR.create(exception.getMessage());
        }
    }
}
