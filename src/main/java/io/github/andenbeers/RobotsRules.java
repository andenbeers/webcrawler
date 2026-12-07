package io.github.andenbeers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RobotsRules {

    private final List<String> disallowed = new ArrayList<>();

    public RobotsRules(String robotsTxt) {
        boolean applies = false;
        for (String line : robotsTxt.split("\n")) {
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            int colon = line.indexOf(':');
            String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();

            if (key.equals("user-agent")) {
                applies = value.equals("*");
            } else if (key.equals("disallow") && applies && !value.isEmpty()) {
                disallowed.add(value);
            }
        }
    }

    public boolean allows(String path) {
        for (String prefix : disallowed) {
            if (path.startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }
}
