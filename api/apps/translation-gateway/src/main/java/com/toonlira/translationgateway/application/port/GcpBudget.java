package com.toonlira.translationgateway.application.port;

/** A successful reservation is durable before the caller may start a paid RPC. */
public interface GcpBudget {
    Reservation reserve(int cents);

    /** Settle once on a confirmed response. Ambiguous failures retain the full reservation. */
    interface Reservation {
        void settle(int cents);
    }
}
