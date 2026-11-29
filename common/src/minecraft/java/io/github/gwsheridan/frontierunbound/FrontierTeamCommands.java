package io.github.gwsheridan.frontierunbound;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.gwsheridan.frontierunbound.progression.TeamLedger;
import io.github.gwsheridan.frontierunbound.progression.CompetitiveProgress.Format;
import java.io.IOException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class FrontierTeamCommands {
    private FrontierTeamCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> root() {
        return literal("team")
            .executes(context -> status(context.getSource()))
            .then(literal("status").executes(context -> status(context.getSource())))
            .then(literal("leaderboard").executes(context -> leaderboard(context.getSource())))
            .then(literal("enable").requires(FrontierCommands::canExpand)
                .executes(context -> FrontierCommands.say(context.getSource(),
                    "Teams limits survival players to their team's reach and pauses the current progression mode. "
                        + "Gather players at the Frontier origin, then run /frontier team enable confirm."))
                .then(literal("confirm").executes(context -> mode(context.getSource(), true))))
            .then(literal("disable").requires(FrontierCommands::canExpand)
                .executes(context -> mode(context.getSource(), false)))
            .then(literal("create").then(argument("team", word()).executes(context -> edit(context.getSource(),
                (teams, player) -> "Created team " + teams.create(player.getUUID(), player.getScoreboardName(),
                    getString(context, "team")) + "."))))
            .then(literal("invite").then(argument("player", EntityArgument.player())
                .executes(context -> invite(context.getSource(), EntityArgument.getPlayer(context, "player")))))
            .then(literal("accept").then(argument("team", word()).executes(context -> edit(context.getSource(),
                (teams, player) -> "Joined team " + teams.accept(player.getUUID(), player.getScoreboardName(),
                    getString(context, "team")) + "."))))
            .then(literal("leave").executes(context -> edit(context.getSource(),
                (teams, player) -> "Left team " + teams.leave(player.getUUID()) + ".")))
            .then(literal("kick").then(argument("member", word()).executes(context -> edit(context.getSource(),
                (teams, player) -> {
                    String id = teams.membership(player.getUUID());
                    var removed = teams.kick(player.getUUID(), getString(context, "member"));
                    var online = player.level().getServer().getPlayerList().getPlayer(removed);
                    return online == null ? "Removed the member from " + id + "."
                        : "Removed " + online.getScoreboardName() + " from " + id + ".";
                }))))
            .then(literal("transfer").then(argument("member", word()).executes(context -> edit(context.getSource(),
                (teams, player) -> {
                    String id = teams.membership(player.getUUID());
                    var owner = teams.transfer(player.getUUID(), getString(context, "member"));
                    return teams.team(id).members().get(owner) + " now owns " + id + ".";
                }))));
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var progress = FrontierCommands.active(source).progress();
        var player = source.getPlayerOrException();
        if (progress.competitive().format() == Format.TEAMS) {
            FrontierCompetitiveCommands.status(source);
            String id = progress.teams().membership(player.getUUID());
            if (id == null) {
                return recruitment(source, progress.teams().invitations(player.getUUID()));
            }
            var names = progress.teams().team(id).members().values().stream().sorted().toList();
            return FrontierCommands.say(source, id + " · " + String.join(", ", names));
        }
        var view = progress.teams().view(player.getUUID(), progress.settings());
        if (view == null) {
            return FrontierCommands.say(source, "Teams is disabled in this world.");
        }
        if (view.id().isEmpty()) {
            FrontierCommands.say(source, "Public starting area · " + view.reach() + " × " + view.reach() + " blocks.");
            return recruitment(source, view.invites());
        }
        FrontierCommands.say(source, "%s · %s · %d team FXP · %d contributed · %d × %d blocks.".formatted(
            view.id(), view.stage(), view.earned(), view.contribution(), view.reach(), view.reach()));
        var team = progress.teams().team(view.id());
        var members = team.members().entrySet().stream().sorted(java.util.Map.Entry.comparingByValue())
            .map(entry -> entry.getValue() + (entry.getKey().equals(team.owner()) ? " (owner)" : "")
                + " " + team.contributions().getOrDefault(entry.getKey(), 0L) + " FXP").toList();
        return FrontierCommands.say(source, String.join(" · ", members));
    }

    private static int recruitment(CommandSourceStack source, List<String> invitations) {
        if (!invitations.isEmpty()) {
            FrontierCommands.say(source, "Available teams · " + String.join(", ", invitations) + ".");
        }
        return FrontierCommands.say(source, "Use /frontier team create <team> or /frontier team accept <team>.");
    }

    private static int leaderboard(CommandSourceStack source) throws CommandSyntaxException {
        var progress = active(source).progress();
        if (progress.competitive().format() == Format.TEAMS) {
            return FrontierCompetitiveCommands.leaderboard(source);
        }
        var leaders = progress.teams().leaderboard(progress.settings());
        if (leaders.isEmpty()) {
            return FrontierCommands.say(source, "No Frontier teams yet.");
        }
        for (var standing : leaders) {
            FrontierCommands.say(source, "%s · %d FXP · %d × %d blocks.".formatted(
                standing.id(), standing.earned(), standing.reach(), standing.reach()));
        }
        return leaders.size();
    }

    private static int mode(CommandSourceStack source, boolean enabled) throws CommandSyntaxException {
        var frontier = FrontierCommands.active(source);
        if (frontier.teamsEnabled() == enabled) {
            return FrontierCommands.say(source, enabled ? "Teams is already enabled." : "Teams is already disabled.");
        }
        try {
            frontier.saveTeams(frontier.progress().teams().withMode(enabled));
            return FrontierCommands.say(source, enabled ? "Frontier Teams enabled." : "Frontier Teams disabled.");
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            throw FrontierCommands.ERROR.create(exception.getMessage());
        }
    }

    private static int invite(CommandSourceStack source, ServerPlayer target) throws CommandSyntaxException {
        String id = change(source, (teams, player) -> teams.invite(player.getUUID(), target.getUUID()));
        target.sendOverlayMessage(FrontierNotice.message(Component.translatable("frontierunbound.team.invited", id),
            Component.literal("/frontier team accept " + id)));
        return FrontierCommands.say(source, "Invited " + target.getScoreboardName() + " to " + id + ".");
    }

    private static FrontierServer active(CommandSourceStack source) throws CommandSyntaxException {
        var frontier = FrontierCommands.active(source);
        if (!frontier.teamRosterActive()) {
            throw FrontierCommands.ERROR.create("Team rosters are available in Teams mode and team races.");
        }
        return frontier;
    }

    private static int edit(CommandSourceStack source, Edit update) throws CommandSyntaxException {
        return FrontierCommands.say(source, change(source, update));
    }

    private static String change(CommandSourceStack source, Edit update) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var frontier = active(source);
        var teams = frontier.progress().teams().copy();
        try {
            String result = update.apply(teams, player);
            frontier.saveTeams(teams);
            return result;
        } catch (IOException | IllegalStateException | IllegalArgumentException exception) {
            throw FrontierCommands.ERROR.create(exception.getMessage());
        }
    }

    @FunctionalInterface
    private interface Edit {
        String apply(TeamLedger teams, ServerPlayer player);
    }
}
