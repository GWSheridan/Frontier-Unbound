package io.github.gwsheridan.frontierunbound.progression;

import java.util.EnumSet;
import java.util.Set;

record DifficultyHistory(boolean verifiedFromActivation, Set<Difficulty> presets) {
    DifficultyHistory {
        presets = Set.copyOf(presets);
        if (presets.isEmpty()) {
            throw new IllegalArgumentException("Frontier difficulty history needs at least one preset");
        }
    }

    static DifficultyHistory started(Difficulty preset) {
        return new DifficultyHistory(true, Set.of(preset));
    }

    static DifficultyHistory legacy(FrontierSettings settings) {
        return new DifficultyHistory(settings.difficultyLock() == FrontierSettings.LockMode.PERMANENT,
            Set.of(settings.difficulty()));
    }

    DifficultyHistory withPreset(Difficulty preset) {
        if (presets.contains(preset)) {
            return this;
        }
        var used = EnumSet.copyOf(presets);
        used.add(preset);
        return new DifficultyHistory(verifiedFromActivation, used);
    }

    Difficulty masteredPreset() {
        if (!verifiedFromActivation || presets.size() != 1) {
            return null;
        }
        Difficulty preset = presets.iterator().next();
        return preset == Difficulty.CUSTOM ? null : preset;
    }
}
