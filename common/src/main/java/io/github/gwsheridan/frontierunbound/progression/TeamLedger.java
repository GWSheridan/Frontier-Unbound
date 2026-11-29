package io.github.gwsheridan.frontierunbound.progression;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class TeamLedger {
    public static final int MAX_NAME = 20;
    public static final int MAX_MEMBERS = 32;
    public static final int MAX_LEADERS = 10;
    private static final int MAX_TEAMS = 128;
    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0,19}");
    private final boolean enabled;
    private final Map<String, Team> teams;
    private final transient Map<UUID, String> memberships;

    public TeamLedger() {
        this(false, Map.of());
    }

    private TeamLedger(boolean enabled, Map<String, Team> teams) {
        this.enabled = enabled;
        this.teams = new HashMap<>(teams);
        this.memberships = new HashMap<>();
        if (teams.size() > MAX_TEAMS) {
            throw new IllegalArgumentException("Too many saved Frontier teams");
        }
        teams.forEach((id, team) -> {
            if (!NAME.matcher(id).matches()) {
                throw new IllegalArgumentException("Invalid saved Frontier team name");
            }
            for (UUID member : team.members().keySet()) {
                if (memberships.putIfAbsent(member, id) != null) {
                    throw new IllegalArgumentException("A Frontier player belongs to multiple saved teams");
                }
            }
        });
    }

    public boolean enabled() {
        return enabled;
    }

    public TeamLedger copy() {
        return new TeamLedger(enabled, teams);
    }

    public TeamLedger withMode(boolean enabled) {
        return new TeamLedger(enabled, teams);
    }

    public void validate(FrontierSettings settings) {
        for (var team : teams.values()) {
            if (team.milestone() >= settings.milestones().size()) {
                throw new IllegalArgumentException("Invalid Frontier team milestone");
            }
        }
    }

    public String membership(UUID player) {
        return memberships.get(player);
    }

    public Team team(String id) {
        return teams.get(normalize(id));
    }

    public String create(UUID player, String playerName, String name) {
        requireUnteamed(player);
        String id = normalize(name);
        if (teams.containsKey(id)) {
            throw new IllegalStateException("That team name is taken.");
        }
        if (teams.size() >= MAX_TEAMS) {
            throw new IllegalStateException("This world has reached its team limit.");
        }
        teams.put(id, new Team(player, Map.of(player, playerName), Set.of(), Map.of(), 0, 0));
        memberships.put(player, id);
        clearInvites(player);
        return id;
    }

    public String invite(UUID owner, UUID invited) {
        String id = owned(owner);
        requireUnteamed(invited);
        var team = teams.get(id);
        if (team.members().size() >= MAX_MEMBERS) {
            throw new IllegalStateException("This team is full.");
        }
        if (team.invites().contains(invited)) {
            throw new IllegalStateException("That player already has an invitation.");
        }
        if (team.invites().size() >= MAX_MEMBERS) {
            throw new IllegalStateException("This team has too many outstanding invitations.");
        }
        var invites = new LinkedHashSet<>(team.invites());
        invites.add(invited);
        teams.put(id, team.withRoster(team.owner(), team.members(), invites));
        return id;
    }

    public String accept(UUID player, String playerName, String name) {
        requireUnteamed(player);
        String id = normalize(name);
        var team = required(id);
        boolean reclaiming = team.members().isEmpty() && team.owner().equals(player);
        if (!reclaiming && !team.invites().contains(player)) {
            throw new IllegalStateException("You need an invitation to join that team.");
        }
        if (team.members().size() >= MAX_MEMBERS) {
            throw new IllegalStateException("This team is full.");
        }
        var members = new LinkedHashMap<>(team.members());
        members.put(player, playerName);
        var invites = new LinkedHashSet<>(team.invites());
        invites.remove(player);
        teams.put(id, team.withRoster(team.owner(), members, invites));
        memberships.put(player, id);
        clearInvites(player);
        return id;
    }

    private void clearInvites(UUID player) {
        teams.replaceAll((other, candidate) -> {
            if (!candidate.invites().contains(player)) {
                return candidate;
            }
            var remaining = new LinkedHashSet<>(candidate.invites());
            remaining.remove(player);
            return candidate.withRoster(candidate.owner(), candidate.members(), remaining);
        });
    }

    public String leave(UUID player) {
        String id = joined(player);
        var team = teams.get(id);
        if (team.owner().equals(player) && team.members().size() > 1) {
            throw new IllegalStateException("Transfer ownership to a teammate before leaving.");
        }
        remove(id, team, player);
        return id;
    }

    public UUID kick(UUID owner, String name) {
        String id = owned(owner);
        var team = teams.get(id);
        UUID member = team.resolve(name);
        if (member.equals(owner)) {
            throw new IllegalStateException("Use the leave command to leave your own team.");
        }
        remove(id, team, member);
        return member;
    }

    public UUID transfer(UUID owner, String name) {
        String id = owned(owner);
        var team = teams.get(id);
        UUID member = team.resolve(name);
        if (member.equals(owner)) {
            throw new IllegalStateException("Choose another member as the new owner.");
        }
        teams.put(id, team.withRoster(member, team.members(), team.invites()));
        return member;
    }

    public boolean refreshName(UUID player, String name) {
        String id = membership(player);
        if (id == null || name.equals(teams.get(id).members().get(player))) {
            return false;
        }
        var team = teams.get(id);
        var members = new LinkedHashMap<>(team.members());
        members.put(player, name);
        teams.put(id, team.withRoster(team.owner(), members, team.invites()));
        return true;
    }

    private void remove(String id, Team team, UUID member) {
        var members = new LinkedHashMap<>(team.members());
        members.remove(member);
        teams.put(id, team.withRoster(team.owner(), members, members.isEmpty() ? Set.of() : team.invites()));
        memberships.remove(member);
    }

    void credit(UUID player, long amount, FrontierSettings settings) {
        if (!enabled || player == null || amount <= 0) {
            return;
        }
        String id = membership(player);
        if (id == null) {
            return;
        }
        var team = teams.get(id);
        long credit = Math.min(amount, Long.MAX_VALUE - team.earned());
        if (credit == 0) {
            return;
        }
        long earned = team.earned() + credit;
        var contributions = new HashMap<>(team.contributions());
        contributions.merge(player, credit, Long::sum);
        teams.put(id, new Team(team.owner(), team.members(), team.invites(), contributions, earned,
            milestone(settings, team.milestone(), earned)));
    }

    void updateDifficulty(FrontierSettings settings) {
        if (enabled) {
            teams.replaceAll((id, team) -> new Team(team.owner(), team.members(), team.invites(), team.contributions(),
                team.earned(), milestone(settings, team.milestone(), team.earned())));
        }
    }

    public int reach(UUID player, FrontierSettings settings) {
        String id = membership(player);
        return id == null ? settings.startingWidth() : width(teams.get(id), settings);
    }

    public View view(UUID player, FrontierSettings settings) {
        if (!enabled) {
            return null;
        }
        String id = membership(player);
        var team = id == null ? null : teams.get(id);
        var leaders = leaderboard(settings);
        if (team == null) {
            var invites = teams.entrySet().stream().filter(entry -> entry.getValue().invites().contains(player)
                || entry.getValue().members().isEmpty() && entry.getValue().owner().equals(player))
                .map(Map.Entry::getKey).sorted().limit(MAX_LEADERS).toList();
            return new View("", false, 0, 0, 0, settings.startingWidth(), "", 0, leaders, invites);
        }
        return new View(id, team.owner().equals(player), team.members().size(), team.earned(),
            team.contributions().getOrDefault(player, 0L), width(team, settings), stage(team, settings),
            nextXp(team, settings), leaders, List.of());
    }

    public List<Standing> leaderboard(FrontierSettings settings) {
        return teams.entrySet().stream().sorted(Map.Entry.<String, Team>comparingByValue(
                Comparator.comparingLong(Team::earned).reversed()).thenComparing(Map.Entry.comparingByKey()))
            .limit(MAX_LEADERS).map(entry -> new Standing(entry.getKey(), entry.getValue().earned(),
                width(entry.getValue(), settings))).toList();
    }

    public static int width(Team team, FrontierSettings settings) {
        return settings.width(settings.milestones().get(team.milestone()));
    }

    public static String stage(Team team, FrontierSettings settings) {
        for (int index = team.milestone(); index >= 0; index--) {
            var step = settings.milestones().get(index);
            if (step.stage() != null) {
                return step.name();
            }
        }
        throw new IllegalStateException("Missing starting Frontier stage.");
    }

    private static long nextXp(Team team, FrontierSettings settings) {
        int current = width(team, settings);
        for (int index = team.milestone() + 1; index < settings.milestones().size(); index++) {
            var step = settings.milestones().get(index);
            if (settings.width(step) > current) {
                return settings.requirement(step);
            }
        }
        return 0;
    }

    private static int milestone(FrontierSettings settings, int current, long earned) {
        var steps = settings.milestones();
        while (current + 1 < steps.size() && earned >= settings.requirement(steps.get(current + 1))) {
            current++;
        }
        return current;
    }

    private static String normalize(String name) {
        String id = name.toLowerCase(Locale.ROOT);
        if (!NAME.matcher(id).matches()) {
            throw new IllegalStateException("Team names use up to 20 letters, digits, underscores or hyphens and start with a letter or digit.");
        }
        return id;
    }

    private void requireUnteamed(UUID player) {
        if (membership(player) != null) {
            throw new IllegalStateException("Leave your current team before joining another.");
        }
    }

    private String joined(UUID player) {
        String id = membership(player);
        if (id == null) {
            throw new IllegalStateException("You have not joined a Frontier team.");
        }
        return id;
    }

    private String owned(UUID player) {
        String id = joined(player);
        if (!teams.get(id).owner().equals(player)) {
            throw new IllegalStateException("Only the team owner can do that.");
        }
        return id;
    }

    private Team required(String id) {
        var team = teams.get(id);
        if (team == null) {
            throw new IllegalStateException("Unknown Frontier team.");
        }
        return team;
    }

    public record Team(UUID owner, Map<UUID, String> members, Set<UUID> invites,
                       Map<UUID, Long> contributions, long earned, int milestone) {
        public Team {
            Objects.requireNonNull(owner, "owner");
            members = Map.copyOf(members);
            invites = Set.copyOf(invites);
            contributions = Map.copyOf(contributions);
            if (earned < 0 || milestone < 0 || members.size() > MAX_MEMBERS || invites.size() > MAX_MEMBERS
                || !members.isEmpty() && !members.containsKey(owner) || members.isEmpty() && !invites.isEmpty()
                || invites.stream().anyMatch(members::containsKey)
                || members.values().stream().anyMatch(name -> name.isBlank() || name.length() > 16)) {
                throw new IllegalArgumentException("Invalid saved Frontier team");
            }
            long sum = 0;
            for (long amount : contributions.values()) {
                if (amount <= 0 || amount > earned - sum) {
                    throw new IllegalArgumentException("Invalid saved Frontier team contributions");
                }
                sum += amount;
            }
            if (sum != earned) {
                throw new IllegalArgumentException("Team FXP must equal the sum of its contributions");
            }
        }

        private Team withRoster(UUID owner, Map<UUID, String> members, Set<UUID> invites) {
            return new Team(owner, members, invites, contributions, earned, milestone);
        }

        UUID resolve(String name) {
            try {
                var id = UUID.fromString(name);
                if (members.containsKey(id)) {
                    return id;
                }
            } catch (IllegalArgumentException ignored) {
                // Names are available for ordinary roster management.
            }
            var matches = members.entrySet().stream()
                .filter(entry -> entry.getValue().equalsIgnoreCase(name)).map(Map.Entry::getKey).toList();
            if (matches.size() != 1) {
                throw new IllegalStateException("Choose an unambiguous team member name or UUID.");
            }
            return matches.getFirst();
        }
    }

    public record View(String id, boolean owner, int members, long earned, long contribution, int reach,
                       String stage, long nextXp, List<Standing> leaderboard, List<String> invites) {
    }

    public record Standing(String id, long earned, int reach) {
    }
}
