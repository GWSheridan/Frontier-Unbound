package io.github.gwsheridan.frontierunbound;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.gwsheridan.frontierunbound.progression.CompetitiveProgress.Format;
import java.io.IOException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

final class FrontierCompetitiveCommands {
    private FrontierCompetitiveCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> root() {
        return literal("competitive")
            .executes(context -> status(context.getSource()))
            .then(literal("status").executes(context -> status(context.getSource())))
            .then(literal("leaderboard").executes(context -> leaderboard(context.getSource())))
            .then(literal("enable").requires(FrontierCommands::canExpand)
                .then(format(Format.PLAYERS)).then(format(Format.TEAMS)))
            .then(literal("disable").requires(FrontierCommands::canExpand)
                .executes(context -> change(context.getSource(), null)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> format(Format format) {
        return literal(format.id())
            .executes(context -> FrontierCommands.say(context.getSource(),
                "This switches the world to a race for territory. Gather players at the Frontier origin, then run "
                    + "/frontier competitive enable " + format.id() + " confirm."))
            .then(literal("confirm").executes(context -> change(context.getSource(), format)));
    }

    static int status(CommandSourceStack source) throws CommandSyntaxException {
        var world = FrontierCommands.active(source).progress();
        var race = world.competitive();
        if (!race.enabled()) {
            return FrontierCommands.say(source, "Competitive Progression is disabled in this world.");
        }
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return FrontierCommands.say(source, "Frontier race active for " + race.format().id() + ".");
        }
        var view = race.view(player.getUUID(), world);
        if (view.entrant().isEmpty() && view.format() == Format.TEAMS) {
            return FrontierCommands.say(source, "Join a team to score territory. Use /frontier team status to check invitations.");
        }
        String rank = view.rank() == 0 ? "Unranked" : "Rank " + view.rank();
        return FrontierCommands.say(source, "%s race · %s · %d unlocked blocks² · %d race FXP · %d × %d reach.".formatted(
            race.format() == Format.PLAYERS ? "Player" : "Team", rank, view.area(), view.earned(), view.reach(), view.reach()));
    }

    static int leaderboard(CommandSourceStack source) throws CommandSyntaxException {
        var world = FrontierCommands.active(source).progress();
        if (!world.competitive().enabled()) {
            return FrontierCommands.say(source, "Competitive Progression is disabled in this world.");
        }
        var leaders = world.competitive().leaders(world);
        if (leaders.isEmpty()) {
            return FrontierCommands.say(source, "The race has no ranked entrants yet.");
        }
        for (var row : leaders) {
            FrontierCommands.say(source, "#%d · %s · %d blocks² · %d race FXP".formatted(
                row.rank(), row.name(), row.area(), row.earned()));
        }
        return leaders.size();
    }

    private static int change(CommandSourceStack source, Format format) throws CommandSyntaxException {
        var frontier = FrontierCommands.active(source);
        if (frontier.progress().competitive().format() == format) {
            return FrontierCommands.say(source, format == null ? "Competitive Progression is already disabled."
                : "The Frontier race is already active for " + format.id() + ".");
        }
        try {
            frontier.saveCompetition(format);
            return FrontierCommands.say(source, format == null ? "Frontier Competitive Progression disabled."
                : "Frontier race enabled for " + format.id() + ".");
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            throw FrontierCommands.ERROR.create(exception.getMessage());
        }
    }
}
