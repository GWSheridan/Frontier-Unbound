package io.github.gwsheridan.frontierunbound.progression;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum SurvivalGoal {
    FIRST_VEIN("mining/first_vein"),
    BASE_METALS("mining/base_metals"),
    RARE_FINDS("mining/rare_finds"),
    FIRST_HARVEST("farming/first_harvest"),
    ROOT_AND_GRAIN("farming/root_and_grain"),
    FULL_BASKET("farming/full_basket"),
    HOLD_THE_LINE("combat/hold_the_line"),
    THREE_THREATS("combat/three_threats"),
    COUNTERSHOT("combat/countershot");

    private static final Set<String> IDS = Arrays.stream(values())
        .map(goal -> "frontierunbound:" + goal.path()).collect(Collectors.toUnmodifiableSet());
    private final String path;

    SurvivalGoal(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static boolean includes(String id) {
        return IDS.contains(id);
    }
}
