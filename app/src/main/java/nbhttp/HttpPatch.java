package nbhttp;

import java.util.LinkedHashMap;
import java.util.Map;

public final class HttpPatch {
    private HttpPatch() {
    }

    public static Map<String, String> parseHeaders(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        String[] lines = raw.split("\\r?\\n", -1);
        for (String line : lines) {
            if (line == null) continue;
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int idx = trimmed.indexOf(':');
            if (idx <= 0) continue;
            String k = trimmed.substring(0, idx).trim();
            String v = trimmed.substring(idx + 1).trim();
            if (!k.isEmpty()) {
                map.put(k, v);
            }
        }
        return map.isEmpty() ? null : map;
    }
}
