package antan.cobblemon_battle_overhaul.rules;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Names {
    private Names() {
    }

    public static String key(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (char c : value.toLowerCase(Locale.ROOT).toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    public static List<String> cleanList(List<String> input) {
        Set<String> out = new LinkedHashSet<>();
        if (input != null) {
            for (String value : input) {
                String key = key(value);
                if (!key.isEmpty() && key.length() <= 32) {
                    out.add(key);
                }
                if (out.size() >= 64) {
                    break;
                }
            }
        }
        return new ArrayList<>(out);
    }

    public static Set<String> keySet(Iterable<String> input) {
        Set<String> out = new LinkedHashSet<>();
        if (input != null) {
            for (String value : input) {
                String key = key(value);
                if (!key.isEmpty()) {
                    out.add(key);
                }
            }
        }
        return out;
    }
}
