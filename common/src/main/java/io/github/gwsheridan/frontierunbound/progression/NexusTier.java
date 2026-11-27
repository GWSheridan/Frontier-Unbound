package io.github.gwsheridan.frontierunbound.progression;

public enum NexusTier {
    BASIC("basic"), REINFORCED("reinforced"), ADVANCED("advanced"), ENCHANTED("enchanted");

    private final String id;

    NexusTier(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean supports(NexusTier minimum) {
        return ordinal() >= minimum.ordinal();
    }
}
