package io.github.gwsheridan.frontierunbound.progression;

public record SurveyUpgrade(long price, int discountPercent) {
    public static final String ID = "survey_lines";
    public static final SurveyUpgrade DEFAULT = new SurveyUpgrade(12, 20);

    public SurveyUpgrade {
        if (price < 1 || discountPercent < 1 || discountPercent > 90) {
            throw new IllegalArgumentException("Survey Lines needs a positive price and a discount between 1% and 90%.");
        }
    }

}
