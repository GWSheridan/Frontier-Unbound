package io.github.gwsheridan.frontierunbound.progression;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public record CustomWorldChallenge(String id, String name, String description, Trigger trigger, String entry,
                                   WorldChallenge.Rule rule) {
    public static final int MAX_CHALLENGES = 64;
    public static final int MAX_ID = 80;
    public static final int MAX_NAME = 48;
    public static final int MAX_DESCRIPTION = 120;
    public static final int MAX_ENTRY = 128;
    private static final Pattern RESOURCE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public CustomWorldChallenge {
        Objects.requireNonNull(trigger, "Challenge trigger is required");
        Objects.requireNonNull(rule, "Challenge target and reward are required");
        if (!resourceId(id, MAX_ID) || !resourceId(entry, MAX_ENTRY)
            || !text(name, MAX_NAME) || !text(description, MAX_DESCRIPTION) || rule.target() == 0) {
            throw new IllegalArgumentException("Invalid custom world challenge " + id);
        }
    }

    static List<CustomWorldChallenge> validated(List<CustomWorldChallenge> challenges) {
        var definitions = challenges == null ? List.<CustomWorldChallenge>of() : List.copyOf(challenges);
        if (definitions.size() > MAX_CHALLENGES) {
            throw new IllegalArgumentException("At most " + MAX_CHALLENGES + " custom world challenges are supported");
        }
        var ids = new HashSet<String>();
        for (var challenge : definitions) {
            if (!ids.add(challenge.id())) {
                throw new IllegalArgumentException("Duplicate custom world challenge " + challenge.id());
            }
        }
        return definitions;
    }

    private static boolean resourceId(String value, int limit) {
        return value != null && value.length() <= limit && RESOURCE_ID.matcher(value).matches();
    }

    private static boolean text(String value, int limit) {
        return value != null && !value.isBlank() && value.length() <= limit
            && value.codePoints().noneMatch(Character::isISOControl);
    }

    public enum Trigger { MINE_BLOCK, KILL_ENTITY }

    public record Status(CustomWorldChallenge definition, int count) {
        public Status {
            if (count < 0 || count > definition.rule().target()) {
                throw new IllegalArgumentException("Invalid custom world challenge status");
            }
        }
    }
}
