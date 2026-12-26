package com.toonlira.translationgateway.infrastructure;

import java.nio.charset.StandardCharsets;

/** Planning rates, including paid tiers from the first unit. See docs/gcp-budget.md. */
public final class GcpRates {
    public static final String PRICED_MODEL = "gemini-3.8-flash";
    private static final long BRL_CENTS_PER_USD = 700;
    private static final int OUTPUT_ALLOWANCE = 30_000;

    private GcpRates() {}

    public static int visionImage() {
        return cents(1_500);
    }

    public static int translationReservation(String html) {
        return translation(html, Math.max(OUTPUT_ALLOWANCE, 4L * points(html)));
    }

    public static int translation(String html, String output) {
        return translation(html, points(output));
    }

    private static int translation(String html, long output) {
        return cents(10L * (points(html) + output));
    }

    public static int gemini(String model, String system, String user, int maxOutputTokens) {
        if (!PRICED_MODEL.equals(model)) throw new IllegalStateException("Unpriced Gemini model");
        long input = 4096L + system.getBytes(StandardCharsets.UTF_8).length + user.getBytes(StandardCharsets.UTF_8).length;
        return cents(2L * input + 9L * maxOutputTokens);
    }

    private static int points(String text) {
        return text.codePointCount(0, text.length());
    }

    private static int cents(long microDollars) {
        return Math.toIntExact(Math.ceilDiv(microDollars * BRL_CENTS_PER_USD, 1_000_000L));
    }
}
