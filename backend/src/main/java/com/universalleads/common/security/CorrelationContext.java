package com.universalleads.common.security;

import org.slf4j.MDC;

import java.util.UUID;

public final class CorrelationContext {

    private static final ThreadLocal<String> CORRELATION_ID = new ThreadLocal<>();
    public static final String MDC_KEY = "correlationId";

    private CorrelationContext() {
    }

    public static String start() {
        String value = UUID.randomUUID().toString();
        CORRELATION_ID.set(value);
        MDC.put(MDC_KEY, value);
        return value;
    }

    public static String get() {
        String value = CORRELATION_ID.get();
        return value == null ? "unknown" : value;
    }

    public static void clear() {
        CORRELATION_ID.remove();
        MDC.remove(MDC_KEY);
    }
}
