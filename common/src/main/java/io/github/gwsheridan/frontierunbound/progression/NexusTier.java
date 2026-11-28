package io.github.gwsheridan.frontierunbound.progression;

public enum NexusTier {
    BASIC("basic"), REINFORCED("reinforced"), ADVANCED("advanced"), ENCHANTED("enchanted"), ANCIENT("ancient");

    private final String id;

    NexusTier(String id) {
        this.id = id;
    }

    public static NexusTier highest() {
        var tiers = values();
        return tiers[tiers.length - 1];
    }

    public String id() {
        return id;
    }

    public boolean supports(NexusTier minimum) {
        return ordinal() >= minimum.ordinal();
    }
}
