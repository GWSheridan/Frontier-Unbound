package io.github.gwsheridan.frontierunbound;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class FrontierPrestigeCommands {
    private FrontierPrestigeCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> root() {
        return literal("prestige").executes(context -> status(context.getSource()))
            .then(literal("status").executes(context -> status(context.getSource())))
            .then(literal("claim").executes(context -> claim(context.getSource())));
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var world = FrontierCommands.active(source).progress();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return FrontierCommands.say(source, world.settings().prestige().enabled()
                ? "Prestige is enabled in this world." : "Prestige is disabled in this world.");
        }
        var view = world.prestige(player.getUUID());
        return FrontierCommands.say(source, switch (view.status()) {
            case DISABLED -> "Prestige is disabled in this world.";
            case NEEDS_UNBOUND -> "Reach the world's final stage to begin Prestige.";
            case COLLECTING -> "World Explorer · %d of %d personal post-Unbound FXP.".formatted(view.earned(), view.required());
            case READY -> "World Explorer is ready to claim. Open Prestige at a Frontier Nexus or use /frontier prestige claim.";
            case CLAIMED -> "Prestige rank · World Explorer.";
        });
    }

    private static int claim(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var frontier = FrontierCommands.active(source);
        try {
            frontier.claimWorldExplorer(player);
            return 1;
        } catch (IOException | IllegalStateException exception) {
            player.sendOverlayMessage(FrontierNotice.message(
                Component.translatableWithFallback("frontierunbound.prestige.unavailable", "Prestige unavailable"),
                Component.translatableWithFallback("frontierunbound.prestige.unavailable_detail", "%s",
                    exception instanceof IOException ? "Could not save your rank. Try again." : exception.getMessage())));
            return 0;
        }
    }
}
