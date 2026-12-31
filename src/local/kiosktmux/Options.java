// SPDX-License-Identifier: Apache-2.0
package local.kiosktmux;

import java.util.Locale;
import java.util.Map;

/** Copy only known arguments; credentials never come from the card. */
final class Options {
    final int server, interval, horizontal, font, vertical;
    final String pane, scale, align, weight;
    final boolean status, diagnostic;

    Options(Map<String, Object> a) {
        server = number(a, "server", 1);
        interval = clamp(number(a, "interval", 500), 500, 5000);
        pane = text(a, "pane");
        scale = choice(text(a, "scale"), "fill", "fit", "zoom");
        align = choice(text(a, "vertical_alignment"), "center", "top", "bottom");
        weight = choice(text(a, "font_weight"), "medium", "normal", "bold");
        status = flag(a, "status");
        diagnostic = flag(a, "diagnostic");
        horizontal = clamp(number(a, "horizontal_stretch", 100), 50, 150);
        font = clamp(number(a, "font_scale", 100), 50, 150);
        vertical = number(a, "vertical_stretch", 0);
    }

    int stretch(String mode) {
        if (vertical == 0) return "fill".equals(mode) ? 0 : 100;
        return clamp(vertical, 100, 150);
    }

    private static int clamp(int x, int low, int high) {
        return Math.max(low, Math.min(x, high));
    }

    private static String choice(String value, String fallback, String a, String b) {
        return a.equals(value) || b.equals(value) ? value : fallback;
    }

    static String text(Map<String, Object> m, String k) {
        Object value = m.get(k);
        return value == null ? "" : String.valueOf(value);
    }

    private static boolean flag(Map<String, Object> m, String k) {
        return "true".equalsIgnoreCase(text(m, k)) || "1".equals(text(m, k));
    }

    static int number(Map<String, Object> m, String k, int fallback) {
        if (!m.containsKey(k)) return fallback;
        try {
            double value = Double.parseDouble(text(m, k));
            if (value == (int) value) return (int) value;
        } catch (NumberFormatException ignored) { }
        // Never silently send credentials to a different server/port.
        return k.startsWith("port") || k.equals("server") ? -1 : fallback;
    }

    static final class Target {
        final String host, user, password, endpoint, slotIssue;
        final int port;

        Target(Map<String, Object> settings, int n) {
            host = text(settings, "host" + n);
            user = text(settings, "user" + n);
            password = text(settings, "password" + n);
            slotIssue = text(settings, "slotIssue" + n);
            port = number(settings, "port" + n, 22);
            endpoint = host.toLowerCase(Locale.ROOT) + ":" + port;
        }

        boolean valid() {
            return slotIssue.isEmpty() && port > 0 && port <= 65535 && !host.isEmpty() && host.length() <= 253
                && !host.matches(".*[\\s\\p{Cc}/@].*") && !host.contains("\n") && !host.contains("\r")
                && !user.trim().isEmpty() && user.length() <= 512 && !user.matches("(?s).*\\p{Cc}.*")
                && password.length() <= 512;
        }
    }
}
