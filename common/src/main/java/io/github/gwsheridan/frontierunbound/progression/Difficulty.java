package io.github.gwsheridan.frontierunbound.progression;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public enum Difficulty {
    PEACEFUL("0.25", 30),
    CASUAL("0.5", 60),
    NORMAL("1", 120),
    HARD("2", 240),
    EXTREME("4", 480),
    NIGHTMARE("8", 960),
    LEGENDARY("16", 1920),
    CUSTOM("1", 120);

    private final BigDecimal multiplier;
    private final int estimatedHours;

    Difficulty(String multiplier, int estimatedHours) {
        this.multiplier = new BigDecimal(multiplier);
        this.estimatedHours = estimatedHours;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int estimatedHours() {
        return estimatedHours;
    }

    public long requirement(long baseXp, BigDecimal customMultiplier) {
        return requirement(baseXp, customMultiplier, BigDecimal.ONE);
    }

    long requirement(long baseXp, BigDecimal customMultiplier, BigDecimal dimensionMultiplier) {
        BigDecimal scale = this == CUSTOM ? customMultiplier : multiplier;
        return scale.multiply(dimensionMultiplier).multiply(BigDecimal.valueOf(baseXp))
            .setScale(0, RoundingMode.CEILING)
            .min(BigDecimal.valueOf(Long.MAX_VALUE)).longValueExact();
    }
}
