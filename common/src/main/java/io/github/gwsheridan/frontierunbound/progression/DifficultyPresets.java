package io.github.gwsheridan.frontierunbound.progression;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

public record DifficultyPresets(String selected, Map<String, Definition> definitions) {
    public static final int MAX_NAME = 48;
    public static final int MAX_PRESETS = 32;
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    public static final DifficultyPresets EMPTY = new DifficultyPresets(null, Map.of());

    public DifficultyPresets {
        definitions = definitions == null ? Map.of() : Map.copyOf(definitions);
        if (definitions.size() > MAX_PRESETS) {
            throw new IllegalArgumentException("At most " + MAX_PRESETS + " named difficulty presets are supported");
        }
        if ((selected != null && !validId(selected)) || definitions.keySet().stream().anyMatch(id -> !validId(id))) {
            throw new IllegalArgumentException("Expected a namespaced difficulty preset ID of at most 128 characters");
        }
    }

    public static boolean validId(String id) {
        return id != null && id.length() <= 128 && ID.matcher(id).matches();
    }

    public Definition selectedDefinition() {
        return selected == null ? null : definition(selected);
    }

    Definition definition(String id) {
        var definition = definitions.get(id);
        if (definition == null) {
            throw new IllegalArgumentException("Unknown Frontier difficulty preset " + id);
        }
        return definition;
    }

    public DifficultyPresets withDefinitions(Map<String, Definition> source) {
        if (source.isEmpty()) {
            return this;
        }
        var merged = new HashMap<>(definitions);
        merged.putAll(source);
        return new DifficultyPresets(selected, merged);
    }

    DifficultyPresets withSelected(String id) {
        return new DifficultyPresets(id, definitions);
    }

    public record Definition(String name, BigDecimal multiplier) {
        public Definition {
            if (name == null || name.isBlank() || name.length() > MAX_NAME || name.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Difficulty preset name must contain 1–" + MAX_NAME + " printable characters");
            }
            if (!FrontierSettings.isValidCustomMultiplier(multiplier)) {
                throw new IllegalArgumentException("Difficulty multiplier must be between 0.001 and 10000 with at most six decimals");
            }
        }
    }
}
