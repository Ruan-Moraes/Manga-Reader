package com.toonlira.trending.application.port;

import java.util.function.IntSupplier;

@FunctionalInterface
public interface TrendRecalculationLock {
    int execute(IntSupplier recalculation);
}
