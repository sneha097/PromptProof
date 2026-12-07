package com.promptproof.apitests;

/** Where the services under test live. Override with -Dpromptproof.url=... or the PROMPTPROOF_URL env var. */
public final class ApiConfig {

    public static final String PROMPTPROOF_URL = setting("promptproof.url", "PROMPTPROOF_URL", "http://localhost:8080");
    public static final String HR_ASSIST_URL = setting("hrassist.url", "HR_ASSIST_URL", "http://localhost:8081");

    private ApiConfig() {
    }

    private static String setting(String property, String envVar, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(envVar);
        }
        return value == null || value.isBlank() ? fallback : value;
    }
}