package io.github.gwsheridan.frontierunbound.progression;

import java.util.Objects;

public record DimensionProgress(WorldProgress.Origin origin, long earned, long spendable, int step) {
    public DimensionProgress {
        Objects.requireNonNull(origin, "Dimension origin");
        if (earned < 0 || spendable < 0 || spendable > earned || step < 0) {
            throw new IllegalArgumentException("Invalid dimension progression.");
        }
    }

    public TerritoryBounds bounds(DimensionRules.Rule rule) {
        return TerritoryBounds.start(origin, rule.steps().get(step).width());
    }

    DimensionProgress advance(DimensionRules.Rule rule, long worldXp, FrontierSettings settings, int discount) {
        int upgraded = rule.advance(step, earned, worldXp, settings, discount);
        return upgraded == step ? this : new DimensionProgress(origin, earned, spendable, upgraded);
    }
}
