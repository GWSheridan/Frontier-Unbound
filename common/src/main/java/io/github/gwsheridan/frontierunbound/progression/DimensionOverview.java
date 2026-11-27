package io.github.gwsheridan.frontierunbound.progression;

public record DimensionOverview(String id, DimensionRules.Mode mode, boolean accessible, boolean visited,
                                int width, long earned, long spendable, long entryXp, int nextWidth,
                                long nextXp, long nextOverworldXp) {
    public static DimensionOverview from(String id, WorldProgress progress) {
        var rule = progress.settings().dimensions().rule(id);
        if (rule == null) {
            return new DimensionOverview(id, null, true, false, 0, 0, 0, 0, 0, 0, 0);
        }
        var state = progress.dimension(id);
        int discount = progress.dimensionDiscount(id);
        int step = state == null ? rule.advance(0, 0, progress.earnedXp(), progress.settings(), discount) : state.step();
        var next = step + 1 < rule.steps().size() ? rule.steps().get(step + 1) : null;
        boolean shared = rule.mode() == DimensionRules.Mode.SHARED;
        return new DimensionOverview(id, rule.mode(), progress.canEnter(id), state != null,
            rule.steps().get(step).width(), shared ? progress.earnedXp() : state == null ? 0 : state.earned(),
            shared ? progress.spendableXp() : state == null ? 0 : state.spendable(), rule.entryXp(),
            next == null ? 0 : next.width(), next == null ? 0 : rule.requirement(next, progress.settings(), discount),
            next == null ? 0 : next.overworldXp());
    }
}
