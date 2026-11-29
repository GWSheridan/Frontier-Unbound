package io.github.gwsheridan.frontierunbound;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

final class FrontierIndividualCommands {
    private FrontierIndividualCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> root() {
        return literal("individual")
            .executes(context -> status(context.getSource()))
            .then(literal("status").executes(context -> status(context.getSource())))
            .then(literal("enable").requires(FrontierCommands::canExpand)
                .executes(context -> FrontierCommands.say(context.getSource(),
                    "Individual Progression limits each survival player to their personal reach and pauses the current progression mode. "
                        + "Gather players at the Frontier origin, then run /frontier individual enable confirm."))
                .then(literal("confirm").executes(context -> mode(context.getSource(), true))))
            .then(literal("disable").requires(FrontierCommands::canExpand)
                .executes(context -> mode(context.getSource(), false)));
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var progress = FrontierCommands.active(source).progress();
        if (!progress.individual().enabled()) {
            return FrontierCommands.say(source, "Individual Progression is disabled in this world.");
        }
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return FrontierCommands.say(source, "Individual Progression is enabled in this world.");
        }
        var personal = progress.individual().view(player.getUUID(), progress.settings());
        String next = personal.nextReach() == 0 ? "Maximum reach unlocked."
            : "Next reach is %d × %d blocks at %d personal FXP.".formatted(
                personal.nextReach(), personal.nextReach(), personal.nextXp());
        return FrontierCommands.say(source, "%s · %d personal FXP · %d × %d blocks. %s".formatted(
            personal.stage(), personal.earned(), personal.reach(), personal.reach(), next));
    }

    private static int mode(CommandSourceStack source, boolean enabled) throws CommandSyntaxException {
        var frontier = FrontierCommands.active(source);
        if (frontier.progress().individual().enabled() == enabled) {
            return FrontierCommands.say(source, enabled ? "Individual Progression is already enabled."
                : "Individual Progression is already disabled.");
        }
        try {
            frontier.saveIndividualMode(enabled);
            return FrontierCommands.say(source, enabled ? "Frontier Individual Progression enabled."
                : "Frontier Individual Progression disabled.");
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            throw FrontierCommands.ERROR.create(exception.getMessage());
        }
    }
}
