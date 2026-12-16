package com.pixai.app;

public final class ApiEndpoint {
    private ApiEndpoint() {}

    public static String normalize(String value) {
        if (value == null) return "";
        String clean = value.trim();
        while (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        if (!clean.isEmpty() && !(clean.startsWith("https://") || clean.startsWith("http://"))) {
            clean = "https://" + clean;
        }
        return clean;
    }
}
