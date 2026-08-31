package io.lolae.api.messaging;

import java.util.List;

public final class Markdown {

    private Markdown() {
    }

    public static String link(String text, String url) {
        return url == null || url.isBlank() ? text : "[" + text + "](" + url + ")";
    }

    public static String bullets(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append("• ").append(line).append('\n');
        }
        return sb.toString().stripTrailing();
    }

    public static String orDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    /** A traffic-light dot for a deal-health label, so the reader gets the signal at a glance. */
    public static String healthDot(String health) {
        if (health == null) {
            return "⚪";
        }
        return switch (health.trim().toUpperCase()) {
            case "STRONG" -> "🟢";
            case "PROMISING" -> "🟡";
            case "AT_RISK", "AT-RISK" -> "🟠";
            case "STALLED" -> "🔴";
            default -> "⚪";
        };
    }
}
