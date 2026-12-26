package com.toonlira.shared.constant;

/**
 * Nomes das caches Redis utilizadas pela aplicação.
 * <p>
 * Centralizados aqui para evitar strings mágicas nos {@code @Cacheable}
 * e {@code @CacheEvict} dos use cases.
 */
public final class CacheNames {
    private CacheNames() {}

    public static final String TITLES = "titles";
    public static final String TITLE = "title";
    public static final String TAG = "tag";
    public static final String RATING_AVERAGE = "rating-average";
    public static final String PUBLIC_STATS = "public-stats";
    public static final String SUBSCRIPTION_PLANS = "subscription-plans";
    public static final String USER_SOCIAL_COUNTS = "user-social-counts";
}
