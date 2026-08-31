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
}
