package io.github.andenbeers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class RobotsRules {

    private final List<String> disallowed = new ArrayList<>();

    public RobotsRules(String robotsTxt) {
        if (robotsTxt == null) {
            return;
        }
        String text = robotsTxt.startsWith("﻿") ? robotsTxt.substring(1) : robotsTxt;
        boolean applies = false;
        boolean readingAgents = false;
        for (String line : text.split("\\r\\n|\\r|\\n")) {
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            line = line.trim();
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }

            String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();

            if (key.equals("user-agent")) {
                if (!readingAgents) {
                    applies = false;
                }
                applies |= value.equals("*");
                readingAgents = true;
            } else {
                readingAgents = false;
                if (key.equals("disallow") && applies && !value.isEmpty()) {
                    disallowed.add(value);
                }
            }
        }
    }

    public boolean allows(String path) {
        String target = path == null || path.isEmpty() ? "/" : path;
        for (String prefix : disallowed) {
            if (target.startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }
}
