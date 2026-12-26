package nbhttp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public final class CfgMigrate {
    private CfgMigrate() {
    }

    public static String migrate(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        try {
            JSONObject root = new JSONObject(str);
            boolean dnsChanged = migrateDns(root);
            InboundState inboundState = migrateInbounds(root);
            boolean routeChanged = migrateRouteActions(root, inboundState);
            return (dnsChanged || inboundState.changed || routeChanged) ? root.toString() : str;
        } catch (Throwable th) {
            System.err.println("CfgMigrate failed: " + th);
            return str;
        }
    }

    private static boolean migrateDns(JSONObject root) {
        JSONObject dns = root.optJSONObject("dns");
        if (dns == null) {
            return false;
        }
        boolean changed = false;
        JSONObject fakeip = dns.optJSONObject("fakeip");
        String fakeInet4 = "198.18.0.0/15";
        String fakeInet6 = "fc00::/18";
        boolean fakeEnabled = false;
        if (fakeip != null) {
            fakeEnabled = fakeip.optBoolean("enabled", true);
            String v4 = fakeip.optString("inet4_range", "").trim();
            if (!v4.isEmpty()) fakeInet4 = v4;
            String v6 = fakeip.optString("inet6_range", "").trim();
            if (!v6.isEmpty()) fakeInet6 = v6;
            dns.remove("fakeip");
            changed = true;
        }
        JSONArray servers = dns.optJSONArray("servers");
        boolean hasFakeServer = false;
        if (servers != null) {
            for (int i = 0; i < servers.length(); i++) {
                JSONObject srv = servers.optJSONObject(i);
                if (srv == null) continue;
                if (srv.has("address")) {
                    String addr = srv.optString("address", "");
                    srv.remove("address");
                    applyAddress(srv, addr);
                    changed = true;
                }
                if (srv.has("address_resolver")) {
                    String resolver = srv.optString("address_resolver", "");
                    srv.remove("address_resolver");
                    JSONObject dr = new JSONObject();
                    if (resolver != null && !resolver.isEmpty()) {
                        try { dr.put("server", resolver); } catch (Throwable ignored) {}
                    }
                    if (srv.has("strategy")) {
                        String strat = srv.optString("strategy", "");
                        srv.remove("strategy");
                        if (strat != null && !strat.isEmpty()) {
                            try { dr.put("strategy", strat); } catch (Throwable ignored) {}
                        }
                    }
                    if (dr.length() > 0) {
                        try { srv.put("domain_resolver", dr); } catch (Throwable ignored) {}
                    }
                    changed = true;
                } else if (srv.has("strategy")) {
                    srv.remove("strategy");
                    changed = true;
                }
                if ("direct".equals(srv.optString("detour", ""))) {
                    srv.remove("detour");
                    changed = true;
                }
                if ("fakeip".equals(srv.optString("type", ""))) {
                    hasFakeServer = true;
                    boolean hasV4 = !srv.optString("inet4_range", "").trim().isEmpty();
                    boolean hasV6 = !srv.optString("inet6_range", "").trim().isEmpty();
                    if (!hasV4 && !hasV6) {
                        try {
                            srv.put("inet4_range", fakeInet4);
                            srv.put("inet6_range", fakeInet6);
                            changed = true;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }
        if (fakeEnabled && !hasFakeServer && !hasServerTag(servers, "dns-fake")) {
            try {
                JSONObject fakeSrv = new JSONObject();
                fakeSrv.put("type", "fakeip");
                fakeSrv.put("tag", "dns-fake");
                fakeSrv.put("inet4_range", fakeInet4);
                fakeSrv.put("inet6_range", fakeInet6);
                if (servers == null) {
                    servers = new JSONArray();
                    dns.put("servers", servers);
                }
                servers.put(fakeSrv);
                changed = true;
            } catch (Throwable ignored) {
            }
        }
        return changed;
    }

    private static boolean hasServerTag(JSONArray servers, String tag) {
        if (servers == null) return false;
        for (int i = 0; i < servers.length(); i++) {
            JSONObject srv = servers.optJSONObject(i);
            if (srv != null && tag.equals(srv.optString("tag", ""))) {
                return true;
            }
        }
        return false;
    }

    private static void applyAddress(JSONObject srv, String raw) {
        String trim = raw == null ? "" : raw.trim();
        String lower = trim.toLowerCase();
        try {
            if (lower.equals("local") || lower.equals("system")) {
                srv.put("type", "local");
                return;
            }
            if (lower.equals("fakeip") || lower.equals("fake-ip")) {
                srv.put("type", "fakeip");
                return;
            }
            if (lower.startsWith("rcode://")) {
                srv.put("type", "hosts");
                return;
            }
            if (lower.startsWith("dhcp://")) {
                srv.put("type", "dhcp");
                String iface = trim.substring(7).trim();
                if (!iface.isEmpty()) srv.put("interface", iface);
                return;
            }
            if (lower.startsWith("hosts://")) {
                srv.put("type", "hosts");
                String path = trim.substring(8).trim();
                if (!path.isEmpty()) srv.put("path", path);
                return;
            }
            int schemeIdx = trim.indexOf("://");
            String scheme = schemeIdx > 0 ? trim.substring(0, schemeIdx).toLowerCase() : "";
            if (schemeIdx > 0) trim = trim.substring(schemeIdx + 3);

            if (scheme.equals("https") || scheme.equals("h3") || scheme.equals("quic")) {
                srv.put("type", scheme);
                int slashIdx = trim.indexOf('/');
                String path = null;
                if (slashIdx >= 0) {
                    path = trim.substring(slashIdx);
                    trim = trim.substring(0, slashIdx);
                }
                parseHostPort(srv, trim);
                if (path != null && scheme.equals("https")) {
                    srv.put("path", path);
                }
                return;
            }
            if (scheme.equals("tls") || scheme.equals("tcp") || scheme.equals("udp")) {
                srv.put("type", scheme);
                parseHostPort(srv, trim);
                return;
            }
            srv.put("type", "udp");
            parseHostPort(srv, trim);
        } catch (Throwable ignored) {
        }
    }

    private static void parseHostPort(JSONObject srv, String raw) {
        String trim = raw == null ? "" : raw.trim();
        if (trim.isEmpty()) return;
        try {
            if (trim.startsWith("[")) {
                int closeIdx = trim.indexOf(']');
                if (closeIdx > 0) {
                    String rest = trim.substring(closeIdx + 1);
                    trim = trim.substring(1, closeIdx);
                    if (rest.startsWith(":")) {
                        Integer port = parseIntOrNull(rest.substring(1).trim());
                        if (port != null) srv.put("server_port", port.intValue());
                    }
                }
            } else {
                int colonIdx = trim.indexOf(':');
                if (colonIdx > 0 && colonIdx == trim.lastIndexOf(':')) {
                    Integer port = parseIntOrNull(trim.substring(colonIdx + 1).trim());
                    if (port != null) {
                        srv.put("server_port", port.intValue());
                        trim = trim.substring(0, colonIdx);
                    }
                }
            }
            if (!trim.isEmpty()) {
                srv.put("server", trim);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Integer parseIntOrNull(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return Integer.valueOf(Integer.parseInt(s.trim()));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final class InboundState {
        final Set<String> actionTags = new LinkedHashSet<>();
        boolean changed = false;
        String resolveStrategy = null;
    }

    private static InboundState migrateInbounds(JSONObject root) {
        InboundState state = new InboundState();
        JSONArray inbounds = root.optJSONArray("inbounds");
        if (inbounds == null) return state;
        for (int i = 0; i < inbounds.length(); i++) {
            JSONObject inb = inbounds.optJSONObject(i);
            if (inb == null) continue;
            String tag = inb.optString("tag", "");
            boolean needsSniffAction = false;
            if (inb.has("sniff")) {
                Object opt = inb.opt("sniff");
                boolean enabled = !(opt instanceof Boolean) || ((Boolean) opt).booleanValue();
                inb.remove("sniff");
                state.changed = true;
                if (enabled && !tag.isEmpty()) state.actionTags.add(tag);
                needsSniffAction = true;
            }
            if (inb.has("sniff_override_destination")) {
                inb.remove("sniff_override_destination");
                state.changed = true;
                needsSniffAction = true;
            }
            if (inb.has("sniff_timeout")) {
                inb.remove("sniff_timeout");
                state.changed = true;
            }
            if (inb.has("domain_strategy")) {
                String strat = inb.optString("domain_strategy", "");
                inb.remove("domain_strategy");
                state.changed = true;
                if (strat != null && !strat.trim().isEmpty()) {
                    state.resolveStrategy = strat.trim();
                    if (!tag.isEmpty()) state.actionTags.add(tag);
                }
                needsSniffAction = true;
            }
            if (inb.has("inet4_address") || inb.has("inet6_address")) {
                JSONArray addrs = new JSONArray();
                appendAddresses(inb.opt("inet4_address"), addrs);
                appendAddresses(inb.opt("inet6_address"), addrs);
                inb.remove("inet4_address");
                inb.remove("inet6_address");
                if (addrs.length() > 0) {
                    try { inb.put("address", addrs); } catch (Throwable ignored) {}
                }
                state.changed = true;
            }
            if (needsSniffAction && !tag.isEmpty()) {
                state.actionTags.add(tag);
            }
        }
        return state;
    }

    private static void appendAddresses(Object obj, JSONArray out) {
        if (obj == null || obj == JSONObject.NULL) return;
        try {
            if (obj instanceof String) {
                String t = ((String) obj).trim();
                if (!t.isEmpty()) out.put(t);
            } else if (obj instanceof JSONArray) {
                JSONArray arr = (JSONArray) obj;
                for (int i = 0; i < arr.length(); i++) {
                    Object o = arr.opt(i);
                    if (o instanceof String) {
                        String t = ((String) o).trim();
                        if (!t.isEmpty()) out.put(t);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean migrateRouteActions(JSONObject root, InboundState state) {
        boolean needSniff = !state.actionTags.isEmpty();
        boolean needResolve = state.resolveStrategy != null;
        if (!needSniff && !needResolve) return false;
        try {
            JSONObject route = root.optJSONObject("route");
            if (route == null) {
                route = new JSONObject();
                root.put("route", route);
            }
            JSONArray rules = route.optJSONArray("rules");
            if (rules == null) {
                rules = new JSONArray();
                route.put("rules", rules);
            }
            boolean hasSniff = hasAction(rules, "sniff");
            boolean hasResolve = hasAction(rules, "resolve");
            ArrayList<String> tags = new ArrayList<>(state.actionTags);
            if (tags.isEmpty()) {
                tags.add("tun-in");
                tags.add("mixed-in");
            }
            JSONArray inboundArr = new JSONArray();
            for (String t : tags) inboundArr.put(t);

            JSONArray newRules = new JSONArray();
            if (needSniff && !hasSniff) {
                JSONObject r = new JSONObject();
                r.put("inbound", inboundArr);
                r.put("action", "sniff");
                newRules.put(r);
            }
            if (needResolve && !hasResolve) {
                JSONObject r = new JSONObject();
                r.put("inbound", inboundArr);
                r.put("action", "resolve");
                r.put("server", "dns-direct");
                r.put("strategy", state.resolveStrategy);
                newRules.put(r);
            }
            for (int i = 0; i < rules.length(); i++) {
                Object o = rules.opt(i);
                if (o != null) newRules.put(o);
            }
            route.put("rules", newRules);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean hasAction(JSONArray rules, String action) {
        for (int i = 0; i < rules.length(); i++) {
            JSONObject r = rules.optJSONObject(i);
            if (r != null && action.equals(r.optString("action", ""))) {
                return true;
            }
        }
        return false;
    }
}
